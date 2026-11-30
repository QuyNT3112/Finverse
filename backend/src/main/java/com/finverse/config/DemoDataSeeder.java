package com.finverse.config;

import com.finverse.entity.*;
import com.finverse.entity.Transaction.TransactionStatus;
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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Seeds a demo account (demo@finverse.vn / Demo@12345) with sample CONFIRMED transactions,
 * budgets, and saving goals if not already present.
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    public static final String DEMO_EMAIL = "demo@finverse.vn";

    private final UserRepository userRepo;
    private final CategoryRepository categoryRepo;
    private final TransactionRepository txRepo;
    private final BudgetRepository budgetRepo;
    private final SavingGoalRepository goalRepo;
    private final DefaultCategorySeeder categorySeeder;
    private final DefaultWalletSeeder walletSeeder;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            UserRepository userRepo,
            CategoryRepository categoryRepo,
            TransactionRepository txRepo,
            BudgetRepository budgetRepo,
            SavingGoalRepository goalRepo,
            DefaultCategorySeeder categorySeeder,
            DefaultWalletSeeder walletSeeder,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepo = userRepo;
        this.categoryRepo = categoryRepo;
        this.txRepo = txRepo;
        this.budgetRepo = budgetRepo;
        this.goalRepo = goalRepo;
        this.categorySeeder = categorySeeder;
        this.walletSeeder = walletSeeder;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepo.existsByEmailIgnoreCase(DEMO_EMAIL)) {
            return;
        }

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
                // Previous month
                confirmed(demo, cats.get("Lương & Thu nhập"), prev.atDay(1), "25000000", TransactionType.INCOME, "Lương tháng trước"),
                confirmed(demo, cats.get("Nhà ở & Tiện ích"), prev.atDay(2), "5500000", TransactionType.EXPENSE, "Tiền thuê căn hộ tháng trước"),
                confirmed(demo, cats.get("Ăn uống"), prev.atDay(12), "2800000", TransactionType.EXPENSE, "Tổng chi ăn uống tháng trước"),
                confirmed(demo, cats.get("Mua sắm"), prev.atDay(15), "1900000", TransactionType.EXPENSE, "Mua sắm đồ gia dụng")
        );
        txRepo.saveAll(txs);

        // Budgets for current month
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

        // Saving goals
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
