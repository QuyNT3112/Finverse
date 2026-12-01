package com.finverse.dto.shared;

import com.finverse.entity.SharedExpense.SplitMode;
import com.finverse.entity.SharedGroupMember.GroupRole;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SharedGroupResponse(
        Long groupId,
        String name,
        String description,
        Long linkedWalletId,
        String linkedWalletName,
        BigDecimal linkedWalletBalance,
        GroupRole myRole,
        BigDecimal totalGroupSpent,
        List<MemberDto> members,
        List<MemberBalanceDto> balances,
        List<SettlementDto> settlements,
        List<ExpenseDto> expenses,
        LocalDateTime createdAt
) {
    public record MemberDto(Long userId, String fullName, String email, GroupRole role) {}
    public record MemberBalanceDto(Long userId, String fullName, BigDecimal netBalance) {}
    public record SettlementDto(Long fromUserId, String fromName, Long toUserId, String toName, BigDecimal amount) {}
    public record SplitDto(Long userId, String fullName, BigDecimal shareAmount, BigDecimal percentage) {}
    public record ExpenseDto(
            Long expenseId,
            Long paidByUserId,
            String paidByName,
            String description,
            BigDecimal totalAmount,
            SplitMode splitMode,
            LocalDate expenseDate,
            boolean isSettlement,
            List<SplitDto> splits
    ) {}
}
