package com.finverse.service;

import com.finverse.dto.transaction.*;
import com.finverse.entity.*;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.TagRepository;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import com.finverse.repository.WalletRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository txRepo;
    private final CategoryRepository categoryRepo;
    private final UserRepository userRepo;
    private final WalletRepository walletRepo;
    private final TagRepository tagRepo;
    private final WalletService walletService;
    private final BudgetService budgetService;

    public TransactionService(TransactionRepository txRepo,
                              CategoryRepository categoryRepo,
                              UserRepository userRepo,
                              WalletRepository walletRepo,
                              TagRepository tagRepo,
                              WalletService walletService,
                              BudgetService budgetService) {
        this.txRepo = txRepo;
        this.categoryRepo = categoryRepo;
        this.userRepo = userRepo;
        this.walletRepo = walletRepo;
        this.tagRepo = tagRepo;
        this.walletService = walletService;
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
        if (req.walletId() != null) {
            Wallet wallet = walletRepo.findByUser_UserIdAndWalletId(userId, req.walletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại hoặc không thuộc về bạn"));
            tx.setWallet(wallet);
        }
        if (req.tagIds() != null && !req.tagIds().isEmpty()) {
            tx.setTags(new HashSet<>(tagRepo.findByUser_UserIdAndTagIdIn(userId, req.tagIds())));
        }
        Transaction saved = txRepo.save(tx);
        walletService.applyBalanceDelta(saved, +1);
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

        walletService.applyBalanceDelta(tx, -1);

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

        if (req.walletId() != null) {
            Wallet wallet = walletRepo.findByUser_UserIdAndWalletId(userId, req.walletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại hoặc không thuộc về bạn"));
            tx.setWallet(wallet);
        }
        if (req.tagIds() != null) {
            tx.setTags(req.tagIds().isEmpty()
                    ? new HashSet<>()
                    : new HashSet<>(tagRepo.findByUser_UserIdAndTagIdIn(userId, req.tagIds())));
        }

        Transaction saved = txRepo.save(tx);
        walletService.applyBalanceDelta(saved, +1);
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
        walletService.applyBalanceDelta(tx, -1);
        txRepo.delete(tx);
    }

    /** Paginated, filtered list of transactions */
    @Transactional(readOnly = true)
    public Page<TransactionResponse> list(Long userId, TransactionStatus status,
                                          TransactionType type, Long categoryId,
                                          Long tagId,
                                          String keyword, LocalDate from, LocalDate to,
                                          int page, int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        return txRepo.findFiltered(userId, status, type, categoryId, tagId, keyword, from, to, pageable)
                     .map(this::toResponse);
    }

    public Page<TransactionResponse> list(Long userId, TransactionStatus status,
                                          TransactionType type, Long categoryId,
                                          String keyword, LocalDate from, LocalDate to,
                                          int page, int size) {
        return list(userId, status, type, categoryId, null, keyword, from, to, page, size);
    }

    /** Confirm a single DRAFT transaction (e.g. from Recurring or AI Chat-to-Tx) */
    @Transactional
    public TransactionResponse confirmDraft(Long userId, Long txId) {
        Transaction tx = txRepo.findByUser_UserIdAndTxId(userId, txId)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch không tồn tại hoặc không thuộc về bạn"));
        if (tx.getStatus() == TransactionStatus.CONFIRMED) {
            return toResponse(tx);
        }
        tx.setStatus(TransactionStatus.CONFIRMED);
        Transaction saved = txRepo.save(tx);
        walletService.applyBalanceDelta(saved, +1);
        if (saved.getType() == TransactionType.EXPENSE && saved.getCategory() != null) {
            budgetService.checkAndRecordAlerts(userId, saved.getCategory().getCategoryId(), saved.getTxDate());
        }
        return toResponse(saved);
    }

    /** Split one transaction into 2+ transactions whose amounts sum to the original */
    @Transactional
    public java.util.List<TransactionResponse> splitTransaction(Long userId, Long txId, SplitTransactionRequest req) {
        Transaction original = txRepo.findByUser_UserIdAndTxId(userId, txId)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch không tồn tại hoặc không thuộc về bạn"));
        if (original.getType() == TransactionType.TRANSFER) {
            throw new BadRequestException("Không thể tách giao dịch chuyển khoản nội bộ");
        }
        java.math.BigDecimal sum = req.parts().stream()
                .map(SplitTransactionRequest.SplitPart::amount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        if (sum.compareTo(original.getAmount()) != 0) {
            throw new BadRequestException("Tổng số tiền các phần tách (" + sum + ") phải bằng số tiền gốc (" + original.getAmount() + ")");
        }

        walletService.applyBalanceDelta(original, -1);

        java.util.List<Transaction> created = new java.util.ArrayList<>();
        for (SplitTransactionRequest.SplitPart part : req.parts()) {
            Category cat = original.getCategory();
            if (part.categoryId() != null) {
                cat = categoryRepo.findByUser_UserIdAndCategoryId(userId, part.categoryId())
                        .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại"));
                if (cat.getType() != original.getType()) {
                    throw new BadRequestException("Loại danh mục không khớp với loại giao dịch");
                }
            }
            Transaction t = new Transaction();
            t.setUser(original.getUser());
            t.setCategory(cat);
            t.setWallet(original.getWallet());
            t.setTxDate(original.getTxDate());
            t.setAmount(part.amount());
            t.setType(original.getType());
            t.setNote(part.note() != null && !part.note().isBlank() ? part.note().trim() : original.getNote());
            t.setStatus(original.getStatus());
            t.setIsDuplicateWarning(false);
            created.add(t);
        }

        txRepo.delete(original);
        java.util.List<Transaction> saved = txRepo.saveAll(created);
        for (Transaction s : saved) {
            walletService.applyBalanceDelta(s, +1);
            if (s.getStatus() == TransactionStatus.CONFIRMED
                    && s.getType() == TransactionType.EXPENSE
                    && s.getCategory() != null) {
                budgetService.checkAndRecordAlerts(userId, s.getCategory().getCategoryId(), s.getTxDate());
            }
        }
        return saved.stream().map(this::toResponse).toList();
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
        Wallet w = tx.getWallet();
        Wallet tw = tx.getTargetWallet();
        List<TransactionResponse.TagRef> tagRefs = tx.getTags() == null ? List.of() :
                tx.getTags().stream()
                        .map(tg -> new TransactionResponse.TagRef(tg.getTagId(), tg.getName(), tg.getColor()))
                        .toList();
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
                tx.getBatch() != null ? tx.getBatch().getBatchId() : null,
                w != null ? w.getWalletId() : null,
                w != null ? w.getName() : null,
                w != null ? w.getIcon() : null,
                tw != null ? tw.getWalletId() : null,
                tw != null ? tw.getName() : null,
                tagRefs
        );
    }
}
