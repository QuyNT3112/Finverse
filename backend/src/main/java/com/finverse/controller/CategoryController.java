package com.finverse.controller;

import com.finverse.dto.category.CategoryResponse;
import com.finverse.dto.category.CreateCategoryRequest;
import com.finverse.entity.TransactionType;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> list(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @RequestParam(required = false) TransactionType type
    ) {
        if (type != null) {
            return ResponseEntity.ok(categoryService.listByType(principal.getUserId(), type));
        }
        return ResponseEntity.ok(categoryService.listAll(principal.getUserId()));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateCategoryRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryService.create(principal.getUserId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        categoryService.delete(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Danh mục đã được xóa"));
    }
}
