package com.finverse.service;

import com.finverse.config.DefaultWalletSeeder;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.dto.wallet.*;
import com.finverse.entity.Transaction;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.entity.Wallet;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import com.finverse.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class WalletService {

    private final WalletRepository walletRepo;
    private final UserRepository userRepo;
    private final TransactionRepository txRepo;
    private final DefaultWalletSeeder walletSeeder;

    public WalletService(
            WalletRepository walletRepo,
            UserRepository userRepo,
            TransactionRepository txRepo,
            DefaultWalletSeeder walletSeeder
    ) {
        this.walletRepo = walletRepo;
        this.userRepo = userRepo;
        this.txRepo = txRepo;
        this.walletSeeder = walletSeeder;
    }

    @Transactional
    public WalletSummaryResponse list(Long userId) {
        List<Wallet> wallets = walletRepo.findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(userId);
        if (wallets.isEmpty()) {
            User user = userRepo.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));
            walletSeeder.seedDefaultWallets(user);
            wallets = walletRepo.findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(userId);
        }

        BigDecimal totalNetWorth = wallets.stream()
                .map(Wallet::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new WalletSummaryResponse(
                totalNetWorth,
                wallets.stream().map(this::toResponse).toList()
        );
    }

    @Transactional
    public WalletResponse create(Long userId, CreateWalletRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        boolean isDef = Boolean.TRUE.equals(req.isDefault());
        if (isDef) {
            clearDefaultFlag(userId);
        }

        Wallet w = new Wallet();
        w.setUser(user);
        w.setName(req.name().trim());
        w.setWalletType(req.walletType());
        w.setBalance(req.initialBalance() != null ? req.initialBalance() : BigDecimal.ZERO);
        w.setIcon(req.icon() != null && !req.icon().isBlank() ? req.icon().trim() : defaultIcon(req.walletType()));
        w.setIsDefault(isDef);
        if (req.walletType() == Wallet.WalletType.CREDIT_CARD) {
            w.setCreditLimit(req.creditLimit());
            w.setStatementDay(req.statementDay());
            w.setDueDay(req.dueDay());
        }

        return toResponse(walletRepo.save(w));
    }

    @Transactional
    public WalletResponse update(Long userId, Long walletId, UpdateWalletRequest req) {
        Wallet w = walletRepo.findByUser_UserIdAndWalletId(userId, walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại hoặc không thuộc về bạn"));

        if (req.name() != null && !req.name().isBlank()) {
            w.setName(req.name().trim());
        }
        if (req.walletType() != null) {
            w.setWalletType(req.walletType());
        }
        if (req.balance() != null) {
            w.setBalance(req.balance());
        }
        if (req.icon() != null && !req.icon().isBlank()) {
            w.setIcon(req.icon().trim());
        }
        if (Boolean.TRUE.equals(req.isDefault())) {
            clearDefaultFlag(userId);
            w.setIsDefault(true);
        } else if (Boolean.FALSE.equals(req.isDefault())) {
            w.setIsDefault(false);
        }
        if (req.creditLimit() != null) {
            w.setCreditLimit(req.creditLimit());
        }
        if (req.statementDay() != null) {
            w.setStatementDay(req.statementDay());
        }
        if (req.dueDay() != null) {
            w.setDueDay(req.dueDay());
        }

        return toResponse(walletRepo.save(w));
    }

    @Transactional
    public void delete(Long userId, Long walletId) {
        Wallet w = walletRepo.findByUser_UserIdAndWalletId(userId, walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Ví không tồn tại hoặc không thuộc về bạn"));
        walletRepo.delete(w);
    }

    @Transactional
    public TransactionResponse transfer(Long userId, TransferRequest req) {
        if (req.fromWalletId().equals(req.toWalletId())) {
            throw new BadRequestException("Ví nguồn và ví đích phải khác nhau");
        }
        Wallet from = walletRepo.findByUser_UserIdAndWalletId(userId, req.fromWalletId())
                .orElseThrow(() -> new ResourceNotFoundException("Ví nguồn không tồn tại"));
        Wallet to = walletRepo.findByUser_UserIdAndWalletId(userId, req.toWalletId())
                .orElseThrow(() -> new ResourceNotFoundException("Ví đích không tồn tại"));

        from.setBalance(from.getBalance().subtract(req.amount()));
        to.setBalance(to.getBalance().add(req.amount()));
        walletRepo.save(from);
        walletRepo.save(to);

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        Transaction tx = new Transaction();
        tx.setUser(user);
        tx.setWallet(from);
        tx.setTargetWallet(to);
        tx.setTxDate(req.txDate() != null ? req.txDate() : LocalDate.now());
        tx.setAmount(req.amount());
        tx.setType(TransactionType.TRANSFER);
        tx.setNote(req.note() != null && !req.note().isBlank()
                ? req.note().trim()
                : "Chuyển khoản: " + from.getName() + " -> " + to.getName());
        tx.setStatus(TransactionStatus.CONFIRMED);
        tx.setIsDuplicateWarning(false);

        Transaction saved = txRepo.save(tx);
        return new TransactionResponse(
                saved.getTxId(),
                saved.getTxDate(),
                saved.getAmount(),
                saved.getType(),
                saved.getNote(),
                saved.getStatus(),
                saved.getAiConfidence(),
                saved.getIsDuplicateWarning(),
                null, null, null, null,
                from.getWalletId(), from.getName(), from.getIcon(),
                to.getWalletId(), to.getName(),
                List.of()
        );
    }

    /**
     * Adjusts wallet balances when a CONFIRMED transaction is created/confirmed (sign = +1)
     * or reverted/deleted (sign = -1).
     */
    @Transactional
    public void applyBalanceDelta(Transaction tx, int sign) {
        if (tx.getStatus() != TransactionStatus.CONFIRMED || tx.getWallet() == null) {
            return;
        }
        BigDecimal delta = tx.getAmount().multiply(BigDecimal.valueOf(sign));
        Wallet w = tx.getWallet();
        if (tx.getType() == TransactionType.INCOME) {
            w.setBalance(w.getBalance().add(delta));
            walletRepo.save(w);
        } else if (tx.getType() == TransactionType.EXPENSE) {
            w.setBalance(w.getBalance().subtract(delta));
            walletRepo.save(w);
        } else if (tx.getType() == TransactionType.TRANSFER && tx.getTargetWallet() != null) {
            w.setBalance(w.getBalance().subtract(delta));
            Wallet target = tx.getTargetWallet();
            target.setBalance(target.getBalance().add(delta));
            walletRepo.save(w);
            walletRepo.save(target);
        }
    }

    private void clearDefaultFlag(Long userId) {
        List<Wallet> all = walletRepo.findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(userId);
        for (Wallet item : all) {
            if (Boolean.TRUE.equals(item.getIsDefault())) {
                item.setIsDefault(false);
                walletRepo.save(item);
            }
        }
    }

    private String defaultIcon(Wallet.WalletType type) {
        return switch (type) {
            case CASH -> "💵";
            case BANK -> "🏦";
            case EWALLET -> "📱";
            case CREDIT_CARD -> "💳";
        };
    }

    private WalletResponse toResponse(Wallet w) {
        BigDecimal creditUsed = BigDecimal.ZERO;
        double utilizationPercent = 0.0;
        boolean creditAlert = false;

        if (w.getWalletType() == Wallet.WalletType.CREDIT_CARD) {
            if (w.getBalance() != null && w.getBalance().compareTo(BigDecimal.ZERO) < 0) {
                creditUsed = w.getBalance().abs();
            }
            if (w.getCreditLimit() != null && w.getCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
                utilizationPercent = creditUsed
                        .multiply(BigDecimal.valueOf(100))
                        .divide(w.getCreditLimit(), 1, RoundingMode.HALF_UP)
                        .doubleValue();
                creditAlert = utilizationPercent >= 30.0;
            }
        }

        return new WalletResponse(
                w.getWalletId(),
                w.getName(),
                w.getWalletType(),
                w.getBalance(),
                w.getIcon(),
                Boolean.TRUE.equals(w.getIsDefault()),
                w.getCreditLimit(),
                w.getStatementDay(),
                w.getDueDay(),
                creditUsed,
                utilizationPercent,
                creditAlert,
                w.getCreatedAt()
        );
    }
}
