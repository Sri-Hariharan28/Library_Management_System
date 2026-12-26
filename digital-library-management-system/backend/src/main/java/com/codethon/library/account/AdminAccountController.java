package com.codethon.library.account;

import com.codethon.library.auth.dto.AuthDtos.CreateLibrarianRequest;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin — Accounts & Librarians")
public class AdminAccountController {

    private final AccountService accountService;

    public AdminAccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/accounts")
    @Operation(summary = "List and filter all user accounts")
    public PageResponse<UserDto> listAccounts(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return accountService.searchAccounts(role, status, q, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/accounts/{id}")
    @Operation(summary = "Get account details by ID")
    public UserDto getAccount(@PathVariable Long id) {
        return accountService.getAccount(id);
    }

    @PostMapping("/librarians")
    @Operation(summary = "Create a new Librarian account")
    public ResponseEntity<UserDto> createLibrarian(
            @Valid @RequestBody CreateLibrarianRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createLibrarian(request, principal.getId()));
    }

    @PostMapping("/accounts/{id}/deactivate")
    @Operation(summary = "Deactivate any user account (cannot deactivate self)")
    public UserDto deactivate(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return accountService.updateAccountStatus(id, AccountStatus.DEACTIVATED, principal.getId());
    }

    @PostMapping("/accounts/{id}/activate")
    @Operation(summary = "Activate/reactivate a user account")
    public UserDto activate(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return accountService.updateAccountStatus(id, AccountStatus.ACTIVE, principal.getId());
    }
}
