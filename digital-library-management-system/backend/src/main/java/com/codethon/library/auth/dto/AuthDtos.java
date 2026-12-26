package com.codethon.library.auth.dto;

import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.MemberType;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            String email,
            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record RegisterMemberRequest(
            @NotBlank(message = "College ID is required")
            @Size(max = 40, message = "College ID must be at most 40 characters")
            String collegeId,
            @NotBlank(message = "Full name is required")
            @Size(max = 120, message = "Full name must be at most 120 characters")
            String fullName,
            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            @Size(max = 160)
            String email,
            @NotBlank(message = "Department is required")
            @Size(max = 100)
            String department,
            @NotNull(message = "Member type is required")
            MemberType memberType,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
            String password,
            @NotBlank(message = "Password confirmation is required")
            String confirmPassword
    ) {}

    public record CreateLibrarianRequest(
            @NotBlank(message = "Full name is required")
            @Size(max = 120)
            String fullName,
            @NotBlank(message = "Email is required")
            @Email(message = "Enter a valid email address")
            @Size(max = 160)
            String email,
            @Size(max = 100)
            String department,
            @Size(max = 40)
            String staffId,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
            String password
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,
            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 100, message = "New password must be at least 8 characters")
            String newPassword,
            @NotBlank(message = "Password confirmation is required")
            String confirmNewPassword
    ) {}

    public record UpdateProfileRequest(
            @NotBlank(message = "Full name is required")
            @Size(max = 120)
            String fullName,
            @Size(max = 100)
            String department
    ) {}

    public record RejectAccountRequest(
            @Size(max = 255)
            String reason
    ) {}

    public record UserDto(
            Long id,
            String collegeId,
            String fullName,
            String email,
            String department,
            Role role,
            MemberType memberType,
            AccountStatus accountStatus,
            String rejectionReason,
            boolean mustChangePassword,
            LocalDateTime activatedAt,
            LocalDateTime createdAt
    ) {
        public static UserDto from(User u) {
            return new UserDto(
                    u.getId(),
                    u.getCollegeId(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getDepartment(),
                    u.getRole(),
                    u.getMemberType(),
                    u.getAccountStatus(),
                    u.getRejectionReason(),
                    u.isMustChangePassword(),
                    u.getActivatedAt(),
                    u.getCreatedAt()
            );
        }
    }

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            UserDto user
    ) {}
}
