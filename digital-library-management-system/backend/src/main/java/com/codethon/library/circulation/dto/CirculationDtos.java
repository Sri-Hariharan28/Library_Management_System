package com.codethon.library.circulation.dto;

import com.codethon.library.domain.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class CirculationDtos {

    private CirculationDtos() {}

    public record EligibilityDto(
            Long memberId,
            String collegeId,
            String fullName,
            String department,
            MemberType memberType,
            AccountStatus accountStatus,
            long activeLoans,
            int maxLoans,
            int loanDays,
            BigDecimal unpaidFines,
            BigDecimal fineBlockThreshold,
            boolean hasOverdueLoans,
            boolean fineBlocked,
            boolean limitReached,
            boolean eligibleToBorrow,
            String blockingReason,
            Long approvedOverrideId
    ) {}

    public record IssueRequest(
            @NotBlank(message = "Member College ID is required") String collegeId,
            @NotBlank(message = "Accession number is required") String accessionNumber,
            Long overrideRequestId,
            @Size(max = 500) String notes
    ) {}

    public record BorrowBookRequest(
            @NotNull(message = "Book ID is required") Long bookId,
            @Size(max = 500) String notes
    ) {}

    public record ReturnRequest(
            @NotBlank(message = "Accession number is required") String accessionNumber,
            @Size(max = 500) String notes
    ) {}

    public record LostDamagedRequest(
            @NotBlank(message = "Accession number is required") String accessionNumber,
            @NotNull(message = "Incident type is required") CopyCondition incidentType,
            @DecimalMin("0.00") BigDecimal chargeAmount,
            @Size(max = 500) String notes
    ) {}

    public record LoanDto(
            Long id,
            Long memberId,
            String memberCollegeId,
            String memberName,
            MemberType memberType,
            Long bookId,
            String bookTitle,
            String isbn13,
            Long copyId,
            String accessionNumber,
            LocalDate issueDate,
            LocalDate dueDate,
            LocalDate returnDate,
            LoanStatus status,
            int renewalCount,
            int maxRenewals,
            boolean eligibleForRenewal,
            String renewalBlockedReason,
            long overdueDays,
            BigDecimal estimatedFine,
            String notes
    ) {}

    public record ReturnResultDto(
            LoanDto loan,
            long overdueDays,
            BigDecimal fineAssessed,
            CopyStatus resultingCopyStatus,
            Long heldForReservationId,
            String heldForMemberCollegeId,
            LocalDateTime holdExpiresAt
    ) {}

    public record CreateReservationRequest(
            @NotNull(message = "Book ID is required") Long bookId
    ) {}

    public record CancelReservationRequest(
            @Size(max = 255) String reason
    ) {}

    public record ReservationDto(
            Long id,
            Long bookId,
            String bookTitle,
            String isbn13,
            Long memberId,
            String memberCollegeId,
            String memberName,
            Long copyId,
            String accessionNumber,
            ReservationStatus status,
            long queuePosition,
            LocalDateTime requestedAt,
            LocalDateTime heldAt,
            LocalDateTime holdExpiresAt,
            LocalDateTime resolvedAt,
            String cancellationReason
    ) {}

    public record FineDto(
            Long id,
            Long memberId,
            String memberCollegeId,
            String memberName,
            Long loanId,
            Long copyId,
            String bookTitle,
            String accessionNumber,
            FineType fineType,
            BigDecimal amount,
            BigDecimal paidAmount,
            BigDecimal balance,
            FineStatus status,
            String reason,
            LocalDateTime assessedAt
    ) {}
}
