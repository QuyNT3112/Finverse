package com.finverse.service;

import com.finverse.dto.category.CategoryResponse;
import com.finverse.dto.category.CreateCategoryRequest;
import com.finverse.entity.Category;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.exception.DuplicateResourceException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepo;
    private final UserRepository userRepo;

    public CategoryService(CategoryRepository categoryRepo, UserRepository userRepo) {
        this.categoryRepo = categoryRepo;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll(Long userId) {
        return categoryRepo.findByUser_UserIdOrderByTypeAscNameAsc(userId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listByType(Long userId, TransactionType type) {
        return categoryRepo.findByUser_UserIdAndTypeOrderByNameAsc(userId, type)
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse create(Long userId, CreateCategoryRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));
        Category cat = new Category(user, req.name().trim(), req.type(), req.icon());
        return toResponse(categoryRepo.save(cat));
    }

    @Transactional
    public void delete(Long userId, Long categoryId) {
        Category cat = categoryRepo.findByUser_UserIdAndCategoryId(userId, categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại hoặc không thuộc về bạn"));
        categoryRepo.delete(cat);
    }

    public CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getCategoryId(), c.getName(), c.getType(), c.getIcon());
    }
}
