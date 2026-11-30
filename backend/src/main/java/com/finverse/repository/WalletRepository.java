package com.finverse.repository;

import com.finverse.entity.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {
    List<Wallet> findByUser_UserIdOrderByIsDefaultDescWalletIdAsc(Long userId);
    Optional<Wallet> findByUser_UserIdAndWalletId(Long userId, Long walletId);
    boolean existsByUser_UserId(Long userId);
}
