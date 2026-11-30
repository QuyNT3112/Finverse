package com.finverse.service;

import com.finverse.dto.transaction.*;
import com.finverse.entity.*;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class TransactionService {

    private final TransactionRepository txRepo;
    private final CategoryRepository categoryRepo;
    private final UserRepository userRepo;
    private final BudgetService budgetService;

    public TransactionService(TransactionRepository txRepo,
                               CategoryRepository categoryRepo,
                               UserRepository userRepo,
                               BudgetService budgetService) {
        this.txRepo = txRepo;
        this.categoryRepo = categoryRepo;
        this.userRepo = userRepo;
        this.budgetService = budgetService;
    }

    /** Create a manual CONFIRMED transaction */
    @Transactional
    public TransactionResponse create(Long userId, CreateTransactionRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        Category category = null;
        if (req.categoryId() != null) {
            category = categoryRepo.findByUser_UserIdAndCategoryId(userId, req.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Danh mục không tồn tại hoặc không thuộc về bạn"));
            // Type consistency check
            if (category.getType() != req.type()) {
                throw new BadRequestException(
                        "Loại danh mục (" + category.getType() + ") không khớp với loại giao dịch (" + req.type() + ")");
            }
        }

        Transaction tx = Transaction.manual(user, req.txDate(), req.amount(), req.type(), req.note(), category);
        Transaction saved = txRepo.save(tx);
        if (saved.getType() == TransactionType.EXPENSE && saved.getCategory() != null) {
            budgetService.checkAndRecordAlerts(userId, saved.getCategory().getCategoryId(), saved.getTxDate());
        }
        return toResponse(saved);
    }

    /** Update an existing CONFIRMED transaction (user must own it) */
    @Transactional
    public TransactionResponse update(Long userId, Long txId, UpdateTransactionRequest req) {
        Transaction tx = txRepo.findByUser_UserIdAndTxId(userId, txId)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch không tồn tại hoặc không thuộc về bạn"));

        if (req.txDate() != null)   tx.setTxDate(req.txDate());
        if (req.amount() != null)   tx.setAmount(req.amount());
        if (req.type() != null)     tx.setType(req.type());
        if (req.note() != null)     tx.setNote(req.note());

        if (req.categoryId() != null) {
            Category cat = categoryRepo.findByUser_UserIdAndCategoryId(userId, req.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại hoặc không thuộc về bạn"));
            if (cat.getType() != tx.getType()) {
                throw new BadRequestException(
                        "Loại danh mục (" + cat.getType() + ") không khớp với loại giao dịch (" + tx.getType() + ")");
            }
            tx.setCategory(cat);
        }

        Transaction saved = txRepo.save(tx);
        if (saved.getStatus() == TransactionStatus.CONFIRMED
                && saved.getType() == TransactionType.EXPENSE
                && saved.getCategory() != null) {
            budgetService.checkAndRecordAlerts(userId, saved.getCategory().getCategoryId(), saved.getTxDate());
        }
        return toResponse(saved);
    }

    /** Delete a transaction (user must own it) */
    @Transactional
    public void delete(Long userId, Long txId) {
        Transaction tx = txRepo.findByUser_UserIdAndTxId(userId, txId)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch không tồn tại hoặc không thuộc về bạn"));
        txRepo.delete(tx);
    }

    /** Paginated, filtered list of transactions */
    @Transactional(readOnly = true)
    public Page<TransactionResponse> list(Long userId, TransactionStatus status,
                                          TransactionType type, Long categoryId,
                                          String keyword, LocalDate from, LocalDate to,
                                          int page, int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        return txRepo.findFiltered(userId, status, type, categoryId, keyword, from, to, pageable)
                     .map(this::toResponse);
    }

    /** Get single transaction by ID (user ownership enforced) */
    @Transactional(readOnly = true)
    public TransactionResponse getById(Long userId, Long txId) {
        return txRepo.findByUser_UserIdAndTxId(userId, txId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch không tồn tại hoặc không thuộc về bạn"));
    }

    // ── Mapper ────────────────────────────────────────────────────────

    public TransactionResponse toResponse(Transaction tx) {
        Category cat = tx.getCategory();
        return new TransactionResponse(
                tx.getTxId(),
                tx.getTxDate(),
                tx.getAmount(),
                tx.getType(),
                tx.getNote(),
                tx.getStatus(),
                tx.getAiConfidence(),
                tx.getIsDuplicateWarning(),
                cat != null ? cat.getCategoryId() : null,
                cat != null ? cat.getName() : null,
                cat != null ? cat.getIcon() : null,
                tx.getBatch() != null ? tx.getBatch().getBatchId() : null
        );
    }
}
