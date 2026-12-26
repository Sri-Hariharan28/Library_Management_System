package com.codethon.library.reservation;

import com.codethon.library.circulation.dto.CirculationDtos.CancelReservationRequest;
import com.codethon.library.circulation.dto.CirculationDtos.CreateReservationRequest;
import com.codethon.library.circulation.dto.CirculationDtos.ReservationDto;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.ReservationStatus;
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

import java.util.Map;

@RestController
@Tag(name = "Reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping("/api/v1/reservations")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "Reserve a book title (only when 0 copies are available)")
    public ResponseEntity<ReservationDto> create(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.createReservation(principal.getId(), request.bookId()));
    }

    @GetMapping("/api/v1/reservations/my")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "List the authenticated member's reservations")
    public PageResponse<ReservationDto> myReservations(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return reservationService.getMemberReservations(principal.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @GetMapping("/api/v1/reservations/{id}")
    @Operation(summary = "View reservation details")
    public ReservationDto getById(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return reservationService.getReservationForMember(id, principal.getId(), principal.getRole());
    }

    @PostMapping("/api/v1/reservations/{id}/cancel")
    @Operation(summary = "Cancel a reservation (members can cancel their own waiting or held reservations anytime)")
    public ReservationDto cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelReservationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return reservationService.cancelReservation(
                id,
                principal.getId(),
                principal.getRole(),
                request != null ? request.reason() : null
        );
    }

    @GetMapping("/api/v1/librarian/reservations")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "View FIFO reservation queues")
    public PageResponse<ReservationDto> queue(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return reservationService.searchReservations(bookId, status, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @PostMapping("/api/v1/librarian/reservations/expire-holds")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Manually trigger expiration of overdue 2-day pickup holds")
    public Map<String, Integer> expireHolds() {
        return Map.of("expiredCount", reservationService.expireOverdueHolds());
    }
}
