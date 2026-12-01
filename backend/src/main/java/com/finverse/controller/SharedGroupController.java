package com.finverse.controller;

import com.finverse.dto.shared.*;
import com.finverse.entity.SharedGroupMember.GroupRole;
import com.finverse.security.FinverseUserPrincipal;
import com.finverse.service.SharedGroupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finverse/shared-groups")
public class SharedGroupController {

    private final SharedGroupService sharedGroupService;

    public SharedGroupController(SharedGroupService sharedGroupService) {
        this.sharedGroupService = sharedGroupService;
    }

    @GetMapping
    public ResponseEntity<List<SharedGroupResponse>> list(@AuthenticationPrincipal FinverseUserPrincipal principal) {
        return ResponseEntity.ok(sharedGroupService.listMyGroups(principal.getUserId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SharedGroupResponse> get(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(sharedGroupService.getGroup(principal.getUserId(), id));
    }

    @PostMapping
    public ResponseEntity<SharedGroupResponse> create(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @Valid @RequestBody CreateSharedGroupRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sharedGroupService.createGroup(principal.getUserId(), request));
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<SharedGroupResponse> inviteMember(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody InviteMemberRequest request
    ) {
        return ResponseEntity.ok(sharedGroupService.inviteMember(principal.getUserId(), id, request));
    }

    @PatchMapping("/{id}/members/{memberUserId}")
    public ResponseEntity<SharedGroupResponse> updateRole(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @PathVariable Long memberUserId,
            @RequestBody Map<String, GroupRole> body
    ) {
        return ResponseEntity.ok(sharedGroupService.updateMemberRole(
                principal.getUserId(), id, memberUserId, body.get("role")));
    }

    @DeleteMapping("/{id}/members/{memberUserId}")
    public ResponseEntity<SharedGroupResponse> removeMember(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @PathVariable Long memberUserId
    ) {
        return ResponseEntity.ok(sharedGroupService.removeMember(principal.getUserId(), id, memberUserId));
    }

    @PostMapping("/{id}/expenses")
    public ResponseEntity<SharedGroupResponse> addExpense(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody CreateSharedExpenseRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sharedGroupService.addExpense(principal.getUserId(), id, request));
    }

    @PostMapping("/{id}/settle")
    public ResponseEntity<SharedGroupResponse> settleUp(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SettleUpRequest request
    ) {
        return ResponseEntity.ok(sharedGroupService.settleUp(principal.getUserId(), id, request));
    }

    @DeleteMapping("/{id}/expenses/{expenseId}")
    public ResponseEntity<SharedGroupResponse> deleteExpense(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id,
            @PathVariable Long expenseId
    ) {
        return ResponseEntity.ok(sharedGroupService.deleteExpense(principal.getUserId(), id, expenseId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteGroup(
            @AuthenticationPrincipal FinverseUserPrincipal principal,
            @PathVariable Long id
    ) {
        sharedGroupService.deleteGroup(principal.getUserId(), id);
        return ResponseEntity.ok(Map.of("message", "Đã xóa nhóm chi tiêu"));
    }
}
