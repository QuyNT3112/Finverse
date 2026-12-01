package com.finverse.config;

import com.finverse.entity.*;
import com.finverse.entity.BankWebhookConfig.WebhookProvider;
import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import com.finverse.entity.InvestmentAsset.AssetType;
import com.finverse.entity.SharedExpense.SplitMode;
import com.finverse.entity.SharedGroupMember.GroupRole;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.Wallet.WalletType;
import com.finverse.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Seeds demo accounts (demo@finverse.vn / Demo@12345 and partner@finverse.vn / Demo@12345)
 * with sample data across all modules (transactions, budgets, goals, credit card, debts/loans,
 * investments, tags/campaigns, bank webhooks, and shared Splitwise groups).
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    public static final String DEMO_EMAIL = "demo@finverse.vn";
    public static final String PARTNER_EMAIL = "partner@finverse.vn";

    private final UserRepository userRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final BudgetRepository budgetRepo;
    private final SavingGoalRepository goalRepo;
    private final WalletRepository walletRepo;
    private final DebtLoanRepository debtRepo;
    private final InvestmentAssetRepository assetRepo;
    private final TagRepository tagRepo;
    private final BankWebhookConfigRepository webhookRepo;
    private final SharedGroupRepository sharedGroupRepo;
    private final SharedGroupMemberRepository sharedMemberRepo;
    private final SharedExpenseRepository sharedExpenseRepo;
    private final DefaultCategorySeeder categorySeeder;
    private final DefaultWalletSeeder walletSeeder;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            UserRepository userRepo,
            CategoryRepository categoryRepo,
            TransactionRepository txRepo,
            BudgetRepository budgetRepo,
            SavingGoalRepository goalRepo,
            WalletRepository walletRepo,
            DebtLoanRepository debtRepo,
            InvestmentAssetRepository assetRepo,
            TagRepository tagRepo,
            BankWebhookConfigRepository webhookRepo,
            SharedGroupRepository sharedGroupRepo,
            SharedGroupMemberRepository sharedMemberRepo,
            SharedExpenseRepository sharedExpenseRepo,
            DefaultCategorySeeder categorySeeder,
            DefaultWalletSeeder walletSeeder,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepo = userRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.budgetRepo = budgetRepo;
        this.goalRepo = goalRepo;
        this.walletRepo = walletRepo;
        this.debtRepo = debtRepo;
        this.assetRepo = assetRepo;
        this.tagRepo = tagRepo;
        this.webhookRepo = webhookRepo;
        this.sharedGroupRepo = sharedGroupRepo;
        this.sharedMemberRepo = sharedMemberRepo;
        this.sharedExpenseRepo = sharedExpenseRepo;
        this.categorySeeder = categorySeeder;
        this.walletSeeder = walletSeeder;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User demo = userRepo.findByEmailIgnoreCase(DEMO_EMAIL).orElse(null);
        if (demo == null) {
            demo = seedBaseDemoUser();
        }

        User partner = userRepo.findByEmailIgnoreCase(PARTNER_EMAIL).orElse(null);
        if (partner == null) {
            partner = new User();
            partner.setEmail(PARTNER_EMAIL);
            partner.setFullName("Trần Thị Bình (Partner)");
            partner.setPasswordHash(passwordEncoder.encode("Demo@12345"));
            partner = userRepo.save(partner);
            categorySeeder.seedDefaultCategories(partner);
            walletSeeder.seedDefaultWallets(partner);
        }

        seedAdvancedFeatures(demo, partner);
    }

    private User seedBaseDemoUser() {
        User demo = new User();
        demo.setEmail(DEMO_EMAIL);
        demo.setFullName("Nguyễn Minh Anh (Demo)");
        demo.setPasswordHash(passwordEncoder.encode("Demo@12345"));
        demo = userRepo.save(demo);

        categorySeeder.seedDefaultCategories(demo);
        walletSeeder.seedDefaultWallets(demo);
        Map<String, Category> cats = categoryRepo.findByUser_UserIdOrderByTypeAscNameAsc(demo.getUserId())
                .stream()
                .collect(Collectors.toMap(Category::getName, c -> c, (a, b) -> a));

        YearMonth current = YearMonth.now();
        YearMonth prev = current.minusMonths(1);

        List<Transaction> txs = List.of(
                confirmed(demo, cats.get("Lương & Thu nhập"), current.atDay(1), "25000000", TransactionType.INCOME, "Lương tháng hiện tại"),
                confirmed(demo, cats.get("Thưởng"), current.atDay(5), "3000000", TransactionType.INCOME, "Thưởng hiệu suất dự án"),
                confirmed(demo, cats.get("Nhà ở & Tiện ích"), current.atDay(2), "5500000", TransactionType.EXPENSE, "Tiền thuê căn hộ tháng này"),
                confirmed(demo, cats.get("Nhà ở & Tiện ích"), current.atDay(3), "850000", TransactionType.EXPENSE, "Tiền điện nước & internet FPT"),
                confirmed(demo, cats.get("Ăn uống"), current.atDay(4), "65000", TransactionType.EXPENSE, "Cà phê Highlands buổi sáng"),
                confirmed(demo, cats.get("Ăn uống"), current.atDay(6), "320000", TransactionType.EXPENSE, "Ăn tối cùng đồng nghiệp"),
                confirmed(demo, cats.get("Di chuyển & Xăng xe"), current.atDay(7), "150000", TransactionType.EXPENSE, "Đổ xăng Petrolimex"),
                confirmed(demo, cats.get("Mua sắm"), current.atDay(8), "1450000", TransactionType.EXPENSE, "Mua sắm siêu thị WinMart"),
                confirmed(demo, cats.get("Giải trí & Du lịch"), current.atDay(10), "420000", TransactionType.EXPENSE, "Xem phim CGV cuối tuần"),
                confirmed(demo, cats.get("Sức khỏe & Y tế"), current.atDay(11), "280000", TransactionType.EXPENSE, "Mua vitamin nhà thuốc Long Châu"),
                confirmed(demo, cats.get("Lương & Thu nhập"), prev.atDay(1), "25000000", TransactionType.INCOME, "Lương tháng trước"),
                confirmed(demo, cats.get("Nhà ở & Tiện ích"), prev.atDay(2), "5500000", TransactionType.EXPENSE, "Tiền thuê căn hộ tháng trước"),
                confirmed(demo, cats.get("Ăn uống"), prev.atDay(12), "2800000", TransactionType.EXPENSE, "Tổng chi ăn uống tháng trước"),
                confirmed(demo, cats.get("Mua sắm"), prev.atDay(15), "1900000", TransactionType.EXPENSE, "Mua sắm đồ gia dụng")
        );
        txRepo.saveAll(txs);

        Budget bFood = new Budget();
        bFood.setUser(demo);
        bFood.setCategory(cats.get("Ăn uống"));
        bFood.setPeriodMonth(current.toString());
        bFood.setLimitAmount(new BigDecimal("3500000"));
        bFood.setAlertThreshold(90);

        Budget bHousing = new Budget();
        bHousing.setUser(demo);
        bHousing.setCategory(cats.get("Nhà ở & Tiện ích"));
        bHousing.setPeriodMonth(current.toString());
        bHousing.setLimitAmount(new BigDecimal("6500000"));
        bHousing.setAlertThreshold(90);

        Budget bShopping = new Budget();
        bShopping.setUser(demo);
        bShopping.setCategory(cats.get("Mua sắm"));
        bShopping.setPeriodMonth(current.toString());
        bShopping.setLimitAmount(new BigDecimal("2000000"));
        bShopping.setAlertThreshold(90);

        budgetRepo.saveAll(List.of(bFood, bHousing, bShopping));

        SavingGoal g1 = new SavingGoal();
        g1.setUser(demo);
        g1.setGoalName("Quỹ dự phòng khẩn cấp");
        g1.setTargetAmount(new BigDecimal("60000000"));
        g1.setCurrentAmount(new BigDecimal("24000000"));
        g1.setDeadline(LocalDate.now().plusMonths(12));

        SavingGoal g2 = new SavingGoal();
        g2.setUser(demo);
        g2.setGoalName("Du lịch Đà Lạt");
        g2.setTargetAmount(new BigDecimal("12000000"));
        g2.setCurrentAmount(new BigDecimal("4500000"));
        g2.setDeadline(LocalDate.now().plusMonths(5));

        goalRepo.saveAll(List.of(g1, g2));
        log.info("Seeded demo account: {} (password: Demo@12345)", DEMO_EMAIL);
        return demo;
    }

    private void seedAdvancedFeatures(User demo, User partner) {
        Long demoId = demo.getUserId();

        // 1. Credit Card wallet with limit & utilization alert
        List<Wallet> wallets = walletRepo.findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(demoId);
        boolean hasCreditCard = wallets.stream().anyMatch(w -> w.getWalletType() == WalletType.CREDIT_CARD);
        if (!hasCreditCard) {
            Wallet cc = new Wallet(demo, "Thẻ tín dụng VIB", WalletType.CREDIT_CARD,
                    new BigDecimal("-7500000"), "💳", false);
            cc.setCreditLimit(new BigDecimal("20000000"));
            cc.setStatementDay(15);
            cc.setDueDay(5);
            walletRepo.save(cc);
        }

        // 2. Debts & Loans
        if (debtRepo.findByUser_UserIdOrderByStatusAscDueDateAsc(demoId).isEmpty()) {
            DebtLoan debt = new DebtLoan();
            debt.setUser(demo);
            debt.setType(DebtType.DEBT);
            debt.setCounterpartyName("VPBank Trả góp Laptop");
            debt.setPrincipalAmount(new BigDecimal("18000000"));
            debt.setRemainingAmount(new BigDecimal("12000000"));
            debt.setInterestRate(new BigDecimal("12.0"));
            debt.setStartDate(LocalDate.now().minusMonths(4));
            debt.setDueDate(LocalDate.now().plusDays(2));
            debt.setInstallmentMonths(12);
            debt.setMonthlyPayment(new BigDecimal("1599278"));
            debt.setStatus(DebtStatus.ACTIVE);
            debt.setNote("Trả góp MacBook Air 12 kỳ");

            DebtLoan loan = new DebtLoan();
            loan.setUser(demo);
            loan.setType(DebtType.LOAN);
            loan.setCounterpartyName("Nguyễn Hoàng Minh");
            loan.setPrincipalAmount(new BigDecimal("3000000"));
            loan.setRemainingAmount(new BigDecimal("3000000"));
            loan.setInterestRate(BigDecimal.ZERO);
            loan.setStartDate(LocalDate.now().minusDays(10));
            loan.setDueDate(LocalDate.now().plusDays(15));
            loan.setStatus(DebtStatus.ACTIVE);
            loan.setNote("Cho mượn tạm ứng tiền vé máy bay");

            debtRepo.saveAll(List.of(debt, loan));
        }

        // 3. Investments & Assets
        if (assetRepo.findByUser_UserIdOrderByCurrentValueDesc(demoId).isEmpty()) {
            InvestmentAsset stock = new InvestmentAsset();
            stock.setUser(demo);
            stock.setName("Cổ phiếu FPT");
            stock.setAssetType(AssetType.STOCK);
            stock.setQuantity(new BigDecimal("200"));
            stock.setUnit("cổ phiếu");
            stock.setCostBasis(new BigDecimal("22000000"));
            stock.setCurrentValue(new BigDecimal("27600000"));
            stock.setNote("Nắm giữ dài hạn");

            InvestmentAsset gold = new InvestmentAsset();
            gold.setUser(demo);
            gold.setName("Vàng nhẫn 9999");
            gold.setAssetType(AssetType.GOLD);
            gold.setQuantity(new BigDecimal("3"));
            gold.setUnit("chỉ");
            gold.setCostBasis(new BigDecimal("21000000"));
            gold.setCurrentValue(new BigDecimal("25200000"));

            InvestmentAsset deposit = new InvestmentAsset();
            deposit.setUser(demo);
            deposit.setName("Tiết kiệm Vietcombank 12T");
            deposit.setAssetType(AssetType.TERM_DEPOSIT);
            deposit.setQuantity(BigDecimal.ONE);
            deposit.setUnit("sổ");
            deposit.setCostBasis(new BigDecimal("50000000"));
            deposit.setCurrentValue(new BigDecimal("50000000"));
            deposit.setAnnualInterestRate(new BigDecimal("6.2"));
            deposit.setStartDate(LocalDate.now().minusMonths(2));
            deposit.setMaturityDate(LocalDate.now().plusMonths(10));

            assetRepo.saveAll(List.of(stock, gold, deposit));
        }

        // 4. Tags & Campaigns
        if (tagRepo.findByUser_UserIdOrderByNameAsc(demoId).isEmpty()) {
            Tag t1 = new Tag();
            t1.setUser(demo);
            t1.setName("#DuLichDaLat");
            t1.setColor("#6366f1");
            t1.setCampaignName("Chuyến đi Đà Lạt 4N3Đ");
            t1.setBudgetAmount(new BigDecimal("8000000"));
            t1.setStartDate(LocalDate.now().withDayOfMonth(1));
            t1.setEndDate(LocalDate.now().withDayOfMonth(1).plusDays(15));

            Tag t2 = new Tag();
            t2.setUser(demo);
            t2.setName("#HoanTien");
            t2.setColor("#10b981");
            t2.setCampaignName("Chi phí công tác chờ hoàn");

            tagRepo.saveAll(List.of(t1, t2));
        }

        // 5. Bank Webhook Config
        if (webhookRepo.findByUser_UserIdOrderByCreatedAtDesc(demoId).isEmpty()) {
            BankWebhookConfig cfg = new BankWebhookConfig();
            cfg.setUser(demo);
            cfg.setProvider(WebhookProvider.SEPAY);
            cfg.setName("Vietcombank SePay (Demo)");
            cfg.setWebhookSecret("fv_wh_demo_vcb_sepay_2026");
            cfg.setIsActive(true);
            if (!wallets.isEmpty()) {
                cfg.setTargetWallet(wallets.get(0));
            }
            webhookRepo.save(cfg);
        }

        // 6. Shared Group (Splitwise + RBAC)
        if (sharedMemberRepo.findByUser_UserIdOrderByJoinedAtDesc(demoId).isEmpty()) {
            SharedGroup group = new SharedGroup();
            group.setName("Nhóm Du lịch Đà Lạt");
            group.setDescription("Chia tiền phòng, ăn uống và thuê xe");
            group.setCreatedBy(demo);
            group = sharedGroupRepo.save(group);

            SharedGroupMember mOwner = new SharedGroupMember();
            mOwner.setGroup(group);
            mOwner.setUser(demo);
            mOwner.setRole(GroupRole.OWNER);

            SharedGroupMember mPartner = new SharedGroupMember();
            mPartner.setGroup(group);
            mPartner.setUser(partner);
            mPartner.setRole(GroupRole.EDITOR);
            sharedMemberRepo.saveAll(List.of(mOwner, mPartner));

            SharedExpense exp = new SharedExpense();
            exp.setGroup(group);
            exp.setPaidBy(demo);
            exp.setDescription("Đặt homestay Đà Lạt 2 đêm");
            exp.setTotalAmount(new BigDecimal("2400000"));
            exp.setSplitMode(SplitMode.EQUAL);
            exp.setExpenseDate(LocalDate.now().minusDays(1));
            exp.setIsSettlement(false);

            SharedExpenseSplit s1 = new SharedExpenseSplit();
            s1.setExpense(exp);
            s1.setUser(demo);
            s1.setShareAmount(new BigDecimal("1200000"));
            s1.setPercentage(new BigDecimal("50"));

            SharedExpenseSplit s2 = new SharedExpenseSplit();
            s2.setExpense(exp);
            s2.setUser(partner);
            s2.setShareAmount(new BigDecimal("1200000"));
            s2.setPercentage(new BigDecimal("50"));

            exp.setSplits(List.of(s1, s2));
            sharedExpenseRepo.save(exp);
        }
    }

    private Transaction confirmed(User user, Category cat, LocalDate date, String amount, TransactionType type, String note) {
        Transaction t = new Transaction();
        t.setUser(user);
        t.setCategory(cat);
        t.setTxDate(date);
        t.setAmount(new BigDecimal(amount));
        t.setType(type);
        t.setNote(note);
        t.setStatus(TransactionStatus.CONFIRMED);
        t.setIsDuplicateWarning(false);
        return t;
    }
}
