package com.finverse.dto.shared;

import com.finverse.entity.SharedGroupMember.GroupRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InviteMemberRequest(
        @NotBlank(message = "Email thành viên không được để trống")
        @Email(message = "Email không hợp lệ")
        String email,

        @NotNull(message = "Vai trò không được để trống")
        GroupRole role
) {}
