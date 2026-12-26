package com.codethon.library;

import com.codethon.library.account.AccountService;
import com.codethon.library.auth.AuthService;
import com.codethon.library.auth.dto.AuthDtos.*;
import com.codethon.library.book.BookService;
import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.circulation.CirculationService;
import com.codethon.library.circulation.dto.CirculationDtos.*;
import com.codethon.library.domain.*;
import com.codethon.library.entity.*;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ForbiddenOperationException;
import com.codethon.library.fine.FineService;
import com.codethon.library.override.OverrideService;
import com.codethon.library.payment.CashfreeProperties;
import com.codethon.library.payment.PaymentService;
import com.codethon.library.repository.*;
import com.codethon.library.reservation.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComprehensiveAuditAndSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired AuthService authService;
    @Autowired AccountService accountService;
    @Autowired BookService bookService;
    @Autowired CirculationService circulationService;
    @Autowired ReservationService reservationService;
    @Autowired FineService fineService;
    @Autowired PaymentService paymentService;
    @Autowired OverrideService overrideService;
    @Autowired CashfreeProperties cashfreeProperties;

    @Autowired UserRepository userRepository;
    @Autowired BookCopyRepository copyRepository;
    @Autowired LoanRepository loanRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired PaymentEventRepository paymentEventRepository;

    private User createStaff(String email, Role role) {
        User u = new User();
        u.setFullName(role.name() + " Staff");
        u.setEmail(email);
        u.setPasswordHash("x");
        u.setRole(role);
        u.setAccountStatus(AccountStatus.ACTIVE);
        u.setDepartment("Library");
        return userRepository.save(u);
    }

    private String hmacBase64(String secret, String timestamp, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getEncoder().encodeToString(mac.doFinal((timestamp + body).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void facultyBorrowingLimit10And30DayPeriodAndOverdueFineCalculation() {
        User lib = createStaff("lib.fac@college.edu", Role.LIBRARIAN);
        UserDto fac = authService.registerMember(new RegisterMemberRequest(
                "FAC-100", "Dr. Faculty", "fac@college.edu", "CSE", MemberType.FACULTY, "FacPass123", "FacPass123"
        ));
        accountService.activateMember(fac.id(), lib.getId());

        List<BookCopy> copies = copyRepository.findAll().stream().limit(11).toList();
        LoanDto first = null;
        for (int i = 0; i < 10; i++) {
            LoanDto loan = circulationService.issueBook(new IssueRequest("FAC-100", copies.get(i).getAccessionNumber(), null, null), lib.getId());
            assertThat(loan.dueDate()).isEqualTo(LocalDate.now().plusDays(30));
            if (i == 0) first = loan;
        }
        // 11th book blocked
        assertThatThrownBy(() -> circulationService.issueBook(new IssueRequest("FAC-100", copies.get(10).getAccessionNumber(), null, null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("10/10");

        // Force first loan 5 days overdue -> return charges ₹10.00 (5 × ₹2)
        Loan entity = loanRepository.findById(first.id()).orElseThrow();
        entity.setDueDate(LocalDate.now().minusDays(5));
        loanRepository.saveAndFlush(entity);

        ReturnResultDto ret = circulationService.returnBook(new ReturnRequest(copies.get(0).getAccessionNumber(), null), lib.getId());
        assertThat(ret.overdueDays()).isEqualTo(5);
        assertThat(ret.fineAssessed()).isEqualByComparingTo("10.00");
        assertThat(fineService.getOutstandingBalance(fac.id())).isEqualByComparingTo("10.00");
    }

    @Test
    void renewalBlockedWhenActiveReservationExistsAndReserveBlockedWhenCopiesAvailable() {
        User lib = createStaff("lib.ren@college.edu", Role.LIBRARIAN);
        UserDto m1 = authService.registerMember(new RegisterMemberRequest("ST-REN1", "One", "ren1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto m2 = authService.registerMember(new RegisterMemberRequest("ST-REN2", "Two", "ren2@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(m1.id(), lib.getId());
        accountService.activateMember(m2.id(), lib.getId());

        BookSummaryDto b = bookService.createBook(new BookRequest("9788888888881", "Reserved Renewal Book", "1st", "Pub", 2024, "English", "S-1", "Desc", null, Set.of(), Set.of(), 0, null), lib.getId());
        CopyDto c = bookService.createCopy(new CreateCopyRequest(b.id(), "REN-ACC-01", LocalDate.now(), CopyCondition.GOOD, CopyStatus.AVAILABLE, "S-1", null), lib.getId());

        // Cannot reserve while copy is available
        assertThatThrownBy(() -> reservationService.createReservation(m2.id(), b.id()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("available");

        LoanDto loan = circulationService.issueBook(new IssueRequest("ST-REN1", c.accessionNumber(), null, null), lib.getId());
        reservationService.createReservation(m2.id(), b.id());

        // Renewal MUST be rejected because active reservation exists
        assertThatThrownBy(() -> circulationService.renewLoan(loan.id(), m1.id(), Role.MEMBER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("reservation");
    }

    @Test
    void copyStateMachineRejectsInvalidInitialAndManualTransitionsAndXssCoverUrl() {
        User lib = createStaff("lib.sm@college.edu", Role.LIBRARIAN);
        // Reject javascript: XSS cover image URL
        assertThatThrownBy(() -> bookService.createBook(new BookRequest(
                "9787777777771", "Bad Cover", "1st", "Pub", 2024, "English", "S-1", "Desc", "javascript:alert(1)", Set.of(), Set.of(), 0, null
        ), lib.getId())).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("http");

        BookSummaryDto b = bookService.createBook(new BookRequest("9787777777772", "Valid Book", "1st", "Pub", 2024, "English", "S-1", "Desc", "https://example.com/cover.jpg", Set.of(), Set.of(), 0, null), lib.getId());
        // Cannot create copy directly as ON_LOAN or RESERVED
        assertThatThrownBy(() -> bookService.createCopy(new CreateCopyRequest(b.id(), "SM-BAD-01", LocalDate.now(), CopyCondition.GOOD, CopyStatus.ON_LOAN, "S-1", null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> bookService.createCopy(new CreateCopyRequest(b.id(), "SM-BAD-02", LocalDate.now(), CopyCondition.GOOD, CopyStatus.RESERVED, "S-1", null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class);

        CopyDto c = bookService.createCopy(new CreateCopyRequest(b.id(), "SM-OK-01", LocalDate.now(), CopyCondition.GOOD, CopyStatus.AVAILABLE, "S-1", null), lib.getId());
        // Duplicate accession rejected
        assertThatThrownBy(() -> bookService.createCopy(new CreateCopyRequest(b.id(), "sm-ok-01", LocalDate.now(), CopyCondition.GOOD, CopyStatus.AVAILABLE, "S-1", null), lib.getId()))
                .isInstanceOf(ConflictException.class);

        // Cannot manually force AVAILABLE -> ON_LOAN
        assertThatThrownBy(() -> bookService.updateCopy(c.id(), new UpdateCopyRequest(null, CopyCondition.GOOD, CopyStatus.ON_LOAN, "S-1", null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void idorProtectionDeactivatedJwtRevocationAndMalformedJsonReturns400() throws Exception {
        User admin = createStaff("adm.sec2@college.edu", Role.ADMIN);
        User lib = createStaff("lib.sec2@college.edu", Role.LIBRARIAN);
        UserDto m1 = authService.registerMember(new RegisterMemberRequest("ST-ID1", "One", "id1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto m2 = authService.registerMember(new RegisterMemberRequest("ST-ID2", "Two", "id2@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(m1.id(), lib.getId());
        accountService.activateMember(m2.id(), lib.getId());

        String m1Token = authService.login(new LoginRequest("id1@college.edu", "Pass12345")).token();
        BookCopy copy = copyRepository.findAll().getFirst();
        LoanDto m2Loan = circulationService.issueBook(new IssueRequest("ST-ID2", copy.getAccessionNumber(), null, null), lib.getId());

        // m1 CANNOT view or renew m2's loan (IDOR check -> 403)
        mockMvc.perform(get("/api/v1/loans/" + m2Loan.id()).header("Authorization", "Bearer " + m1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/loans/" + m2Loan.id() + "/renew").header("Authorization", "Bearer " + m1Token))
                .andExpect(status().isForbidden());

        // Malformed JSON -> 400 Bad Request (NOT 500!)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // SQL injection attempt inside OPAC search -> safe parameterized query
        mockMvc.perform(get("/api/v1/books")
                        .param("q", "' OR '1'='1' --")
                        .header("Authorization", "Bearer " + m1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Self-approval of override blocked
        var ov = overrideService.createRequest(new OverrideService.CreateOverrideRequest(m1.id(), RestrictionType.OTHER, "test", "need"), admin.getId());
        assertThatThrownBy(() -> overrideService.reviewRequest(ov.id(), new OverrideService.ReviewOverrideRequest(true, "self"), admin.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Self-approval");

        // Deactivating m1 immediately invalidates their active JWT!
        accountService.updateAccountStatus(m1.id(), AccountStatus.DEACTIVATED, admin.getId());
        mockMvc.perform(get("/api/v1/members/dashboard").header("Authorization", "Bearer " + m1Token))
                .andExpect(status().isUnauthorized());

        // Direct ForbiddenOperationException check on reservation owned by m2
        assertThatThrownBy(() -> circulationService.getLoanForActor(m2Loan.id(), m1.id(), Role.MEMBER))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void cashfreeWebhookValidSignatureAmountMismatchProtectionAndReplayIdempotency() throws Exception {
        String testSecret = "unit-test-webhook-secret-key-2026";
        cashfreeProperties.setWebhookSecret(testSecret);

        User lib = createStaff("lib.wh@college.edu", Role.LIBRARIAN);
        UserDto m = authService.registerMember(new RegisterMemberRequest("ST-WH1", "Webhook User", "wh@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(m.id(), lib.getId());
        User mEntity = userRepository.findById(m.id()).orElseThrow();
        fineService.createCopyIncidentFine(mEntity, null, null, FineType.OVERDUE, new BigDecimal("40.00"), "WH test fine");

        Payment p = new Payment();
        p.setMember(mEntity);
        p.setOrderId("LIBRA-WH-TEST-001");
        p.setAmount(new BigDecimal("40.00"));
        p.setCurrency("INR");
        p.setPaymentMethod(PaymentMethod.CASHFREE);
        p.setStatus(PaymentStatus.PENDING);
        paymentRepository.saveAndFlush(p);

        String ts = "1734980000";

        // 1. Tampered amount webhook (claims ₹10.00 instead of ₹40.00) -> rejected!
        String tampered = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"LIBRA-WH-TEST-001"},"payment":{"cf_payment_id":"CF-BAD","payment_status":"SUCCESS","payment_amount":10.00,"payment_currency":"INR"}}}
                """.trim();
        String sigTampered = hmacBase64(testSecret, ts, tampered);
        assertThatThrownBy(() -> paymentService.handleCashfreeWebhook(ts, sigTampered, tampered))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("amount");
        assertThat(fineService.getOutstandingBalance(m.id())).isEqualByComparingTo("40.00");

        // 2. Valid webhook -> settles ₹40.00 & generates receipt
        String valid = """
                {"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_id":"LIBRA-WH-TEST-001"},"payment":{"cf_payment_id":"CF-999","payment_status":"SUCCESS","payment_amount":40.00,"payment_currency":"INR"}}}
                """.trim();
        String sigValid = hmacBase64(testSecret, ts, valid);
        paymentService.handleCashfreeWebhook(ts, sigValid, valid);
        assertThat(fineService.getOutstandingBalance(m.id())).isEqualByComparingTo("0.00");
        Payment settled = paymentRepository.findByOrderId("LIBRA-WH-TEST-001").orElseThrow();
        assertThat(settled.getStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(settled.getReceiptNumber()).startsWith("RCP-");

        // 3. Replay identical webhook -> idempotent no-op (no duplicate events or double settlement)
        long eventsBefore = paymentEventRepository.count();
        paymentService.handleCashfreeWebhook(ts, sigValid, valid);
        assertThat(paymentEventRepository.count()).isEqualTo(eventsBefore);
        assertThat(fineService.getOutstandingBalance(m.id())).isEqualByComparingTo("0.00");

        cashfreeProperties.setWebhookSecret("");
    }
}
