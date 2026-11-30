package com.finverse.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finverse.dto.ai.AiChatRequest;
import com.finverse.dto.ai.AiChatResponse;
import com.finverse.dto.ai.AiLogResponse;
import com.finverse.dto.ai.HealthScoreResponse;
import com.finverse.dto.budget.BudgetResponse;
import com.finverse.dto.dashboard.DashboardResponse;
import com.finverse.dto.file.ParsedTransactionRow;
import com.finverse.dto.goal.SavingGoalResponse;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.dto.wallet.WalletSummaryResponse;
import com.finverse.entity.AiLogAlert;
import com.finverse.entity.AiLogAlert.LogType;
import com.finverse.entity.Category;
import com.finverse.entity.Transaction;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.User;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.AiLogAlertRepository;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import com.finverse.service.AIOrchestrator.ChatResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiAssistantService {

    private static final String NO_DATA_MESSAGE =
            "Chưa đủ dữ liệu giao dịch đã xác nhận trong kỳ này để phân tích.";

    private final DashboardService dashboardService;
    private final BudgetService budgetService;
    private final SavingGoalService savingGoalService;
    private final WalletService walletService;
    private final AIOrchestrator aiOrchestrator;
    private final AiLogAlertRepository aiLogRepo;
    private final UserRepository userRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final TransactionService txService;
    private final ObjectMapper objectMapper;

    public AiAssistantService(
            DashboardService dashboardService,
            BudgetService budgetService,
            SavingGoalService savingGoalService,
            WalletService walletService,
            AIOrchestrator aiOrchestrator,
            AiLogAlertRepository aiLogRepo,
            UserRepository userRepo,
            CategoryRepository categoryRepo,
            TransactionRepository txRepo,
            TransactionService txService,
            ObjectMapper objectMapper
    ) {
        this.dashboardService = dashboardService;
        this.budgetService = budgetService;
        this.savingGoalService = savingGoalService;
        this.walletService = walletService;
        this.aiOrchestrator = aiOrchestrator;
        this.aiLogRepo = aiLogRepo;
        this.userRepo = userRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.txService = txService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AiChatResponse chat(Long userId, AiChatRequest req) {
        String periodMonth = resolvePeriodMonth(req.periodMonth());
        String question = req.question().trim();

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        DashboardResponse summary = dashboardService.getSummary(userId, periodMonth);
        boolean hasConfirmedData =
                summary.totalIncome().compareTo(BigDecimal.ZERO) > 0
                || summary.totalExpense().compareTo(BigDecimal.ZERO) > 0;

        String answer;
        boolean usedGemini = false;

        if (!hasConfirmedData) {
            answer = NO_DATA_MESSAGE;
        } else {
            List<BudgetResponse> budgets = budgetService.listByMonth(userId, periodMonth);
            List<SavingGoalResponse> goals = savingGoalService.list(userId);
            WalletSummaryResponse wallets = walletService.list(userId);

            String contextJson = buildGroundedContextJson(summary, budgets, goals, wallets);
            String fallback = buildDeterministicFallback(summary, budgets, goals, question);

            ChatResult result = aiOrchestrator.answerFinancialQuestion(periodMonth, question, contextJson, fallback);
            answer = result.answer();
            usedGemini = result.usedGemini();
        }

        AiLogAlert saved = aiLogRepo.save(new AiLogAlert(
                user,
                LogType.CHAT,
                "[" + periodMonth + "] " + question,
                answer
        ));

        return new AiChatResponse(
                saved.getLogId(),
                periodMonth,
                question,
                answer,
                hasConfirmedData,
                usedGemini,
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<AiLogResponse> getHistory(Long userId, LogType logType) {
        List<AiLogAlert> logs = (logType != null)
                ? aiLogRepo.findByUser_UserIdAndLogTypeOrderByCreatedAtDesc(userId, logType)
                : aiLogRepo.findByUser_UserIdOrderByCreatedAtDesc(userId, org.springframework.data.domain.Pageable.unpaged()).getContent();

        return logs.stream()
                .map(l -> new AiLogResponse(
                        l.getLogId(),
                        l.getLogType(),
                        l.getPromptOrTrigger(),
                        l.getResponseContent(),
                        l.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public List<TransactionResponse> parseNaturalTextToDrafts(Long userId, String text) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        List<ParsedTransactionRow> rows = aiOrchestrator.parseNaturalLanguageTransactions(text);
        if (rows.isEmpty()) {
            throw new BadRequestException("Không nhận diện được giao dịch nào từ câu nói. Ví dụ: 'Ăn trưa 50k, đổ xăng 80k'");
        }

        List<Transaction> drafts = new java.util.ArrayList<>(rows.size());
        for (ParsedTransactionRow row : rows) {
            Transaction draft = new Transaction();
            draft.setUser(user);
            draft.setTxDate(row.txDate());
            draft.setAmount(row.amount());
            draft.setType(row.type());
            draft.setNote(row.note());
            draft.setStatus(TransactionStatus.DRAFT);
            draft.setIsDuplicateWarning(false);
            drafts.add(draft);
        }

        List<Category> categories = categoryRepo.findByUser_UserIdOrderByTypeAscNameAsc(userId);
        aiOrchestrator.categorizeDraftTransactions(drafts, categories);
        List<Transaction> saved = txRepo.saveAll(drafts);
        return saved.stream().map(txService::toResponse).toList();
    }

    @Transactional
    public HealthScoreResponse getHealthScore(Long userId, String periodMonth) {
        String ym = resolvePeriodMonth(periodMonth);
        DashboardResponse summary = dashboardService.getSummary(userId, ym);
        List<BudgetResponse> budgets = budgetService.listByMonth(userId, ym);

        int score = 50;
        double savingsRate = summary.savingsRate();
        if (savingsRate >= 30) score += 25;
        else if (savingsRate >= 15) score += 15;
        else if (savingsRate > 0) score += 5;
        else if (summary.totalExpense().compareTo(summary.totalIncome()) > 0) score -= 20;

        int totalBudgets = budgets.size();
        int withinLimit = (int) budgets.stream().filter(b -> b.usagePercent() < 100.0).count();
        if (totalBudgets > 0) {
            double ratio = (double) withinLimit / totalBudgets;
            score += (int) Math.round(ratio * 25);
        } else {
            score += 10;
        }
        score = Math.max(0, Math.min(100, score));

        String grade = score >= 80 ? "Xuất sắc" : score >= 60 ? "Tốt" : score >= 40 ? "Trung bình" : "Cần cải thiện";
        String advice = "Kỳ " + ym + ": Tỷ lệ tiết kiệm " + savingsRate + "%, "
                + (totalBudgets > 0 ? (withinLimit + "/" + totalBudgets + " ngân sách trong hạn mức.") : "chưa thiết lập ngân sách.");

        return new HealthScoreResponse(ym, score, grade, savingsRate, withinLimit, totalBudgets, advice);
    }

    private String resolvePeriodMonth(String periodMonth) {
        if (periodMonth == null || periodMonth.isBlank()) {
            return YearMonth.now().toString();
        }
        try {
            return YearMonth.parse(periodMonth.trim()).toString();
        } catch (Exception ex) {
            throw new BadRequestException("Kỳ dữ liệu không hợp lệ (cần YYYY-MM)");
        }
    }

    private String buildGroundedContextJson(
            DashboardResponse summary,
            List<BudgetResponse> budgets,
            List<SavingGoalResponse> goals,
            WalletSummaryResponse wallets
    ) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("periodMonth", summary.periodMonth());
        ctx.put("totalIncome", summary.totalIncome());
        ctx.put("totalExpense", summary.totalExpense());
        ctx.put("balance", summary.balance());
        ctx.put("savingsRate", summary.savingsRate());
        ctx.put("totalNetWorth", wallets.totalNetWorth());
        ctx.put("wallets", wallets.wallets());
        ctx.put("expenseByCategory", summary.expenseByCategory());
        ctx.put("monthlyComparison", summary.monthlyComparison());
        ctx.put("budgets", budgets);
        ctx.put("savingGoals", goals);
        try {
            return objectMapper.writeValueAsString(ctx);
        } catch (Exception ex) {
            return ctx.toString();
        }
    }

    private String buildDeterministicFallback(
            DashboardResponse summary,
            List<BudgetResponse> budgets,
            List<SavingGoalResponse> goals,
            String question
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Phân tích tổng hợp kỳ ").append(summary.periodMonth()).append(" (từ dữ liệu đã xác nhận):\n\n");
        sb.append("• Tổng thu: ").append(formatVnd(summary.totalIncome())).append("\n");
        sb.append("• Tổng chi: ").append(formatVnd(summary.totalExpense())).append("\n");
        sb.append("• Số dư kỳ: ").append(formatVnd(summary.balance())).append("\n");

        if (!summary.expenseByCategory().isEmpty()) {
            sb.append("\nTop danh mục chi tiêu:\n");
            summary.expenseByCategory().stream().limit(4).forEach(c ->
                    sb.append("• ").append(c.categoryName()).append(": ")
                      .append(formatVnd(c.amount())).append(" (").append(c.percentage()).append("%)\n")
            );
        }

        List<BudgetResponse> alerts = budgets.stream().filter(BudgetResponse::alertTriggered).toList();
        if (!alerts.isEmpty()) {
            sb.append("\nCảnh báo ngân sách chạm/vượt ngưỡng:\n");
            for (BudgetResponse b : alerts) {
                sb.append("• ").append(b.categoryName()).append(": đã dùng ")
                  .append(b.usagePercent()).append("% (")
                  .append(formatVnd(b.spentAmount())).append(" / ").append(formatVnd(b.limitAmount())).append(")\n");
            }
        }

        if (!goals.isEmpty()) {
            sb.append("\nMục tiêu tiết kiệm:\n");
            for (SavingGoalResponse g : goals) {
                sb.append("• ").append(g.goalName()).append(": tiến độ ")
                  .append(g.progressPercent()).append("%, cần tiết kiệm ~")
                  .append(formatVnd(g.monthlyRequiredAmount())).append("/tháng.\n");
            }
        }

        if (question.toLowerCase(Locale.ROOT).contains("cắt giảm") && !summary.expenseByCategory().isEmpty()) {
            var top = summary.expenseByCategory().get(0);
            sb.append("\nGợi ý: Nhóm \"").append(top.categoryName())
              .append("\" đang chiếm tỷ trọng cao nhất (").append(top.percentage())
              .append("%). Bạn có thể ưu tiên rà soát cắt giảm 10–15% ở nhóm này.");
        }

        return sb.toString().trim();
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(amount) + " ₫";
    }
}
