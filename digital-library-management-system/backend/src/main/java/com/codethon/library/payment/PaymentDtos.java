package com.codethon.library.payment;

import com.codethon.library.domain.PaymentMethod;
import com.codethon.library.domain.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class PaymentDtos {

    private PaymentDtos() {}

    public record CreateOrderRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Minimum payment amount is ₹1.00")
            BigDecimal amount,
            List<Long> fineIds
    ) {}

    public record DeskPaymentRequest(
            @NotNull(message = "Member ID is required") Long memberId,
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            BigDecimal amount,
            @Size(max = 255) String notes
    ) {}

    public record AllocationDto(
            Long fineId,
            String reason,
            BigDecimal allocatedAmount
    ) {}

    public record PaymentDto(
            Long id,
            Long memberId,
            String memberCollegeId,
            String memberName,
            String orderId,
            String gatewayOrderId,
            String gatewayPaymentId,
            String paymentSessionId,
            String receiptNumber,
            BigDecimal amount,
            String currency,
            PaymentMethod paymentMethod,
            PaymentStatus status,
            String failureReason,
            String recordedByName,
            LocalDateTime createdAt,
            LocalDateTime verifiedAt,
            List<AllocationDto> allocations
    ) {}

    public record FineSummaryDto(
            BigDecimal totalOutstanding,
            BigDecimal blockThreshold,
            boolean fineBlocked,
            boolean cashfreeEnabled
    ) {}
}
