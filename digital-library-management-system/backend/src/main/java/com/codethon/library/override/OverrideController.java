package com.codethon.library.override;

import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.OverrideStatus;
import com.codethon.library.override.OverrideService.CreateOverrideRequest;
import com.codethon.library.override.OverrideService.OverrideDto;
import com.codethon.library.override.OverrideService.ReviewOverrideRequest;
import com.codethon.library.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Borrowing Restriction Overrides")
public class OverrideController {

    private final OverrideService overrideService;

    public OverrideController(OverrideService overrideService) {
        this.overrideService = overrideService;
    }

    @PostMapping("/api/v1/librarian/overrides")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Request a borrowing restriction override for Admin review")
    public ResponseEntity<OverrideDto> create(
            @Valid @RequestBody CreateOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(overrideService.createRequest(request, principal.getId()));
    }

    @GetMapping("/api/v1/librarian/overrides")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<OverrideDto> listForLibrarian(
            @RequestParam(required = false) OverrideStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return overrideService.list(status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @GetMapping("/api/v1/admin/overrides")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<OverrideDto> listForAdmin(
            @RequestParam(required = false) OverrideStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return overrideService.list(status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @PostMapping("/api/v1/admin/overrides/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approve or reject a borrowing restriction override (Admin only)")
    public OverrideDto review(
            @PathVariable Long id,
            @Valid @RequestBody ReviewOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return overrideService.reviewRequest(id, request, principal.getId());
    }
}
