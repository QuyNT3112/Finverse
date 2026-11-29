package com.finverse.repository;

import com.finverse.entity.SavingGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SavingGoalRepository extends JpaRepository<SavingGoal, Long> {
    List<SavingGoal> findByUser_UserIdOrderByDeadlineAsc(Long userId);
    Optional<SavingGoal> findByUser_UserIdAndGoalId(Long userId, Long goalId);
}
