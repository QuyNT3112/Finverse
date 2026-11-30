package com.finverse.service;

import com.finverse.dto.recurring.CreateRecurringRuleRequest;
import com.finverse.dto.recurring.RecurringRuleResponse;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.entity.*;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
public class RecurringRuleService {

    private final RecurringRuleRepository ruleRepo;
    private final UserRepository userRepo;
    private final CategoryRepository categoryRepo;
    private final WalletRepository walletRepo;
    private final TransactionRepository txRepo;
    private final TransactionService txService;

    public RecurringRuleService(
            RecurringRuleRepository ruleRepo,
            UserRepository userRepo,
            CategoryRepository categoryRepo,
            WalletRepository walletRepo,
            TransactionRepository txRepo,
            TransactionService txService
    ) {
        this.ruleRepo = ruleRepo;
        this.userRepo = userRepo;
        this.categoryRepo = categoryRepo;
        this.walletRepo = walletRepo;
        this.txRepo = txRepo;
        this.txService = txService;
    }

    @Transactional(readOnly = true)
    public List<RecurringRuleResponse> list(Long userId) {
        return ruleRepo.findByUser_UserIdOrderByDayOfMonthAscRuleIdAsc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RecurringRuleResponse create(Long userId, CreateRecurringRuleRequest req) {
        if (req.type() == TransactionType.TRANSFER) {
            throw new BadRequestException("Giao dịch định kỳ chỉ hỗ trợ Thu nhập hoặc Chi tiêu");
        }
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        Category cat = null;
        if (req.categoryId() != null) {
            cat = categoryRepo.findByUser_UserIdAndCategoryId(userId, req.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại"));
            if (cat.getType() != req.type()) {
                throw new BadRequestException("Loại danh mục không khớp với loại giao dịch");
            }
        }

        Wallet wallet = null;
        if (req.walletId() != null) {
            wallet = walletRepo.findByUser_UserIdAndWalletId(userId, req.walletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại"));
        }

        RecurringRule rule = new RecurringRule();
        rule.setUser(user);
        rule.setTitle(req.title().trim());
        rule.setAmount(req.amount());
        rule.setType(req.type());
        rule.setDayOfMonth(req.dayOfMonth());
        rule.setCategory(cat);
        rule.setWallet(wallet);
        rule.setActive(true);

        return toResponse(ruleRepo.save(rule));
    }

    @Transactional
    public RecurringRuleResponse toggleActive(Long userId, Long ruleId) {
        RecurringRule rule = ruleRepo.findByUser_UserIdAndRuleId(userId, ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Quy tắc định kỳ không tồn tại"));
        rule.setActive(!Boolean.TRUE.equals(rule.getActive()));
        return toResponse(ruleRepo.save(rule));
    }

    @Transactional
    public void delete(Long userId, Long ruleId) {
        RecurringRule rule = ruleRepo.findByUser_UserIdAndRuleId(userId, ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Quy tắc định kỳ không tồn tại"));
        ruleRepo.delete(rule);
    }

    /**
     * Generates DRAFT transactions for all active rules due in the current month
     * that have not yet been generated for this month.
     */
    @Transactional
    public List<TransactionResponse> generateDueDrafts(Long userId) {
        YearMonth currentYm = YearMonth.now();
        String ymStr = currentYm.toString();
        int todayDom = LocalDate.now().getDayOfMonth();

        List<RecurringRule> rules = ruleRepo.findByUser_UserIdOrderByDayOfMonthAscRuleIdAsc(userId);
        List<TransactionResponse> generated = new ArrayList<>();

        for (RecurringRule rule : rules) {
            if (!Boolean.TRUE.equals(rule.getActive())) continue;
            if (ymStr.equals(rule.getLastGeneratedMonth())) continue;
            if (rule.getDayOfMonth() > todayDom) continue;

            LocalDate txDate = currentYm.atDay(Math.min(rule.getDayOfMonth(), currentYm.lengthOfMonth()));
            Transaction draft = new Transaction();
            draft.setUser(rule.getUser());
            draft.setCategory(rule.getCategory());
            draft.setWallet(rule.getWallet());
            draft.setTxDate(txDate);
            draft.setAmount(rule.getAmount());
            draft.setType(rule.getType());
            draft.setNote("[Định kỳ] " + rule.getTitle());
            draft.setStatus(TransactionStatus.DRAFT);
            draft.setIsDuplicateWarning(false);

            Transaction saved = txRepo.save(draft);
            rule.setLastGeneratedMonth(ymStr);
            ruleRepo.save(rule);

            generated.add(txService.toResponse(saved));
        }

        return generated;
    }

    private RecurringRuleResponse toResponse(RecurringRule r) {
        return new RecurringRuleResponse(
                r.getRuleId(),
                r.getTitle(),
                r.getAmount(),
                r.getType(),
                r.getDayOfMonth(),
                Boolean.TRUE.equals(r.getActive()),
                r.getLastGeneratedMonth(),
                r.getCategory() != null ? r.getCategory().getCategoryId() : null,
                r.getCategory() != null ? r.getCategory().getName() : null,
                r.getCategory() != null ? r.getCategory().getIcon() : null,
                r.getWallet() != null ? r.getWallet().getWalletId() : null,
                r.getWallet() != null ? r.getWallet().getName() : null
        );
    }
}
