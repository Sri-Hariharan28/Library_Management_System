package com.codethon.library.policy;

import com.codethon.library.entity.LoanPolicy;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class PolicyDtos {

    private PolicyDtos() {}

    public record PolicyDto(
            Long id,
            String policyKey,
            int studentMaxBooks,
            int studentLoanDays,
            int facultyMaxBooks,
            int facultyLoanDays,
            BigDecimal finePerDay,
            BigDecimal fineBlockThreshold,
            int maxRenewals,
            int reservationHoldDays,
            BigDecimal lostReplacementFee,
            BigDecimal damagedFee,
            LocalDateTime updatedAt
    ) {
        public static PolicyDto from(LoanPolicy p) {
            return new PolicyDto(
                    p.getId(),
                    p.getPolicyKey(),
                    p.getStudentMaxBooks(),
                    p.getStudentLoanDays(),
                    p.getFacultyMaxBooks(),
                    p.getFacultyLoanDays(),
                    p.getFinePerDay(),
                    p.getFineBlockThreshold(),
                    p.getMaxRenewals(),
                    p.getReservationHoldDays(),
                    p.getLostReplacementFee(),
                    p.getDamagedFee(),
                    p.getUpdatedAt()
            );
        }
    }

    public record UpdatePolicyRequest(
            @Min(1) int studentMaxBooks,
            @Min(1) int studentLoanDays,
            @Min(1) int facultyMaxBooks,
            @Min(1) int facultyLoanDays,
            @NotNull @DecimalMin("0.00") BigDecimal finePerDay,
            @NotNull @DecimalMin("0.00") BigDecimal fineBlockThreshold,
            @Min(0) int maxRenewals,
            @Min(1) int reservationHoldDays,
            @DecimalMin("0.00") BigDecimal lostReplacementFee,
            @DecimalMin("0.00") BigDecimal damagedFee
    ) {}
}
