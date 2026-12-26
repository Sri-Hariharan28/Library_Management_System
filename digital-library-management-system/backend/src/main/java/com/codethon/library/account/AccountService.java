package com.codethon.library.account;

import com.codethon.library.auth.dto.AuthDtos.CreateLibrarianRequest;
import com.codethon.library.auth.dto.AuthDtos.UserDto;
import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AccountService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> searchAccounts(Role role, AccountStatus status, String q, Pageable pageable) {
        return PageResponse.from(userRepository.searchUsers(role, status, q == null ? null : q.trim(), pageable), UserDto::from);
    }

    @Transactional(readOnly = true)
    public UserDto getAccount(Long id) {
        return UserDto.from(findUser(id));
    }

    @Transactional(readOnly = true)
    public UserDto getMemberByCollegeId(String collegeId) {
        User u = userRepository.findByCollegeIdIgnoreCase(collegeId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with College ID: " + collegeId));
        if (u.getRole() != Role.MEMBER) {
            throw new ResourceNotFoundException("No member account matches College ID: " + collegeId);
        }
        return UserDto.from(u);
    }

    @Transactional
    public UserDto activateMember(Long memberId, Long actorId) {
        User member = findUser(memberId);
        User actor = findUser(actorId);
        if (member.getRole() != Role.MEMBER) {
            throw new BusinessRuleException("Only member accounts use member activation.");
        }
        if (member.getAccountStatus() == AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Member account is already active.");
        }
        member.setAccountStatus(AccountStatus.ACTIVE);
        member.setRejectionReason(null);
        member.setActivatedBy(actor);
        member.setActivatedAt(LocalDateTime.now());
        User saved = userRepository.save(member);
        auditService.record(actor, "MEMBER_ACTIVATED", "USER", String.valueOf(saved.getId()),
                "Activated member " + saved.getCollegeId() + ".");
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto rejectMember(Long memberId, String reason, Long actorId) {
        User member = findUser(memberId);
        User actor = findUser(actorId);
        if (member.getRole() != Role.MEMBER || member.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            throw new BusinessRuleException("Only pending member registrations can be rejected.");
        }
        member.setAccountStatus(AccountStatus.REJECTED);
        member.setRejectionReason(reason == null ? null : reason.trim());
        User saved = userRepository.save(member);
        auditService.record(actor, "MEMBER_REJECTED", "USER", String.valueOf(saved.getId()),
                "Rejected member registration " + saved.getCollegeId() + ".");
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto createLibrarian(CreateLibrarianRequest req, Long adminId) {
        User admin = findUser(adminId);
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }
        String staffId = req.staffId() != null && !req.staffId().isBlank() ? req.staffId().trim().toUpperCase() : null;
        if (staffId != null && userRepository.existsByCollegeIdIgnoreCase(staffId)) {
            throw new ConflictException("Staff ID is already in use.");
        }
        User lib = new User();
        lib.setFullName(req.fullName().trim());
        lib.setEmail(email);
        lib.setCollegeId(staffId);
        lib.setDepartment(req.department() != null ? req.department().trim() : "Library");
        lib.setRole(Role.LIBRARIAN);
        lib.setAccountStatus(AccountStatus.ACTIVE);
        lib.setPasswordHash(passwordEncoder.encode(req.password()));
        lib.setMustChangePassword(true);
        lib.setActivatedBy(admin);
        lib.setActivatedAt(LocalDateTime.now());
        User saved = userRepository.save(lib);
        auditService.record(admin, "LIBRARIAN_CREATED", "USER", String.valueOf(saved.getId()),
                "Created librarian account " + saved.getEmail() + ".");
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto updateAccountStatus(Long targetId, AccountStatus nextStatus, Long adminId) {
        User target = findUser(targetId);
        User admin = findUser(adminId);
        if (target.getId().equals(admin.getId()) && nextStatus == AccountStatus.DEACTIVATED) {
            throw new BusinessRuleException("Administrators cannot deactivate their own account.");
        }
        if (nextStatus == AccountStatus.PENDING_ACTIVATION || nextStatus == AccountStatus.REJECTED) {
            throw new BusinessRuleException("Invalid status transition for account management.");
        }
        target.setAccountStatus(nextStatus);
        if (nextStatus == AccountStatus.ACTIVE && target.getActivatedAt() == null) {
            target.setActivatedBy(admin);
            target.setActivatedAt(LocalDateTime.now());
        }
        User saved = userRepository.save(target);
        auditService.record(admin, "ACCOUNT_STATUS_" + nextStatus.name(), "USER", String.valueOf(saved.getId()),
                "Changed account status to " + nextStatus.name() + ".");
        return UserDto.from(saved);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
    }
}
