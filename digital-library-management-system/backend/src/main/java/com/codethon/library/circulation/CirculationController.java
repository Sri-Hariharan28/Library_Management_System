package com.codethon.library.circulation;

import com.codethon.library.circulation.dto.CirculationDtos.*;
import com.codethon.library.common.PageResponse;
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
@Tag(name = "Circulation & Loans")
public class CirculationController {

    private final CirculationService circulationService;

    public CirculationController(CirculationService circulationService) {
        this.circulationService = circulationService;
    }

    @PostMapping("/api/v1/loans/borrow")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "Directly borrow an available physical copy for the authenticated member")
    public ResponseEntity<LoanDto> borrow(
            @Valid @RequestBody BorrowBookRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(circulationService.borrowBookByMember(principal.getId(), request));
    }

    @GetMapping("/api/v1/loans/my/eligibility")
    @PreAuthorize("hasRole('MEMBER')")
    public EligibilityDto myEligibility(@AuthenticationPrincipal UserPrincipal principal) {
        return circulationService.checkEligibilityByMemberId(principal.getId());
    }

    @GetMapping("/api/v1/loans/my/active")
    @PreAuthorize("hasRole('MEMBER')")
    public PageResponse<LoanDto> myActiveLoans(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return circulationService.getMemberActiveLoans(principal.getId(), PageRequest.of(page, size));
    }

    @GetMapping("/api/v1/loans/my/history")
    @PreAuthorize("hasRole('MEMBER')")
    public PageResponse<LoanDto> myHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return circulationService.getMemberLoanHistory(principal.getId(), PageRequest.of(page, size));
    }

    @GetMapping("/api/v1/loans/{id}")
    public LoanDto getLoan(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return circulationService.getLoanForActor(id, principal.getId(), principal.getRole());
    }

    @PostMapping("/api/v1/loans/{id}/renew")
    @Operation(summary = "Renew an active loan once when no active reservation exists for the book")
    public LoanDto renew(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        return circulationService.renewLoan(id, principal.getId(), principal.getRole());
    }

    @GetMapping("/api/v1/librarian/circulation/eligibility/{collegeId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public EligibilityDto checkEligibility(@PathVariable String collegeId) {
        return circulationService.checkEligibility(collegeId);
    }

    @GetMapping("/api/v1/librarian/circulation/member/{memberId}/active")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<LoanDto> memberActiveLoans(
            @PathVariable Long memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return circulationService.getMemberActiveLoans(memberId, PageRequest.of(page, size));
    }

    @PostMapping("/api/v1/librarian/circulation/issue")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<LoanDto> issue(
            @Valid @RequestBody IssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(circulationService.issueBook(request, principal.getId()));
    }

    @PostMapping("/api/v1/librarian/circulation/return")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ReturnResultDto returnCopy(
            @Valid @RequestBody ReturnRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return circulationService.returnBook(request, principal.getId());
    }

    @PostMapping("/api/v1/librarian/circulation/lost-damaged")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Separate Lost/Damaged copy handling workflow (no arbitrary hardcoded charges)")
    public ReturnResultDto reportLostOrDamaged(
            @Valid @RequestBody LostDamagedRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return circulationService.reportLostOrDamaged(request, principal.getId());
    }

    @GetMapping("/api/v1/librarian/circulation/overdue")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<LoanDto> overdue(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return circulationService.getOverdueLoans(PageRequest.of(page, size));
    }
}
