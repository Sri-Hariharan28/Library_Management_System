package com.codethon.library.account;

import com.codethon.library.auth.dto.AuthDtos.RejectAccountRequest;
import com.codethon.library.auth.dto.AuthDtos.UserDto;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/librarian/members")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
@Tag(name = "Librarian — Members & Activations")
public class LibrarianMemberController {

    private final AccountService accountService;

    public LibrarianMemberController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @Operation(summary = "Search member accounts with optional status filter")
    public PageResponse<UserDto> listMembers(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return accountService.searchAccounts(Role.MEMBER, status, q, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/pending")
    @Operation(summary = "List pending member registration requests")
    public PageResponse<UserDto> pendingActivations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return accountService.searchAccounts(Role.MEMBER, AccountStatus.PENDING_ACTIVATION, null,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.ASC, "createdAt")));
    }

    @GetMapping("/by-college-id/{collegeId}")
    @Operation(summary = "Look up a member by College ID")
    public UserDto byCollegeId(@PathVariable String collegeId) {
        return accountService.getMemberByCollegeId(collegeId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get member details by ID")
    public UserDto getMember(@PathVariable Long id) {
        return accountService.getAccount(id);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Activate a pending or deactivated member account")
    public UserDto activate(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return accountService.activateMember(id, principal.getId());
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a pending member registration request")
    public UserDto reject(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectAccountRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return accountService.rejectMember(id, request != null ? request.reason() : null, principal.getId());
    }
}
