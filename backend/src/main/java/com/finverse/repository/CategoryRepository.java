package com.finverse.repository;

import com.finverse.entity.Category;
import com.finverse.entity.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByUser_UserIdOrderByTypeAscNameAsc(Long userId);
    List<Category> findByUser_UserIdAndTypeOrderByNameAsc(Long userId, TransactionType type);
    Optional<Category> findByUser_UserIdAndCategoryId(Long userId, Long categoryId);
    boolean existsByUser_UserIdAndCategoryId(Long userId, Long categoryId);
}
