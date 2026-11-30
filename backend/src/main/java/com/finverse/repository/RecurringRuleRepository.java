package com.finverse.repository;

import com.finverse.entity.RecurringRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RecurringRuleRepository extends JpaRepository<RecurringRule, Long> {
    List<RecurringRule> findByUser_UserIdOrderByDayOfMonthAscRuleIdAsc(Long userId);
    Optional<RecurringRule> findByUser_UserIdAndRuleId(Long userId, Long ruleId);
}
