package com.codethon.library.payment;

import com.codethon.library.circulation.dto.CirculationDtos.FineDto;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.FineStatus;
import com.codethon.library.domain.FineType;
import com.codethon.library.fine.FineService;
import com.codethon.library.payment.PaymentDtos.*;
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
@Tag(name = "Fines & Payments (Cashfree)")
public class FinePaymentController {

    private final FineService fineService;
    private final PaymentService paymentService;

    public FinePaymentController(FineService fineService, PaymentService paymentService) {
        this.fineService = fineService;
        this.paymentService = paymentService;
    }

    // --- Member endpoints ---
    @GetMapping("/api/v1/fines/my")
    @PreAuthorize("hasRole('MEMBER')")
    public PageResponse<FineDto> myFines(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return fineService.getMemberFines(principal.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @GetMapping("/api/v1/fines/my/summary")
    @PreAuthorize("hasRole('MEMBER')")
    public FineSummaryDto mySummary(@AuthenticationPrincipal UserPrincipal principal) {
        return paymentService.getMemberSummary(principal.getId());
    }

    @PostMapping("/api/v1/payments/orders")
    @PreAuthorize("hasRole('MEMBER')")
    @Operation(summary = "Create a real Cashfree payment order (partial or full payment)")
    public ResponseEntity<PaymentDto> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.createCashfreeOrder(principal.getId(), request));
    }

    @PostMapping("/api/v1/payments/orders/{orderId}/verify")
    @Operation(summary = "Verify Cashfree payment order status on the backend")
    public PaymentDto verifyOrder(@PathVariable String orderId, @AuthenticationPrincipal UserPrincipal principal) {
        return paymentService.verifyOrderStatus(orderId, principal.getId(), principal.getRole());
    }

    @GetMapping("/api/v1/payments/my")
    @PreAuthorize("hasRole('MEMBER')")
    public PageResponse<PaymentDto> myPayments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return paymentService.getMemberPayments(principal.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @GetMapping("/api/v1/payments/{orderId}")
    public PaymentDto getReceipt(@PathVariable String orderId, @AuthenticationPrincipal UserPrincipal principal) {
        return paymentService.getPaymentByOrderId(orderId, principal.getId(), principal.getRole());
    }

    // --- Public Cashfree Webhook (HMAC-SHA256 signature verified) ---
    @PostMapping("/api/v1/payments/webhook")
    @Operation(summary = "Cashfree webhook callback (verified via HMAC-SHA256 signature)")
    public Map<String, String> webhook(
            @RequestHeader(value = "x-webhook-timestamp", required = false) String timestamp,
            @RequestHeader(value = "x-webhook-signature", required = false) String signature,
            @RequestBody String rawBody
    ) {
        paymentService.handleCashfreeWebhook(timestamp, signature, rawBody);
        return Map.of("status", "processed");
    }

    // --- Librarian / Admin endpoints ---
    @GetMapping("/api/v1/librarian/fines")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<FineDto> searchFines(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) FineStatus status,
            @RequestParam(required = false) FineType fineType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return fineService.searchFines(memberId, status, fineType, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }

    @PostMapping("/api/v1/librarian/payments/desk")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Record a desk fine payment and issue a receipt number")
    public ResponseEntity<PaymentDto> recordDesk(
            @Valid @RequestBody DeskPaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.recordDeskPayment(request, principal.getId()));
    }

    @GetMapping("/api/v1/librarian/payments")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<PaymentDto> allPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return paymentService.getAllPayments(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)));
    }
}
