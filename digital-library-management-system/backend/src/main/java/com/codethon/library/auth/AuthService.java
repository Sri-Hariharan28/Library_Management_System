package com.codethon.library.auth;

import com.codethon.library.auth.dto.AuthDtos.*;
import com.codethon.library.common.AuditService;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.exception.UnauthorizedException;
import com.codethon.library.repository.UserRepository;
import com.codethon.library.security.JwtService;
import com.codethon.library.security.UserPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public UserDto registerMember(RegisterMemberRequest req) {
        if (!req.password().equals(req.confirmPassword())) {
            throw new BusinessRuleException("Password and confirmation do not match.");
        }
        String email = req.email().trim().toLowerCase();
        String collegeId = req.collegeId().trim().toUpperCase();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email address already exists.");
        }
        if (userRepository.existsByCollegeIdIgnoreCase(collegeId)) {
            throw new ConflictException("An account with this College ID already exists.");
        }

        User user = new User();
        user.setCollegeId(collegeId);
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setDepartment(req.department().trim());
        user.setRole(Role.MEMBER);
        user.setMemberType(req.memberType());
        user.setAccountStatus(AccountStatus.PENDING_ACTIVATION);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setMustChangePassword(false);

        User saved = userRepository.save(user);
        auditService.record(saved, "MEMBER_REGISTERED", "USER", String.valueOf(saved.getId()),
                "Member registered as PENDING_ACTIVATION (" + saved.getMemberType() + ").");
        return UserDto.from(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }
        if (user.getAccountStatus() == AccountStatus.PENDING_ACTIVATION) {
            throw new UnauthorizedException("Your account is pending librarian activation.");
        }
        if (user.getAccountStatus() == AccountStatus.REJECTED) {
            String reason = user.getRejectionReason();
            throw new UnauthorizedException(reason != null && !reason.isBlank()
                    ? "Your registration was rejected: " + reason
                    : "Your registration request was rejected.");
        }
        if (user.getAccountStatus() == AccountStatus.DEACTIVATED) {
            throw new UnauthorizedException("Your account has been deactivated. Please contact the administrator.");
        }

        UserPrincipal principal = new UserPrincipal(user);
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationSeconds(), UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser(Long userId) {
        return UserDto.from(findUser(userId));
    }

    @Transactional
    public UserDto updateProfile(Long userId, UpdateProfileRequest req) {
        User user = findUser(userId);
        user.setFullName(req.fullName().trim());
        if (req.department() != null && !req.department().isBlank()) {
            user.setDepartment(req.department().trim());
        }
        User saved = userRepository.save(user);
        auditService.record(saved, "PROFILE_UPDATED", "USER", String.valueOf(saved.getId()), "Profile details updated.");
        return UserDto.from(saved);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        if (!req.newPassword().equals(req.confirmNewPassword())) {
            throw new BusinessRuleException("New password and confirmation do not match.");
        }
        User user = findUser(userId);
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("New password must be different from the current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        auditService.record(user, "PASSWORD_CHANGED", "USER", String.valueOf(user.getId()), "Password changed by user.");
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }
}
