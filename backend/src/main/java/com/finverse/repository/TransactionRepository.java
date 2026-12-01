package com.finverse.repository;

import com.finverse.entity.Transaction;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByUser_UserIdAndTxId(Long userId, Long txId);

    // ── Paginated filtered query for the transaction list screen ──────
    @Query("""
        SELECT DISTINCT t FROM Transaction t
        LEFT JOIN t.tags tg
        WHERE t.user.userId = :userId
          AND (:status IS NULL OR t.status = :status)
          AND (:type IS NULL OR t.type = :type)
          AND (:categoryId IS NULL OR t.category.categoryId = :categoryId)
          AND (:tagId IS NULL OR tg.tagId = :tagId)
          AND (:keyword IS NULL OR LOWER(t.note) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:from IS NULL OR t.txDate >= :from)
          AND (:to IS NULL OR t.txDate <= :to)
        ORDER BY t.txDate DESC, t.txId DESC
        """)
    Page<Transaction> findFiltered(
        @Param("userId") Long userId,
        @Param("status") TransactionStatus status,
        @Param("type") TransactionType type,
        @Param("categoryId") Long categoryId,
        @Param("tagId") Long tagId,
        @Param("keyword") String keyword,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        Pageable pageable
    );

    List<Transaction> findByUser_UserIdAndStatusAndTags_TagId(Long userId, TransactionStatus status, Long tagId);

    // ── Deterministic aggregation queries (CONFIRMED only) ────────────

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.userId = :userId
          AND t.status = 'CONFIRMED'
          AND t.type = :type
          AND t.txDate >= :from
          AND t.txDate <= :to
        """)
    BigDecimal sumByUserAndTypeAndPeriod(
        @Param("userId") Long userId,
        @Param("type") TransactionType type,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );

    // ── Duplicate detection: same user, confirmed, same date+amount+note ─
    @Query("""
        SELECT COUNT(t) > 0 FROM Transaction t
        WHERE t.user.userId = :userId
          AND t.status = 'CONFIRMED'
          AND t.txDate = :txDate
          AND t.amount = :amount
          AND LOWER(t.note) = LOWER(:note)
        """)
    boolean existsDuplicate(
        @Param("userId") Long userId,
        @Param("txDate") LocalDate txDate,
        @Param("amount") BigDecimal amount,
        @Param("note") String note
    );

    // ── All DRAFT transactions for a batch ────────────────────────────
    List<Transaction> findByBatch_BatchIdAndUser_UserId(Long batchId, Long userId);

    List<Transaction> findByBatch_BatchIdAndUser_UserIdAndStatus(Long batchId, Long userId, TransactionStatus status);

    @Query("""
        SELECT t FROM Transaction t
        WHERE t.user.userId = :userId
          AND t.status = 'CONFIRMED'
          AND t.txDate = :txDate
          AND t.amount = :amount
        """)
    List<Transaction> findConfirmedByUserAndDateAndAmount(
        @Param("userId") Long userId,
        @Param("txDate") LocalDate txDate,
        @Param("amount") BigDecimal amount
    );

    // ── Budget utilization: sum CONFIRMED EXPENSE for category+month ──
    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user.userId = :userId
          AND t.status = 'CONFIRMED'
          AND t.type = 'EXPENSE'
          AND t.category.categoryId = :categoryId
          AND t.txDate >= :from
          AND t.txDate <= :to
        """)
    BigDecimal sumConfirmedExpenseForCategoryAndPeriod(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );

    @Query("""
        SELECT c.categoryId, COALESCE(c.name, 'Chưa phân loại'), COALESCE(c.icon, '📦'), COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        LEFT JOIN t.category c
        WHERE t.user.userId = :userId
          AND t.status = 'CONFIRMED'
          AND t.type = 'EXPENSE'
          AND t.txDate >= :from
          AND t.txDate <= :to
        GROUP BY c.categoryId, c.name, c.icon
        ORDER BY SUM(t.amount) DESC
        """)
    List<Object[]> sumConfirmedExpenseByCategoryAndPeriod(
        @Param("userId") Long userId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );

    List<Transaction> findTop5ByUser_UserIdAndStatusAndTypeAndTxDateBetweenOrderByAmountDesc(
        Long userId,
        TransactionStatus status,
        TransactionType type,
        LocalDate from,
        LocalDate to
    );
}
