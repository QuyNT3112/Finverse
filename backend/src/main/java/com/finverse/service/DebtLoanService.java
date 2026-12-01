package com.finverse.service;

import com.finverse.dto.debt.*;
import com.finverse.entity.*;
import com.finverse.entity.AiLogAlert.LogType;
import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class DebtLoanService {

    private final DebtLoanRepository debtRepo;
    private final UserRepository userRepo;
    private final WalletRepository walletRepo;
    private final TransactionRepository txRepo;
    private final WalletService walletService;
    private final AiLogAlertRepository aiLogRepo;

    public DebtLoanService(
            DebtLoanRepository debtRepo,
            UserRepository userRepo,
            WalletRepository walletRepo,
            TransactionRepository txRepo,
            WalletService walletService,
            AiLogAlertRepository aiLogRepo
    ) {
        this.debtRepo = debtRepo;
        this.userRepo = userRepo;
        this.walletRepo = walletRepo;
        this.txRepo = txRepo;
        this.walletService = walletService;
        this.aiLogRepo = aiLogRepo;
    }

    @Transactional(readOnly = true)
    public DebtLoanSummaryResponse list(Long userId) {
        List<DebtLoan> entities = debtRepo.findByUser_UserIdOrderByStatusAscDueDateAsc(userId);
        List<DebtLoanResponse> items = entities.stream().map(this::toResponse).toList();

        BigDecimal totalDebt = entities.stream()
                .filter(d -> d.getStatus() == DebtStatus.ACTIVE && d.getType() == DebtType.DEBT)
                .map(DebtLoan::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalLoan = entities.stream()
                .filter(d -> d.getStatus() == DebtStatus.ACTIVE && d.getType() == DebtType.LOAN)
                .map(DebtLoan::getRemainingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long overdueCount = items.stream().filter(DebtLoanResponse::overdue).count();
        long dueSoonCount = items.stream()
                .filter(i -> i.status() == DebtStatus.ACTIVE && i.daysUntilDue() != null
                        && i.daysUntilDue() >= 0 && i.daysUntilDue() <= 3)
                .count();

        return new DebtLoanSummaryResponse(
                totalDebt,
                totalLoan,
                totalLoan.subtract(totalDebt),
                overdueCount,
                dueSoonCount,
                items
        );
    }

    @Transactional
    public DebtLoanResponse create(Long userId, CreateDebtLoanRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        DebtLoan d = new DebtLoan();
        d.setUser(user);
        d.setType(req.type());
        d.setCounterpartyName(req.counterpartyName().trim());
        d.setPrincipalAmount(req.principalAmount());
        d.setRemainingAmount(req.principalAmount());
        d.setInterestRate(req.interestRate() != null ? req.interestRate() : BigDecimal.ZERO);
        d.setStartDate(req.startDate() != null ? req.startDate() : LocalDate.now());
        d.setDueDate(req.dueDate());
        d.setInstallmentMonths(req.installmentMonths());
        d.setNote(req.note() != null ? req.note().trim() : null);
        d.setStatus(DebtStatus.ACTIVE);

        if (req.walletId() != null) {
            Wallet wallet = walletRepo.findByUser_UserIdAndWalletId(userId, req.walletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại"));
            d.setWallet(wallet);
        }

        if (req.installmentMonths() != null && req.installmentMonths() > 0) {
            d.setMonthlyPayment(calculateMonthlyInstallment(
                    req.principalAmount(), d.getInterestRate(), req.installmentMonths()));
        }

        return toResponse(debtRepo.save(d));
    }

    @Transactional
    public DebtLoanResponse pay(Long userId, Long debtId, PayDebtLoanRequest req) {
        DebtLoan d = debtRepo.findByUser_UserIdAndDebtId(userId, debtId)
                .orElseThrow(() -> new ResourceNotFoundException("Khoản nợ/cho vay không tồn tại"));

        if (d.getStatus() == DebtStatus.PAID) {
            throw new BadRequestException("Khoản này đã được thanh toán hoàn tất");
        }

        BigDecimal newRemaining = d.getRemainingAmount().subtract(req.amount());
        if (newRemaining.compareTo(BigDecimal.ZERO) <= 0) {
            d.setRemainingAmount(BigDecimal.ZERO);
            d.setStatus(DebtStatus.PAID);
        } else {
            d.setRemainingAmount(newRemaining);
        }

        DebtLoan saved = debtRepo.save(d);

        if (Boolean.TRUE.equals(req.recordTransaction())) {
            Wallet targetWallet = d.getWallet();
            if (req.walletId() != null) {
                targetWallet = walletRepo.findByUser_UserIdAndWalletId(userId, req.walletId())
                        .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại"));
            }
            TransactionType txType = d.getType() == DebtType.DEBT
                    ? TransactionType.EXPENSE
                    : TransactionType.INCOME;
            String defaultNote = (d.getType() == DebtType.DEBT ? "Trả nợ: " : "Thu hồi nợ: ")
                    + d.getCounterpartyName();
            String txNote = (req.note() != null && !req.note().isBlank()) ? req.note().trim() : defaultNote;

            Transaction tx = Transaction.manual(
                    d.getUser(),
                    req.paymentDate() != null ? req.paymentDate() : LocalDate.now(),
                    req.amount(),
                    txType,
                    txNote,
                    null
            );
            tx.setWallet(targetWallet);
            Transaction savedTx = txRepo.save(tx);
            walletService.applyBalanceDelta(savedTx, +1);
        }

        return toResponse(saved);
    }

    @Transactional
    public void delete(Long userId, Long debtId) {
        DebtLoan d = debtRepo.findByUser_UserIdAndDebtId(userId, debtId)
                .orElseThrow(() -> new ResourceNotFoundException("Khoản nợ/cho vay không tồn tại"));
        debtRepo.delete(d);
    }

    /**
     * Daily scheduler (08:00 AM) that checks active debts/loans due within 3 days or overdue
     * and creates ALERT logs in ai_logs_alerts.
     */
    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void sendDueDateReminders() {
        LocalDate today = LocalDate.now();
        LocalDate cutoff = today.plusDays(3);
        List<DebtLoan> dueItems = debtRepo.findByStatusAndDueDateLessThanEqual(DebtStatus.ACTIVE, cutoff);
        for (DebtLoan d : dueItems) {
            if (today.equals(d.getLastRemindedDate())) {
                continue;
            }
            long days = ChronoUnit.DAYS.between(today, d.getDueDate());
            String prefix = d.getType() == DebtType.DEBT ? "Nhắc trả nợ" : "Nhắc thu hồi nợ";
            String timing = days < 0
                    ? "đã quá hạn " + Math.abs(days) + " ngày"
                    : (days == 0 ? "đến hạn hôm nay" : "còn " + days + " ngày đến hạn");
            String msg = String.format("%s (%s): Còn lại %,.0f đ — %s (hạn %s).",
                    prefix, d.getCounterpartyName(), d.getRemainingAmount(), timing, d.getDueDate());
            aiLogRepo.save(new AiLogAlert(d.getUser(), LogType.ALERT, "DEBT_REMINDER:" + d.getDebtId(), msg));
            d.setLastRemindedDate(today);
            debtRepo.save(d);
        }
    }

    private BigDecimal calculateMonthlyInstallment(BigDecimal principal, BigDecimal annualRatePct, int months) {
        if (annualRatePct == null || annualRatePct.compareTo(BigDecimal.ZERO) <= 0) {
            return principal.divide(BigDecimal.valueOf(months), 0, RoundingMode.CEILING);
        }
        double r = annualRatePct.doubleValue() / 100.0 / 12.0;
        double p = principal.doubleValue();
        double pmt = (p * r * Math.pow(1 + r, months)) / (Math.pow(1 + r, months) - 1);
        return BigDecimal.valueOf(pmt).setScale(0, RoundingMode.CEILING);
    }

    private DebtLoanResponse toResponse(DebtLoan d) {
        BigDecimal paid = d.getPrincipalAmount().subtract(d.getRemainingAmount());
        double progress = d.getPrincipalAmount().compareTo(BigDecimal.ZERO) > 0
                ? paid.multiply(BigDecimal.valueOf(100))
                        .divide(d.getPrincipalAmount(), 1, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;
        LocalDate today = LocalDate.now();
        Long daysUntilDue = d.getDueDate() != null ? ChronoUnit.DAYS.between(today, d.getDueDate()) : null;
        boolean overdue = d.getStatus() == DebtStatus.ACTIVE && daysUntilDue != null && daysUntilDue < 0;

        return new DebtLoanResponse(
                d.getDebtId(),
                d.getType(),
                d.getCounterpartyName(),
                d.getPrincipalAmount(),
                d.getRemainingAmount(),
                paid,
                progress,
                d.getInterestRate(),
                d.getStartDate(),
                d.getDueDate(),
                daysUntilDue,
                overdue,
                d.getInstallmentMonths(),
                d.getMonthlyPayment(),
                d.getStatus(),
                d.getNote(),
                d.getWallet() != null ? d.getWallet().getWalletId() : null,
                d.getWallet() != null ? d.getWallet().getName() : null,
                d.getCreatedAt()
        );
    }
}
