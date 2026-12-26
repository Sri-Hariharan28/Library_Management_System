package com.codethon.library.payment;

import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.FineStatus;
import com.codethon.library.domain.PaymentMethod;
import com.codethon.library.domain.PaymentStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.*;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ForbiddenOperationException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.exception.UnauthorizedException;
import com.codethon.library.fine.FineService;
import com.codethon.library.payment.PaymentDtos.*;
import com.codethon.library.policy.PolicyService;
import com.codethon.library.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final PaymentEventRepository eventRepository;
    private final FineRepository fineRepository;
    private final UserRepository userRepository;
    private final FineService fineService;
    private final PolicyService policyService;
    private final CashfreeClient cashfreeClient;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAllocationRepository allocationRepository,
            PaymentEventRepository eventRepository,
            FineRepository fineRepository,
            UserRepository userRepository,
            FineService fineService,
            PolicyService policyService,
            CashfreeClient cashfreeClient,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.paymentRepository = paymentRepository;
        this.allocationRepository = allocationRepository;
        this.eventRepository = eventRepository;
        this.fineRepository = fineRepository;
        this.userRepository = userRepository;
        this.fineService = fineService;
        this.policyService = policyService;
        this.cashfreeClient = cashfreeClient;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public FineSummaryDto getMemberSummary(Long memberId) {
        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        BigDecimal outstanding = fineService.getOutstandingBalance(memberId);
        return new FineSummaryDto(
                outstanding,
                policy.getFineBlockThreshold(),
                outstanding.compareTo(policy.getFineBlockThreshold()) > 0,
                cashfreeClient.isConfigured()
        );
    }

    @Transactional
    public PaymentDto createCashfreeOrder(Long memberId, CreateOrderRequest req) {
        User member = userRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = fineService.getOutstandingBalance(memberId);
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("You have no outstanding fines to pay.");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw new BusinessRuleException("Payment amount (₹" + amount + ") exceeds outstanding balance (₹" + outstanding + ").");
        }

        Payment p = new Payment();
        p.setMember(member);
        p.setOrderId("LIBRA-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        p.setAmount(amount);
        p.setCurrency("INR");
        p.setPaymentMethod(PaymentMethod.CASHFREE);
        p.setStatus(PaymentStatus.PENDING);

        // Fails cleanly if Cashfree credentials are not configured — never fakes success!
        CashfreeClient.CashfreeOrderResult orderResult = cashfreeClient.createOrder(p, member);
        p.setGatewayOrderId(orderResult.cfOrderId());
        p.setPaymentSessionId(orderResult.paymentSessionId());
        Payment saved = paymentRepository.save(p);

        auditService.record(member, "PAYMENT_ORDER_CREATED", "PAYMENT", saved.getOrderId(),
                "Created Cashfree order for ₹" + saved.getAmount());
        return toDto(saved);
    }

    @Transactional
    public PaymentDto verifyOrderStatus(String orderId, Long actorId, Role actorRole) {
        Payment p = paymentRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found: " + orderId));
        if (actorRole == Role.MEMBER && !p.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You do not have access to this payment.");
        }
        if (p.getStatus() == PaymentStatus.SUCCESSFUL || p.getPaymentMethod() == PaymentMethod.DESK_RECORDED) {
            return toDto(p);
        }

        CashfreeClient.CashfreePaymentStatusResult result = cashfreeClient.fetchOrderPaymentStatus(orderId);
        applyGatewayResult(p, result.cfPaymentId(), result.paymentStatus(), result.message(), result.amount(), result.currency());
        return toDto(p);
    }

    @Transactional
    public void handleCashfreeWebhook(String timestamp, String signature, String rawBody) {
        boolean verified = cashfreeClient.verifyWebhookSignature(timestamp, rawBody, signature);
        if (!verified) {
            throw new UnauthorizedException("Invalid Cashfree webhook signature.");
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String eventType = root.path("type").asText("UNKNOWN");
            String orderId = root.path("data").path("order").path("order_id").asText("");
            String cfPaymentId = root.path("data").path("payment").path("cf_payment_id").asText(null);
            String paymentStatus = root.path("data").path("payment").path("payment_status").asText("PENDING");
            String message = root.path("data").path("payment").path("payment_message").asText(null);
            BigDecimal paidAmt = root.path("data").path("payment").hasNonNull("payment_amount")
                    ? root.path("data").path("payment").path("payment_amount").decimalValue() : null;
            String paidCur = root.path("data").path("payment").path("payment_currency").asText(null);
            String eventId = (cfPaymentId != null ? cfPaymentId : orderId) + ":" + eventType + ":" + paymentStatus;

            if (eventRepository.existsByEventId(eventId)) {
                return; // Idempotent skip for duplicate webhook deliveries
            }

            Payment p = orderId.isBlank() ? null : paymentRepository.findByOrderIdForUpdate(orderId).orElse(null);

            PaymentEvent ev = new PaymentEvent();
            ev.setPayment(p);
            ev.setOrderId(orderId.isBlank() ? "UNKNOWN" : orderId);
            ev.setEventId(eventId);
            ev.setEventType(eventType);
            ev.setPayload(rawBody);
            ev.setSignatureVerified(true);
            eventRepository.save(ev);

            if (p != null) {
                applyGatewayResult(p, cfPaymentId, paymentStatus, message, paidAmt, paidCur);
            }
        } catch (UnauthorizedException | BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException("Unable to process Cashfree webhook payload.");
        }
    }

    /**
     * Librarian desk payment recording (explicit non-gateway payment method).
     */
    @Transactional
    public PaymentDto recordDeskPayment(DeskPaymentRequest req, Long librarianId) {
        User member = userRepository.findById(req.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        User librarian = userRepository.findById(librarianId)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian not found."));
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = fineService.getOutstandingBalance(member.getId());
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("Member has no outstanding fines.");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw new BusinessRuleException("Payment amount exceeds outstanding balance (₹" + outstanding + ").");
        }

        Payment p = new Payment();
        p.setMember(member);
        p.setOrderId("DESK-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        p.setReceiptNumber(generateReceiptNumber());
        p.setAmount(amount);
        p.setCurrency("INR");
        p.setPaymentMethod(PaymentMethod.DESK_RECORDED);
        p.setStatus(PaymentStatus.SUCCESSFUL);
        p.setRecordedBy(librarian);
        p.setVerifiedAt(LocalDateTime.now());
        Payment saved = paymentRepository.save(p);

        allocatePaymentFifo(saved);
        auditService.record(librarian, "DESK_PAYMENT_RECORDED", "PAYMENT", saved.getOrderId(),
                "Recorded desk payment ₹" + saved.getAmount() + " for " + member.getCollegeId()
                        + (req.notes() != null && !req.notes().isBlank() ? " — " + req.notes() : ""));
        return toDto(saved);
    }

    private void applyGatewayResult(Payment p, String cfPaymentId, String gatewayStatus, String message, BigDecimal gatewayAmount, String gatewayCurrency) {
        if (p.getStatus() == PaymentStatus.SUCCESSFUL) {
            return; // Never settle twice
        }
        if (cfPaymentId != null) {
            p.setGatewayPaymentId(cfPaymentId);
        }
        if ("SUCCESS".equalsIgnoreCase(gatewayStatus)) {
            if (gatewayAmount != null && gatewayAmount.setScale(2, RoundingMode.HALF_UP).compareTo(p.getAmount().setScale(2, RoundingMode.HALF_UP)) != 0) {
                throw new BusinessRuleException("Gateway payment amount does not match expected order amount.");
            }
            if (gatewayCurrency != null && !gatewayCurrency.isBlank() && !p.getCurrency().equalsIgnoreCase(gatewayCurrency)) {
                throw new BusinessRuleException("Gateway payment currency does not match expected order currency.");
            }
            p.setStatus(PaymentStatus.SUCCESSFUL);
            p.setFailureReason(null);
            p.setVerifiedAt(LocalDateTime.now());
            if (p.getReceiptNumber() == null) {
                p.setReceiptNumber(generateReceiptNumber());
            }
            paymentRepository.save(p);
            allocatePaymentFifo(p);
            auditService.record(p.getMember(), "PAYMENT_VERIFIED_SUCCESS", "PAYMENT", p.getOrderId(),
                    "Verified Cashfree payment ₹" + p.getAmount() + " (receipt=" + p.getReceiptNumber() + ").");
        } else if ("FAILED".equalsIgnoreCase(gatewayStatus) || "USER_DROPPED".equalsIgnoreCase(gatewayStatus) || "CANCELLED".equalsIgnoreCase(gatewayStatus)) {
            p.setStatus(PaymentStatus.FAILED);
            p.setFailureReason(message != null ? message : gatewayStatus);
            paymentRepository.save(p);
        } else {
            p.setStatus(PaymentStatus.PENDING);
            paymentRepository.save(p);
        }
    }

    /**
     * Oldest-first FIFO allocation of a verified successful payment across unpaid/partially paid fines.
     */
    private void allocatePaymentFifo(Payment payment) {
        BigDecimal remaining = payment.getAmount();
        List<Fine> unpaid = fineRepository.findByMemberIdAndStatusInOrderByAssessedAtAscIdAsc(
                payment.getMember().getId(), FineService.UNPAID_STATUSES);
        for (Fine f : unpaid) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal balance = f.getBalance();
            if (balance.compareTo(BigDecimal.ZERO) <= 0) continue;

            BigDecimal apply = remaining.min(balance).setScale(2, RoundingMode.HALF_UP);
            f.setPaidAmount(f.getPaidAmount().add(apply).setScale(2, RoundingMode.HALF_UP));
            f.setStatus(f.getBalance().compareTo(BigDecimal.ZERO) == 0 ? FineStatus.PAID : FineStatus.PARTIALLY_PAID);
            fineRepository.save(f);

            PaymentAllocation alloc = new PaymentAllocation();
            alloc.setPayment(payment);
            alloc.setFine(f);
            alloc.setAllocatedAmount(apply);
            allocationRepository.save(alloc);

            remaining = remaining.subtract(apply);
        }
    }

    private String generateReceiptNumber() {
        return "RCP-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentDto> getMemberPayments(Long memberId, Pageable pageable) {
        return PageResponse.from(paymentRepository.findByMemberIdOrderByCreatedAtDesc(memberId, pageable), this::toDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentDto> getAllPayments(Pageable pageable) {
        return PageResponse.from(paymentRepository.findAllByOrderByCreatedAtDesc(pageable), this::toDto);
    }

    @Transactional(readOnly = true)
    public PaymentDto getPaymentByOrderId(String orderId, Long actorId, Role actorRole) {
        Payment p = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + orderId));
        if (actorRole == Role.MEMBER && !p.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You do not have access to this payment receipt.");
        }
        return toDto(p);
    }

    public PaymentDto toDto(Payment p) {
        List<AllocationDto> allocs = allocationRepository.findByPaymentId(p.getId()).stream()
                .map(a -> new AllocationDto(a.getFine().getId(), a.getFine().getReason(), a.getAllocatedAmount()))
                .toList();
        return new PaymentDto(
                p.getId(),
                p.getMember().getId(),
                p.getMember().getCollegeId(),
                p.getMember().getFullName(),
                p.getOrderId(),
                p.getGatewayOrderId(),
                p.getGatewayPaymentId(),
                p.getPaymentSessionId(),
                p.getReceiptNumber(),
                p.getAmount(),
                p.getCurrency(),
                p.getPaymentMethod(),
                p.getStatus(),
                p.getFailureReason(),
                p.getRecordedBy() != null ? p.getRecordedBy().getFullName() : null,
                p.getCreatedAt(),
                p.getVerifiedAt(),
                allocs
        );
    }
}
