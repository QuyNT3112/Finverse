package com.finverse.service;

import com.finverse.dto.goal.*;
import com.finverse.entity.SavingGoal;
import com.finverse.entity.User;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.SavingGoalRepository;
import com.finverse.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SavingGoalService {

    private final SavingGoalRepository goalRepo;
    private final UserRepository userRepo;

    public SavingGoalService(SavingGoalRepository goalRepo, UserRepository userRepo) {
        this.goalRepo = goalRepo;
        this.userRepo = userRepo;
    }

    @Transactional(readOnly = true)
    public List<SavingGoalResponse> list(Long userId) {
        return goalRepo.findByUser_UserIdOrderByDeadlineAsc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SavingGoalResponse create(Long userId, CreateSavingGoalRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        SavingGoal goal = new SavingGoal();
        goal.setUser(user);
        goal.setGoalName(req.goalName().trim());
        goal.setTargetAmount(req.targetAmount());
        goal.setCurrentAmount(req.currentAmount() != null ? req.currentAmount() : BigDecimal.ZERO);
        goal.setDeadline(req.deadline());

        return toResponse(goalRepo.save(goal));
    }

    @Transactional
    public SavingGoalResponse update(Long userId, Long goalId, UpdateSavingGoalRequest req) {
        SavingGoal goal = goalRepo.findByUser_UserIdAndGoalId(userId, goalId)
                .orElseThrow(() -> new ResourceNotFoundException("Mục tiêu tiết kiệm không tồn tại hoặc không thuộc về bạn"));

        if (req.goalName() != null && !req.goalName().isBlank()) {
            goal.setGoalName(req.goalName().trim());
        }
        if (req.targetAmount() != null) {
            goal.setTargetAmount(req.targetAmount());
        }
        if (req.currentAmount() != null) {
            goal.setCurrentAmount(req.currentAmount());
        }
        if (req.deadline() != null) {
            goal.setDeadline(req.deadline());
        }

        return toResponse(goalRepo.save(goal));
    }

    @Transactional
    public SavingGoalResponse deposit(Long userId, Long goalId, DepositGoalRequest req) {
        SavingGoal goal = goalRepo.findByUser_UserIdAndGoalId(userId, goalId)
                .orElseThrow(() -> new ResourceNotFoundException("Mục tiêu tiết kiệm không tồn tại hoặc không thuộc về bạn"));

        BigDecimal current = goal.getCurrentAmount() != null ? goal.getCurrentAmount() : BigDecimal.ZERO;
        goal.setCurrentAmount(current.add(req.amount()));
        return toResponse(goalRepo.save(goal));
    }

    @Transactional
    public void delete(Long userId, Long goalId) {
        SavingGoal goal = goalRepo.findByUser_UserIdAndGoalId(userId, goalId)
                .orElseThrow(() -> new ResourceNotFoundException("Mục tiêu tiết kiệm không tồn tại hoặc không thuộc về bạn"));
        goalRepo.delete(goal);
    }

    private SavingGoalResponse toResponse(SavingGoal goal) {
        BigDecimal target = goal.getTargetAmount();
        BigDecimal current = goal.getCurrentAmount() != null ? goal.getCurrentAmount() : BigDecimal.ZERO;
        BigDecimal remaining = target.subtract(current).max(BigDecimal.ZERO);
        boolean completed = remaining.compareTo(BigDecimal.ZERO) == 0;

        double progressPercent = 0.0;
        if (target.compareTo(BigDecimal.ZERO) > 0) {
            progressPercent = current.multiply(BigDecimal.valueOf(100))
                    .divide(target, 1, RoundingMode.HALF_UP)
                    .min(BigDecimal.valueOf(100))
                    .doubleValue();
        }

        long monthsBetween = ChronoUnit.MONTHS.between(YearMonth.now(), YearMonth.from(goal.getDeadline()));
        long remainingMonths = Math.max(1L, monthsBetween);

        BigDecimal monthlyRequired = completed
                ? BigDecimal.ZERO
                : remaining.divide(BigDecimal.valueOf(remainingMonths), 0, RoundingMode.CEILING);

        return new SavingGoalResponse(
                goal.getGoalId(),
                goal.getGoalName(),
                target,
                current,
                remaining,
                progressPercent,
                goal.getDeadline(),
                monthsBetween > 0 ? monthsBetween : 0L,
                monthlyRequired,
                completed
        );
    }
}
