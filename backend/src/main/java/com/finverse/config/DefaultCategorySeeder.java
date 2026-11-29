package com.finverse.config;

import com.finverse.entity.Category;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.repository.CategoryRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Seeds 10 default categories (5 INCOME + 5 EXPENSE) for a newly registered user.
 * Called from AuthService.register() within the same transaction.
 */
@Component
public class DefaultCategorySeeder {

    private final CategoryRepository categoryRepository;

    public DefaultCategorySeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public void seedDefaultCategories(User user) {
        List<Category> defaults = List.of(
            // INCOME
            new Category(user, "Lương & Thu nhập",        TransactionType.INCOME,  "💰"),
            new Category(user, "Thưởng",                   TransactionType.INCOME,  "🎁"),
            new Category(user, "Đầu tư & Cổ tức",         TransactionType.INCOME,  "📈"),
            new Category(user, "Kinh doanh phụ",           TransactionType.INCOME,  "🏪"),
            new Category(user, "Thu nhập khác",             TransactionType.INCOME,  "💵"),
            // EXPENSE
            new Category(user, "Ăn uống",                  TransactionType.EXPENSE, "🍜"),
            new Category(user, "Di chuyển & Xăng xe",      TransactionType.EXPENSE, "🚗"),
            new Category(user, "Nhà ở & Tiện ích",         TransactionType.EXPENSE, "🏠"),
            new Category(user, "Mua sắm",                  TransactionType.EXPENSE, "🛒"),
            new Category(user, "Giải trí & Du lịch",       TransactionType.EXPENSE, "🎉"),
            new Category(user, "Sức khỏe & Y tế",          TransactionType.EXPENSE, "🏥"),
            new Category(user, "Giáo dục",                 TransactionType.EXPENSE, "📚"),
            new Category(user, "Tiết kiệm & Đầu tư",       TransactionType.EXPENSE, "🏦"),
            new Category(user, "Chi phí khác",              TransactionType.EXPENSE, "📋")
        );
        categoryRepository.saveAll(defaults);
    }
}
