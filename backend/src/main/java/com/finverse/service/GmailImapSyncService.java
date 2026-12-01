package com.finverse.service;

import com.finverse.entity.BankWebhookConfig;
import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.BankWebhookConfigRepository;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.search.FlagTerm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Connects directly to Gmail (or any IMAP server) using Email + App Password,
 * fetches unread bank balance-change emails, and pushes them into DRAFT transactions.
 */
@Service
public class GmailImapSyncService {

    private static final Logger log = LoggerFactory.getLogger(GmailImapSyncService.class);
    private static final int MAX_MESSAGES_PER_POLL = 20;

    private final BankWebhookConfigRepository configRepo;
    private final BankWebhookService webhookService;

    public GmailImapSyncService(BankWebhookConfigRepository configRepo, BankWebhookService webhookService) {
        this.configRepo = configRepo;
        this.webhookService = webhookService;
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void pollAllActiveGmailConfigs() {
        List<BankWebhookConfig> configs = configRepo
                .findByProviderAndIsActiveTrueAndImapEmailIsNotNullAndImapAppPasswordIsNotNull(
                        WebhookProvider.GMAIL_IMAP);
        for (BankWebhookConfig cfg : configs) {
            try {
                int synced = syncConfig(cfg);
                if (synced > 0) {
                    log.info("Gmail IMAP sync [{}]: created {} DRAFT transactions", cfg.getName(), synced);
                }
            } catch (Exception ex) {
                log.warn("Gmail IMAP poll failed for config {} ({}): {}",
                        cfg.getConfigId(), cfg.getImapEmail(), ex.getMessage());
            }
        }
    }

    public int syncNow(Long userId, Long configId) {
        BankWebhookConfig cfg = configRepo.findByUser_UserIdAndConfigId(userId, configId)
                .orElseThrow(() -> new ResourceNotFoundException("Cấu hình kết nối không tồn tại"));
        if (cfg.getProvider() != WebhookProvider.GMAIL_IMAP) {
            throw new BadRequestException("Chỉ kết nối Gmail IMAP mới hỗ trợ quét hộp thư trực tiếp");
        }
        if (cfg.getImapEmail() == null || cfg.getImapEmail().isBlank()
                || cfg.getImapAppPassword() == null || cfg.getImapAppPassword().isBlank()) {
            throw new BadRequestException("Kết nối này chưa cấu hình Email và App Password");
        }
        try {
            return syncConfig(cfg);
        } catch (AuthenticationFailedException ex) {
            throw new BadRequestException("Đăng nhập Gmail thất bại. Hãy kiểm tra lại Email và App Password (16 ký tự).");
        } catch (MessagingException ex) {
            throw new BadRequestException("Không thể kết nối máy chủ IMAP (" + cfg.getImapHost() + "): " + ex.getMessage());
        } catch (Exception ex) {
            throw new BadRequestException("Lỗi quét email: " + ex.getMessage());
        }
    }

    private int syncConfig(BankWebhookConfig cfg) throws Exception {
        String host = (cfg.getImapHost() != null && !cfg.getImapHost().isBlank())
                ? cfg.getImapHost().trim()
                : "imap.gmail.com";

        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");
        props.put("mail.imaps.host", host);
        props.put("mail.imaps.port", "993");
        props.put("mail.imaps.ssl.enable", "true");
        props.put("mail.imaps.connectiontimeout", "10000");
        props.put("mail.imaps.timeout", "10000");

        Session session = Session.getInstance(props);
        Store store = session.getStore("imaps");
        int synced = 0;

        try {
            store.connect(host, cfg.getImapEmail().trim(), cfg.getImapAppPassword().trim());
            Folder inbox = store.getFolder("INBOX");
            inbox.open(Folder.READ_WRITE);
            try {
                Message[] unread = inbox.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
                int start = Math.max(0, unread.length - MAX_MESSAGES_PER_POLL);
                for (int i = unread.length - 1; i >= start; i--) {
                    Message msg = unread[i];
                    String subject = msg.getSubject() != null ? msg.getSubject() : "";
                    String from = extractFrom(msg);
                    if (!matchesBankFilter(cfg.getImapSenderFilter(), from, subject)) {
                        continue;
                    }
                    String body = extractText(msg);
                    if (body.isBlank()) continue;

                    try {
                        webhookService.ingestFromEmail(cfg, subject, from, body);
                        msg.setFlag(Flags.Flag.SEEN, true);
                        synced++;
                    } catch (BadRequestException ignored) {
                        // Email matched filter but didn't contain a parseable VND amount; leave unread or skip
                    }
                }
            } finally {
                inbox.close(false);
            }
        } finally {
            store.close();
        }
        return synced;
    }

    private boolean matchesBankFilter(String customFilter, String from, String subject) {
        String haystack = (from + " " + subject).toLowerCase();
        if (customFilter != null && !customFilter.isBlank()) {
            for (String token : customFilter.split(",")) {
                String t = token.trim().toLowerCase();
                if (!t.isEmpty() && haystack.contains(t)) {
                    return true;
                }
            }
            return false;
        }
        String[] defaultHints = {
            "biến động", "bien dong", "số dư", "so du", "giao dịch", "giao dich",
            "vietcombank", "vcb", "techcombank", "tcb", "vpbank", "tpbank",
            "mbbank", "acb", "bidv", "vib", "sacombank", "timo", "momo", "zalopay"
        };
        for (String h : defaultHints) {
            if (haystack.contains(h)) return true;
        }
        return false;
    }

    private String extractFrom(Message msg) {
        try {
            Address[] addrs = msg.getFrom();
            if (addrs == null || addrs.length == 0) return "";
            if (addrs[0] instanceof InternetAddress ia) {
                return ia.getAddress() != null ? ia.getAddress() : ia.toString();
            }
            return addrs[0].toString();
        } catch (Exception e) {
            return "";
        }
    }

    static String extractText(Part part) throws Exception {
        if (part.isMimeType("text/plain")) {
            Object content = part.getContent();
            return content != null ? content.toString() : "";
        }
        if (part.isMimeType("text/html")) {
            Object content = part.getContent();
            if (content == null) return "";
            return content.toString()
                    .replaceAll("(?s)<style.*?>.*?</style>", " ")
                    .replaceAll("(?s)<script.*?>.*?</script>", " ")
                    .replaceAll("<[^>]+>", " ")
                    .replaceAll("&nbsp;", " ")
                    .replaceAll("\\s+", " ")
                    .trim();
        }
        if (part.isMimeType("multipart/*")) {
            Multipart mp = (Multipart) part.getContent();
            StringBuilder htmlFallback = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) {
                BodyPart bp = mp.getBodyPart(i);
                if (bp.isMimeType("text/plain")) {
                    String t = extractText(bp);
                    if (!t.isBlank()) return t;
                } else {
                    String t = extractText(bp);
                    if (!t.isBlank()) htmlFallback.append(t).append(" ");
                }
            }
            return htmlFallback.toString().trim();
        }
        return "";
    }
}
