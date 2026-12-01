package com.finverse.service;

import com.finverse.dto.shared.*;
import com.finverse.dto.shared.SharedGroupResponse.*;
import com.finverse.entity.*;
import com.finverse.entity.SharedExpense.SplitMode;
import com.finverse.entity.SharedGroupMember.GroupRole;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.DuplicateResourceException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class SharedGroupService {

    private final SharedGroupRepository groupRepo;
    private final SharedGroupMemberRepository memberRepo;
    private final SharedExpenseRepository expenseRepo;
    private final UserRepository userRepo;
    private final WalletRepository walletRepo;

    public SharedGroupService(
            SharedGroupRepository groupRepo,
            SharedGroupMemberRepository memberRepo,
            SharedExpenseRepository expenseRepo,
            UserRepository userRepo,
            WalletRepository walletRepo
    ) {
        this.groupRepo = groupRepo;
        this.memberRepo = memberRepo;
        this.expenseRepo = expenseRepo;
        this.userRepo = userRepo;
        this.walletRepo = walletRepo;
    }

    @Transactional(readOnly = true)
    public List<SharedGroupResponse> listMyGroups(Long userId) {
        return memberRepo.findByUser_UserIdOrderByJoinedAtDesc(userId).stream()
                .map(m -> toResponse(m.getGroup(), m.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SharedGroupResponse getGroup(Long userId, Long groupId) {
        SharedGroupMember membership = requireMember(userId, groupId);
        return toResponse(membership.getGroup(), membership.getRole());
    }

    @Transactional
    public SharedGroupResponse createGroup(Long userId, CreateSharedGroupRequest req) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        SharedGroup group = new SharedGroup();
        group.setName(req.name().trim());
        group.setDescription(req.description() != null ? req.description().trim() : null);
        group.setCreatedBy(user);

        if (req.linkedWalletId() != null) {
            Wallet w = walletRepo.findByUser_UserIdAndWalletId(userId, req.linkedWalletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ví liên kết không tồn tại"));
            group.setLinkedWallet(w);
        }

        SharedGroup savedGroup = groupRepo.save(group);

        SharedGroupMember owner = new SharedGroupMember();
        owner.setGroup(savedGroup);
        owner.setUser(user);
        owner.setRole(GroupRole.OWNER);
        memberRepo.save(owner);

        return toResponse(savedGroup, GroupRole.OWNER);
    }

    @Transactional
    public SharedGroupResponse inviteMember(Long userId, Long groupId, InviteMemberRequest req) {
        SharedGroupMember actor = requireOwner(userId, groupId);
        User targetUser = userRepo.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với email: " + req.email()));

        if (memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, targetUser.getUserId()).isPresent()) {
            throw new DuplicateResourceException("Thành viên này đã ở trong nhóm");
        }

        SharedGroupMember member = new SharedGroupMember();
        member.setGroup(actor.getGroup());
        member.setUser(targetUser);
        member.setRole(req.role());
        memberRepo.save(member);

        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public SharedGroupResponse updateMemberRole(Long userId, Long groupId, Long targetUserId, GroupRole newRole) {
        SharedGroupMember actor = requireOwner(userId, groupId);
        if (userId.equals(targetUserId) && newRole != GroupRole.OWNER) {
            throw new BadRequestException("Chủ nhóm không thể tự hạ quyền của chính mình");
        }
        SharedGroupMember target = memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong nhóm"));
        target.setRole(newRole);
        memberRepo.save(target);
        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public SharedGroupResponse removeMember(Long userId, Long groupId, Long targetUserId) {
        SharedGroupMember actor = requireOwner(userId, groupId);
        if (userId.equals(targetUserId)) {
            throw new BadRequestException("Không thể xóa chính chủ nhóm");
        }
        SharedGroupMember target = memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong nhóm"));
        memberRepo.delete(target);
        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public SharedGroupResponse addExpense(Long userId, Long groupId, CreateSharedExpenseRequest req) {
        SharedGroupMember actor = requireEditorOrOwner(userId, groupId);
        List<SharedGroupMember> members = memberRepo.findByGroup_GroupIdOrderByJoinedAtAsc(groupId);
        Map<Long, User> memberUsers = new LinkedHashMap<>();
        for (SharedGroupMember m : members) {
            memberUsers.put(m.getUser().getUserId(), m.getUser());
        }

        Long paidById = req.paidByUserId() != null ? req.paidByUserId() : userId;
        User paidBy = memberUsers.get(paidById);
        if (paidBy == null) {
            throw new BadRequestException("Người trả tiền phải là thành viên trong nhóm");
        }

        SharedExpense exp = new SharedExpense();
        exp.setGroup(actor.getGroup());
        exp.setPaidBy(paidBy);
        exp.setDescription(req.description().trim());
        exp.setTotalAmount(req.totalAmount());
        exp.setSplitMode(req.splitMode());
        exp.setExpenseDate(req.expenseDate() != null ? req.expenseDate() : LocalDate.now());
        exp.setIsSettlement(false);

        List<SharedExpenseSplit> splits = buildSplits(exp, req, members, memberUsers);
        exp.setSplits(splits);
        expenseRepo.save(exp);

        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public SharedGroupResponse settleUp(Long userId, Long groupId, SettleUpRequest req) {
        SharedGroupMember actor = requireEditorOrOwner(userId, groupId);
        if (req.fromUserId().equals(req.toUserId())) {
            throw new BadRequestException("Người trả và người nhận phải khác nhau");
        }
        SharedGroupMember fromM = memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, req.fromUserId())
                .orElseThrow(() -> new BadRequestException("Người trả không thuộc nhóm"));
        SharedGroupMember toM = memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, req.toUserId())
                .orElseThrow(() -> new BadRequestException("Người nhận không thuộc nhóm"));

        SharedExpense settlement = new SharedExpense();
        settlement.setGroup(actor.getGroup());
        settlement.setPaidBy(fromM.getUser());
        settlement.setDescription(req.note() != null && !req.note().isBlank()
                ? req.note().trim()
                : "Tất toán: " + fromM.getUser().getFullName() + " → " + toM.getUser().getFullName());
        settlement.setTotalAmount(req.amount());
        settlement.setSplitMode(SplitMode.EXACT);
        settlement.setExpenseDate(LocalDate.now());
        settlement.setIsSettlement(true);

        SharedExpenseSplit split = new SharedExpenseSplit();
        split.setExpense(settlement);
        split.setUser(toM.getUser());
        split.setShareAmount(req.amount());
        settlement.setSplits(List.of(split));

        expenseRepo.save(settlement);
        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public SharedGroupResponse deleteExpense(Long userId, Long groupId, Long expenseId) {
        SharedGroupMember actor = requireOwner(userId, groupId);
        SharedExpense exp = expenseRepo.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Khoản chi nhóm không tồn tại"));
        if (!exp.getGroup().getGroupId().equals(groupId)) {
            throw new BadRequestException("Khoản chi không thuộc nhóm này");
        }
        expenseRepo.delete(exp);
        return toResponse(actor.getGroup(), actor.getRole());
    }

    @Transactional
    public void deleteGroup(Long userId, Long groupId) {
        SharedGroupMember actor = requireOwner(userId, groupId);
        expenseRepo.deleteByGroup_GroupId(groupId);
        memberRepo.deleteByGroup_GroupId(groupId);
        groupRepo.delete(actor.getGroup());
    }

    // ── Split calculation ─────────────────────────────────────────────

    private List<SharedExpenseSplit> buildSplits(
            SharedExpense exp,
            CreateSharedExpenseRequest req,
            List<SharedGroupMember> members,
            Map<Long, User> memberUsers
    ) {
        List<SharedExpenseSplit> result = new ArrayList<>();
        BigDecimal total = req.totalAmount();

        if (req.splitMode() == SplitMode.EQUAL) {
            List<User> participants = (req.splits() == null || req.splits().isEmpty())
                    ? members.stream().map(SharedGroupMember::getUser).toList()
                    : req.splits().stream().map(s -> {
                        User u = memberUsers.get(s.userId());
                        if (u == null) throw new BadRequestException("Thành viên chia tiền không hợp lệ");
                        return u;
                    }).toList();

            int n = participants.size();
            BigDecimal base = total.divide(BigDecimal.valueOf(n), 0, RoundingMode.DOWN);
            BigDecimal remainder = total.subtract(base.multiply(BigDecimal.valueOf(n)));

            for (int i = 0; i < n; i++) {
                SharedExpenseSplit sp = new SharedExpenseSplit();
                sp.setExpense(exp);
                sp.setUser(participants.get(i));
                sp.setShareAmount(i == 0 ? base.add(remainder) : base);
                sp.setPercentage(BigDecimal.valueOf(100.0 / n).setScale(2, RoundingMode.HALF_UP));
                result.add(sp);
            }
            return result;
        }

        if (req.splits() == null || req.splits().isEmpty()) {
            throw new BadRequestException("Vui lòng cung cấp danh sách chia tiền cho từng thành viên");
        }

        if (req.splitMode() == SplitMode.PERCENTAGE) {
            BigDecimal sumPct = req.splits().stream()
                    .map(s -> s.percentage() != null ? s.percentage() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (sumPct.compareTo(BigDecimal.valueOf(100)) != 0) {
                throw new BadRequestException("Tổng phần trăm chia tiền phải bằng 100% (hiện tại: " + sumPct + "%)");
            }
            BigDecimal allocated = BigDecimal.ZERO;
            for (int i = 0; i < req.splits().size(); i++) {
                var s = req.splits().get(i);
                User u = memberUsers.get(s.userId());
                if (u == null) throw new BadRequestException("Thành viên chia tiền không hợp lệ");
                BigDecimal pct = s.percentage() != null ? s.percentage() : BigDecimal.ZERO;
                BigDecimal share = (i == req.splits().size() - 1)
                        ? total.subtract(allocated)
                        : total.multiply(pct).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                allocated = allocated.add(share);

                SharedExpenseSplit sp = new SharedExpenseSplit();
                sp.setExpense(exp);
                sp.setUser(u);
                sp.setShareAmount(share);
                sp.setPercentage(pct);
                result.add(sp);
            }
            return result;
        }

        // EXACT mode
        BigDecimal sumExact = req.splits().stream()
                .map(s -> s.exactAmount() != null ? s.exactAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sumExact.compareTo(total) != 0) {
            throw new BadRequestException("Tổng số tiền chia (" + sumExact + ") phải bằng tổng hóa đơn (" + total + ")");
        }
        for (var s : req.splits()) {
            User u = memberUsers.get(s.userId());
            if (u == null) throw new BadRequestException("Thành viên chia tiền không hợp lệ");
            SharedExpenseSplit sp = new SharedExpenseSplit();
            sp.setExpense(exp);
            sp.setUser(u);
            sp.setShareAmount(s.exactAmount() != null ? s.exactAmount() : BigDecimal.ZERO);
            result.add(sp);
        }
        return result;
    }

    // ── RBAC Guards ───────────────────────────────────────────────────

    private SharedGroupMember requireMember(Long userId, Long groupId) {
        return memberRepo.findByGroup_GroupIdAndUser_UserId(groupId, userId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của nhóm này"));
    }

    private SharedGroupMember requireEditorOrOwner(Long userId, Long groupId) {
        SharedGroupMember m = requireMember(userId, groupId);
        if (m.getRole() == GroupRole.VIEWER) {
            throw new AccessDeniedException("Tài khoản VIEWER chỉ có quyền xem, không thể chỉnh sửa chi tiêu nhóm");
        }
        return m;
    }

    private SharedGroupMember requireOwner(Long userId, Long groupId) {
        SharedGroupMember m = requireMember(userId, groupId);
        if (m.getRole() != GroupRole.OWNER) {
            throw new AccessDeniedException("Chỉ chủ nhóm (OWNER) mới có quyền thực hiện thao tác này");
        }
        return m;
    }

    // ── Mapper & Splitwise Debt Simplification ────────────────────────

    private SharedGroupResponse toResponse(SharedGroup g, GroupRole myRole) {
        List<SharedGroupMember> members = memberRepo.findByGroup_GroupIdOrderByJoinedAtAsc(g.getGroupId());
        List<SharedExpense> expenses = expenseRepo.findByGroup_GroupIdOrderByExpenseDateDescExpenseIdDesc(g.getGroupId());

        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, BigDecimal> netMap = new LinkedHashMap<>();
        for (SharedGroupMember m : members) {
            names.put(m.getUser().getUserId(), m.getUser().getFullName());
            netMap.put(m.getUser().getUserId(), BigDecimal.ZERO);
        }

        BigDecimal totalGroupSpent = BigDecimal.ZERO;
        for (SharedExpense exp : expenses) {
            if (!Boolean.TRUE.equals(exp.getIsSettlement())) {
                totalGroupSpent = totalGroupSpent.add(exp.getTotalAmount());
            }
            Long payerId = exp.getPaidBy().getUserId();
            netMap.put(payerId, netMap.getOrDefault(payerId, BigDecimal.ZERO).add(exp.getTotalAmount()));
            for (SharedExpenseSplit sp : exp.getSplits()) {
                Long uid = sp.getUser().getUserId();
                netMap.put(uid, netMap.getOrDefault(uid, BigDecimal.ZERO).subtract(sp.getShareAmount()));
            }
        }

        List<MemberBalanceDto> balances = netMap.entrySet().stream()
                .map(e -> new MemberBalanceDto(e.getKey(), names.getOrDefault(e.getKey(), "User"), e.getValue()))
                .toList();

        List<SettlementDto> settlements = simplifyDebts(netMap, names);

        List<MemberDto> memberDtos = members.stream()
                .map(m -> new MemberDto(
                        m.getUser().getUserId(),
                        m.getUser().getFullName(),
                        m.getUser().getEmail(),
                        m.getRole()))
                .toList();

        List<ExpenseDto> expenseDtos = expenses.stream()
                .map(e -> new ExpenseDto(
                        e.getExpenseId(),
                        e.getPaidBy().getUserId(),
                        e.getPaidBy().getFullName(),
                        e.getDescription(),
                        e.getTotalAmount(),
                        e.getSplitMode(),
                        e.getExpenseDate(),
                        Boolean.TRUE.equals(e.getIsSettlement()),
                        e.getSplits().stream()
                                .map(sp -> new SplitDto(
                                        sp.getUser().getUserId(),
                                        sp.getUser().getFullName(),
                                        sp.getShareAmount(),
                                        sp.getPercentage()))
                                .toList()
                ))
                .toList();

        Wallet lw = g.getLinkedWallet();
        return new SharedGroupResponse(
                g.getGroupId(),
                g.getName(),
                g.getDescription(),
                lw != null ? lw.getWalletId() : null,
                lw != null ? lw.getName() : null,
                lw != null ? lw.getBalance() : null,
                myRole,
                totalGroupSpent,
                memberDtos,
                balances,
                settlements,
                expenseDtos,
                g.getCreatedAt()
        );
    }

    private List<SettlementDto> simplifyDebts(Map<Long, BigDecimal> netMap, Map<Long, String> names) {
        List<Map.Entry<Long, BigDecimal>> creditors = new ArrayList<>();
        List<Map.Entry<Long, BigDecimal>> debtors = new ArrayList<>();

        for (var e : netMap.entrySet()) {
            if (e.getValue().compareTo(BigDecimal.ONE) >= 0) {
                creditors.add(new AbstractMap.SimpleEntry<>(e.getKey(), e.getValue()));
            } else if (e.getValue().compareTo(BigDecimal.valueOf(-1)) <= 0) {
                debtors.add(new AbstractMap.SimpleEntry<>(e.getKey(), e.getValue().abs()));
            }
        }

        creditors.sort((a, b) -> b.getValue().compareTo(a.getValue()));
        debtors.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<SettlementDto> result = new ArrayList<>();
        int i = 0, j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            var d = debtors.get(i);
            var c = creditors.get(j);
            BigDecimal amount = d.getValue().min(c.getValue());
            if (amount.compareTo(BigDecimal.ONE) >= 0) {
                result.add(new SettlementDto(
                        d.getKey(), names.getOrDefault(d.getKey(), "User"),
                        c.getKey(), names.getOrDefault(c.getKey(), "User"),
                        amount.setScale(0, RoundingMode.HALF_UP)
                ));
            }
            d.setValue(d.getValue().subtract(amount));
            c.setValue(c.getValue().subtract(amount));
            if (d.getValue().compareTo(BigDecimal.ONE) < 0) i++;
            if (c.getValue().compareTo(BigDecimal.ONE) < 0) j++;
        }
        return result;
    }
}
