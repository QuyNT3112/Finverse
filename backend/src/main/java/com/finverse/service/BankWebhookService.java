package com.finverse.service;

import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.dto.webhook.BankWebhookPayload;
import com.finverse.dto.webhook.CreateWebhookConfigRequest;
import com.finverse.dto.webhook.WebhookConfigResponse;
import com.finverse.entity.*;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BankWebhookService {

    private static final Pattern AMOUNT_SIGN_PATTERN =
            Pattern.compile("([+-])\\s*([0-9][0-9.,]*[0-9]|[0-9]+)\\s*(?:VND|VNĐ|đ|d)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern AMOUNT_PLAIN_PATTERN =
            Pattern.compile("([0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]{4,})\\s*(?:VND|VNĐ|đ|d)", Pattern.CASE_INSENSITIVE);

    private final BankWebhookConfigRepository configRepo;
    private final UserRepository userRepo;
    private final WalletRepository walletRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final TransactionService txService;
    private final AiLogAlertRepository aiLogRepo;

    public BankWebhookService(
            BankWebhookConfigRepository configRepo,
            UserRepository userRepo,
            WalletRepository walletRepo,
            CategoryRepository categoryRepo,
            TransactionRepository txRepo,
            TransactionService txService,
            AiLogAlertRepository aiLogRepo
    ) {
        this.configRepo = configRepo;
        this.userRepo = userRepo;
        this.walletRepo = walletRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.txService = txService;
        this.aiLogRepo = aiLogRepo;
    }

    @Transactional(readOnly = true)
    public List<WebhookConfigResponse> listConfigs(Long userId) {
        return configRepo.findByUser_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public WebhookConfigResponse createConfig(Long userId, CreateWebhookConfigRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        BankWebhookConfig cfg = new BankWebhookConfig();
        cfg.setUser(user);
        cfg.setProvider(req.provider());
        cfg.setName(req.name().trim());
        cfg.setWebhookSecret("fv_wh_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24));
        cfg.setIsActive(true);

        if (req.targetWalletId() != null) {
            Wallet w = walletRepo.findByUser_UserIdAndWalletId(userId, req.targetWalletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví đích không tồn tại"));
            cfg.setTargetWallet(w);
        }

        if (req.provider() == BankWebhookConfig.WebhookProvider.GMAIL_IMAP) {
            cfg.setImapHost(req.imapHost() != null && !req.imapHost().isBlank()
                    ? req.imapHost().trim()
                    : "imap.gmail.com");
            cfg.setImapEmail(req.imapEmail() != null && !req.imapEmail().isBlank() ? req.imapEmail().trim() : null);
            cfg.setImapAppPassword(req.imapAppPassword() != null && !req.imapAppPassword().isBlank()
                    ? req.imapAppPassword().replaceAll("\\s+", "")
                    : null);
            cfg.setImapSenderFilter(req.imapSenderFilter() != null && !req.imapSenderFilter().isBlank()
                    ? req.imapSenderFilter().trim()
                    : null);
        }

        return toResponse(configRepo.save(cfg));
    }

    @Transactional
    public WebhookConfigResponse toggleConfig(Long userId, Long configId) {
        BankWebhookConfig cfg = configRepo.findByUser_UserIdAndConfigId(userId, configId)
                .orElseThrow(() -> new ResourceNotFoundException("Cấu hình webhook không tồn tại"));
        cfg.setIsActive(!Boolean.TRUE.equals(cfg.getIsActive()));
        return toResponse(configRepo.save(cfg));
    }

    @Transactional
    public void deleteConfig(Long userId, Long configId) {
        BankWebhookConfig cfg = configRepo.findByUser_UserIdAndConfigId(userId, configId)
                .orElseThrow(() -> new ResourceNotFoundException("Cấu hình webhook không tồn tại"));
        configRepo.delete(cfg);
    }

    /**
     * Public ingestion endpoint called by SePay, Casso, or Gmail/Apps Script email forwarders.
     * Creates a DRAFT transaction so the user can review and confirm.
     */
    @Transactional
    public TransactionResponse ingestBySecret(String secret, BankWebhookPayload payload) {
        BankWebhookConfig cfg = configRepo.findByWebhookSecretAndIsActiveTrue(secret)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook secret không hợp lệ hoặc đã bị tắt"));
        return processPayload(cfg, payload);
    }

    @Transactional
    public TransactionResponse simulate(Long userId, Long configId, BankWebhookPayload payload) {
        BankWebhookConfig cfg = configRepo.findByUser_UserIdAndConfigId(userId, configId)
                .orElseThrow(() -> new ResourceNotFoundException("Cấu hình webhook không tồn tại"));
        return processPayload(cfg, payload);
    }

    /**
     * Used by GmailImapSyncService to ingest a fetched email into DRAFT.
     */
    @Transactional
    public TransactionResponse ingestFromEmail(BankWebhookConfig cfg, String subject, String sender, String bodyText) {
        BankWebhookPayload payload = new BankWebhookPayload(
                null, null, null, null, null, null,
                null, null, null,
                bodyText, subject, sender
        );
        return processPayload(cfg, payload);
    }

    private TransactionResponse processPayload(BankWebhookConfig cfg, BankWebhookPayload payload) {
        ParsedWebhookTx parsed = parsePayload(cfg, payload);

        User user = cfg.getUser();
        Category matchedCat = matchCategory(user.getUserId(), parsed.type(), parsed.note());
        boolean dup = txRepo.existsDuplicate(user.getUserId(), parsed.date(), parsed.amount(), parsed.note());

        Transaction tx = new Transaction();
        tx.setUser(user);
        tx.setTxDate(parsed.date());
        tx.setAmount(parsed.amount());
        tx.setType(parsed.type());
        tx.setNote(parsed.note());
        tx.setCategory(matchedCat);
        tx.setWallet(cfg.getTargetWallet());
        tx.setStatus(TransactionStatus.DRAFT);
        tx.setAiConfidence(0.85);
        tx.setIsDuplicateWarning(dup);

        Transaction saved = txRepo.save(tx);

        cfg.setSyncedCount(cfg.getSyncedCount() + 1);
        cfg.setLastSyncedAt(LocalDateTime.now());
        configRepo.save(cfg);

        String alertMsg = String.format("Biến động số dư [%s]: %s %,.0f đ — \"%s\" (đã tạo Nháp chờ duyệt).",
                cfg.getName(),
                parsed.type() == TransactionType.INCOME ? "+" : "-",
                parsed.amount(),
                parsed.note());
        aiLogRepo.save(new AiLogAlert(user, AiLogAlert.LogType.ALERT, "WEBHOOK_SYNC:" + cfg.getProvider(), alertMsg));

        return txService.toResponse(saved);
    }

    private ParsedWebhookTx parsePayload(BankWebhookConfig cfg, BankWebhookPayload p) {
        if (p == null) {
            throw new BadRequestException("Payload webhook trống");
        }

        // 1. SePay structured format
        if (p.transferAmount() != null && p.transferAmount().compareTo(BigDecimal.ZERO) > 0) {
            TransactionType type = "in".equalsIgnoreCase(p.transferType())
                    ? TransactionType.INCOME
                    : TransactionType.EXPENSE;
            String note = firstNonBlank(p.content(), p.description(),
                    (p.gateway() != null ? p.gateway() : cfg.getName()) + " webhook");
            LocalDate date = parseDateOrToday(p.transactionDate());
            return new ParsedWebhookTx(date, p.transferAmount(), type, truncate(note, 500));
        }

        // 2. Casso / generic amount format
        if (p.amount() != null && p.amount().compareTo(BigDecimal.ZERO) != 0) {
            TransactionType type = p.amount().compareTo(BigDecimal.ZERO) > 0
                    ? TransactionType.INCOME
                    : TransactionType.EXPENSE;
            String note = firstNonBlank(p.description(), p.content(), cfg.getName() + " sync");
            LocalDate date = parseDateOrToday(p.when());
            return new ParsedWebhookTx(date, p.amount().abs(), type, truncate(note, 500));
        }

        // 3. Raw Email / SMS balance-change text
        String raw = firstNonBlank(p.rawText(), p.subject(), p.content(), p.description());
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("Không tìm thấy số tiền hoặc nội dung biến động số dư trong payload");
        }

        TransactionType type = TransactionType.EXPENSE;
        BigDecimal parsedAmount = null;

        Matcher signMatcher = AMOUNT_SIGN_PATTERN.matcher(raw);
        if (signMatcher.find()) {
            String sign = signMatcher.group(1);
            type = "+".equals(sign) ? TransactionType.INCOME : TransactionType.EXPENSE;
            parsedAmount = parseVndDigits(signMatcher.group(2));
        } else {
            Matcher plainMatcher = AMOUNT_PLAIN_PATTERN.matcher(raw);
            if (plainMatcher.find()) {
                parsedAmount = parseVndDigits(plainMatcher.group(1));
                String lower = raw.toLowerCase();
                if (lower.contains("nhận") || lower.contains("cộng") || lower.contains("ghi có") || lower.contains("credit")) {
                    type = TransactionType.INCOME;
                }
            }
        }

        if (parsedAmount == null || parsedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Không trích xuất được số tiền hợp lệ từ nội dung: " + truncate(raw, 80));
        }

        String note = (p.subject() != null && !p.subject().isBlank() ? "[" + p.subject().trim() + "] " : "") + raw.trim();
        return new ParsedWebhookTx(LocalDate.now(), parsedAmount, type, truncate(note, 500));
    }

    private BigDecimal parseVndDigits(String rawNum) {
        if (rawNum == null) return null;
        String digits = rawNum.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        return new BigDecimal(digits);
    }

    private LocalDate parseDateOrToday(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return LocalDate.now();
        try {
            return LocalDate.parse(dateStr.trim().substring(0, 10));
        } catch (Exception ignored) {
            return LocalDate.now();
        }
    }

    private Category matchCategory(Long userId, TransactionType type, String note) {
        List<Category> cats = categoryRepo.findByUser_UserIdAndTypeOrderByNameAsc(userId, type);
        if (cats.isEmpty()) return null;
        String lower = note.toLowerCase();
        for (Category c : cats) {
            String cname = c.getName().toLowerCase();
            if (lower.contains(cname)) return c;
        }
        // Heuristic Vietnamese keywords
        if (type == TransactionType.EXPENSE) {
            if (containsAny(lower, "grab", "be ", "xanh sm", "xăng", "petrol", "parking")) {
                return findByNameHint(cats, "di chuyển", "đi lại", "xăng");
            }
            if (containsAny(lower, "phở", "cơm", "cafe", "coffee", "highlands", "starbucks", "shopee food", "ăn")) {
                return findByNameHint(cats, "ăn uống", "thực phẩm", "cafe");
            }
            if (containsAny(lower, "điện", "nước", "internet", "fpt", "viettel", "vnpt", "hóa đơn")) {
                return findByNameHint(cats, "hóa đơn", "tiện ích", "điện");
            }
            if (containsAny(lower, "shopee", "lazada", "tiki", "siêu thị", "winmart", "coop")) {
                return findByNameHint(cats, "mua sắm", "siêu thị");
            }
        }
        return cats.get(0);
    }

    private Category findByNameHint(List<Category> cats, String... hints) {
        for (Category c : cats) {
            String n = c.getName().toLowerCase();
            for (String h : hints) {
                if (n.contains(h)) return c;
            }
        }
        return cats.get(0);
    }

    private boolean containsAny(String text, String... keys) {
        for (String k : keys) {
            if (text.contains(k)) return true;
        }
        return false;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private WebhookConfigResponse toResponse(BankWebhookConfig c) {
        boolean hasCreds = c.getImapEmail() != null && !c.getImapEmail().isBlank()
                && c.getImapAppPassword() != null && !c.getImapAppPassword().isBlank();
        return new WebhookConfigResponse(
                c.getConfigId(),
                c.getProvider(),
                c.getName(),
                c.getWebhookSecret(),
                "/api/finverse/webhooks/ingest/" + c.getWebhookSecret(),
                c.getTargetWallet() != null ? c.getTargetWallet().getWalletId() : null,
                c.getTargetWallet() != null ? c.getTargetWallet().getName() : null,
                Boolean.TRUE.equals(c.getIsActive()),
                c.getSyncedCount(),
                c.getLastSyncedAt(),
                c.getImapHost(),
                c.getImapEmail(),
                c.getImapSenderFilter(),
                hasCreds,
                c.getCreatedAt()
        );
    }

    private record ParsedWebhookTx(LocalDate date, BigDecimal amount, TransactionType type, String note) {}
}
