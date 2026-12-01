package com.finverse.repository;

import com.finverse.entity.DebtLoan;
import com.finverse.entity.DebtLoan.DebtStatus;
import com.finverse.entity.DebtLoan.DebtType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DebtLoanRepository extends JpaRepository<DebtLoan, Long> {
    List<DebtLoan> findByUser_UserIdOrderByStatusAscDueDateAsc(Long userId);
    Optional<DebtLoan> findByUser_UserIdAndDebtId(Long userId, Long debtId);
    List<DebtLoan> findByUser_UserIdAndStatusAndType(Long userId, DebtStatus status, DebtType type);
    List<DebtLoan> findByStatusAndDueDateLessThanEqual(DebtStatus status, LocalDate cutoffDate);
}
