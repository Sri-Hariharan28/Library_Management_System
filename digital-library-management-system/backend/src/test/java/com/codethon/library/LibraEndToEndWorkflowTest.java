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
import com.codethon.library.exception.UnauthorizedException;
import com.codethon.library.fine.FineService;
import com.codethon.library.override.OverrideService;
import com.codethon.library.payment.CashfreeClient;
import com.codethon.library.payment.PaymentDtos.*;
import com.codethon.library.payment.PaymentService;
import com.codethon.library.report.ReportService;
import com.codethon.library.repository.*;
import com.codethon.library.reservation.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LibraEndToEndWorkflowTest {

    @Autowired AuthService authService;
    @Autowired AccountService accountService;
    @Autowired BookService bookService;
    @Autowired CirculationService circulationService;
    @Autowired ReservationService reservationService;
    @Autowired FineService fineService;
    @Autowired PaymentService paymentService;
    @Autowired OverrideService overrideService;
    @Autowired ReportService reportService;
    @Autowired CashfreeClient cashfreeClient;

    @Autowired UserRepository userRepository;
    @Autowired BookRepository bookRepository;
    @Autowired BookCopyRepository copyRepository;
    @Autowired LoanRepository loanRepository;
    @Autowired ReservationRepository reservationRepository;
    @Autowired FineRepository fineRepository;

    private User seedUser(String email, Role role, AccountStatus status) {
        User u = new User();
        u.setFullName(role.name() + " User");
        u.setEmail(email);
        u.setPasswordHash("hashed");
        u.setRole(role);
        u.setAccountStatus(status);
        u.setDepartment("Library");
        return userRepository.save(u);
    }

    @Test
    void flywayV2Seeds100BooksAndDefaultPolicy() {
        assertThat(bookRepository.count()).isEqualTo(100);
        assertThat(copyRepository.count()).isEqualTo(255);
        var page = bookService.search(null, null, null, false, false, PageRequest.of(0, 10));
        assertThat(page.size()).isEqualTo(10);
        assertThat(page.totalElements()).isEqualTo(100);
        assertThat(bookService.getNewArrivals()).hasSize(8);
    }

    @Test
    void memberRegistrationRequiresActivationBeforeLogin() {
        UserDto reg = authService.registerMember(new RegisterMemberRequest(
                "CS2026-001", "Aarav Sharma", "aarav.test@college.edu", "CSE",
                MemberType.STUDENT, "SecretPass123", "SecretPass123"
        ));
        assertThat(reg.accountStatus()).isEqualTo(AccountStatus.PENDING_ACTIVATION);

        assertThatThrownBy(() -> authService.login(new LoginRequest("aarav.test@college.edu", "SecretPass123")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("pending librarian activation");

        User lib = seedUser("lib.act@college.edu", Role.LIBRARIAN, AccountStatus.ACTIVE);
        UserDto activated = accountService.activateMember(reg.id(), lib.getId());
        assertThat(activated.accountStatus()).isEqualTo(AccountStatus.ACTIVE);

        AuthResponse auth = authService.login(new LoginRequest("aarav.test@college.edu", "SecretPass123"));
        assertThat(auth.token()).isNotBlank();
        assertThat(auth.expiresInSeconds()).isEqualTo(8 * 3600L);
    }

    @Test
    void studentLoanLimit3AndFineThresholdStrictlyExceeds100() {
        User admin = seedUser("admin.lim@college.edu", Role.ADMIN, AccountStatus.ACTIVE);
        UserDto lib = accountService.createLibrarian(new CreateLibrarianRequest("Lib One", "lib.lim@college.edu", "Library", "LIB-01", "LibPass123"), admin.getId());
        UserDto stu = authService.registerMember(new RegisterMemberRequest("ST-LIM-1", "Student One", "stu.lim@college.edu", "ECE", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(stu.id(), lib.id());

        List<BookCopy> copies = copyRepository.findAll().stream().limit(5).toList();
        for (int i = 0; i < 3; i++) {
            LoanDto loan = circulationService.issueBook(new IssueRequest("ST-LIM-1", copies.get(i).getAccessionNumber(), null, null), lib.id());
            assertThat(loan.dueDate()).isEqualTo(LocalDate.now().plusDays(14));
        }
        // 4th loan blocked due to Student 3-book limit
        assertThatThrownBy(() -> circulationService.issueBook(new IssueRequest("ST-LIM-1", copies.get(3).getAccessionNumber(), null, null), lib.id()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("3/3");

        // Return one so limit is free, then verify ₹100.00 exact does NOT block
        circulationService.returnBook(new ReturnRequest(copies.get(0).getAccessionNumber(), null), lib.id());
        User stuEntity = userRepository.findById(stu.id()).orElseThrow();
        fineService.createCopyIncidentFine(stuEntity, null, null, FineType.OVERDUE, new BigDecimal("100.00"), "Exact 100 test");
        assertThat(circulationService.checkEligibility("ST-LIM-1").fineBlocked()).isFalse();
        LoanDto allowedAt100 = circulationService.issueBook(new IssueRequest("ST-LIM-1", copies.get(3).getAccessionNumber(), null, null), lib.id());
        assertThat(allowedAt100.status()).isEqualTo(LoanStatus.ACTIVE);

        // Return one and push unpaid fines to ₹102.00 (> ₹100) -> MUST block
        circulationService.returnBook(new ReturnRequest(copies.get(1).getAccessionNumber(), null), lib.id());
        fineService.createCopyIncidentFine(stuEntity, null, null, FineType.OVERDUE, new BigDecimal("2.00"), "Over threshold");
        assertThat(circulationService.checkEligibility("ST-LIM-1").fineBlocked()).isTrue();
        assertThatThrownBy(() -> circulationService.issueBook(new IssueRequest("ST-LIM-1", copies.get(4).getAccessionNumber(), null, null), lib.id()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("exceed");

        // Override workflow: Librarian requests -> Admin approves -> issue succeeds & override consumed
        var ov = overrideService.createRequest(
                new OverrideService.CreateOverrideRequest(stu.id(), RestrictionType.FINE_THRESHOLD, "₹102 unpaid", "Exam week"),
                lib.id());
        overrideService.reviewRequest(ov.id(), new OverrideService.ReviewOverrideRequest(true, "Approved once"), admin.getId());
        LoanDto overridden = circulationService.issueBook(new IssueRequest("ST-LIM-1", copies.get(4).getAccessionNumber(), ov.id(), null), lib.id());
        assertThat(overridden.status()).isEqualTo(LoanStatus.ACTIVE);
    }

    @Test
    void renewalReservationFifoExpiryAndCancelAnytime() {
        User lib = seedUser("lib.res@college.edu", Role.LIBRARIAN, AccountStatus.ACTIVE);
        UserDto m1 = authService.registerMember(new RegisterMemberRequest("ST-R1", "Member One", "m1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto m2 = authService.registerMember(new RegisterMemberRequest("ST-R2", "Member Two", "m2@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto m3 = authService.registerMember(new RegisterMemberRequest("ST-R3", "Member Three", "m3@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(m1.id(), lib.getId());
        accountService.activateMember(m2.id(), lib.getId());
        accountService.activateMember(m3.id(), lib.getId());

        // Create a single-copy test book
        BookSummaryDto book = bookService.createBook(new BookRequest(
                "9789999999991", "Single Copy Test Book", "1st", "Test Pub", 2025, "English", "T-01", "Test", null, Set.of(), Set.of(), 0, null
        ), lib.getId());
        CopyDto copy = bookService.createCopy(new CreateCopyRequest(book.id(), "TEST-ACC-001", LocalDate.now(), CopyCondition.GOOD, CopyStatus.AVAILABLE, "T-01", null), lib.getId());

        // Member 1 borrows -> title cannot be deleted while on loan
        LoanDto loan = circulationService.issueBook(new IssueRequest("ST-R1", copy.accessionNumber(), null, null), lib.getId());
        assertThatThrownBy(() -> bookService.deleteBook(book.id(), lib.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("on loan");

        // Renew once succeeds, second blocked
        LoanDto renewed = circulationService.renewLoan(loan.id(), m1.id(), Role.MEMBER);
        assertThat(renewed.renewalCount()).isEqualTo(1);
        assertThatThrownBy(() -> circulationService.renewLoan(loan.id(), m1.id(), Role.MEMBER))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("maximum");

        // FIFO Reservations by m2 then m3
        ReservationDto r2 = reservationService.createReservation(m2.id(), book.id());
        ReservationDto r3 = reservationService.createReservation(m3.id(), book.id());
        assertThat(r2.queuePosition()).isEqualTo(1);
        assertThat(r3.queuePosition()).isEqualTo(2);

        // Return book -> auto-held for m2 (2-day hold)
        ReturnResultDto ret = circulationService.returnBook(new ReturnRequest(copy.accessionNumber(), null), lib.getId());
        assertThat(ret.resultingCopyStatus()).isEqualTo(CopyStatus.RESERVED);
        assertThat(ret.heldForMemberCollegeId()).isEqualTo("ST-R2");
        assertThat(ret.holdExpiresAt()).isAfter(LocalDateTime.now().plusHours(47));

        // m2 cancels HELD reservation anytime -> copy promotes to m3!
        reservationService.cancelReservation(r2.id(), m2.id(), Role.MEMBER, "No longer needed");
        Reservation r3Reloaded = reservationRepository.findById(r3.id()).orElseThrow();
        assertThat(r3Reloaded.getStatus()).isEqualTo(ReservationStatus.HELD);

        // Force expire m3 hold -> copy releases to AVAILABLE
        r3Reloaded.setHoldExpiresAt(LocalDateTime.now().minusMinutes(5));
        reservationRepository.save(r3Reloaded);
        int expired = reservationService.expireOverdueHolds();
        assertThat(expired).isEqualTo(1);
        assertThat(copyRepository.findById(copy.id()).orElseThrow().getCirculationStatus()).isEqualTo(CopyStatus.AVAILABLE);
    }

    @Test
    void deskPartialPaymentWebhookSafetyNoDuesAndLostCopy() {
        User lib = seedUser("lib.pay@college.edu", Role.LIBRARIAN, AccountStatus.ACTIVE);
        UserDto m = authService.registerMember(new RegisterMemberRequest("ST-PAY-1", "Pay Member", "pay@college.edu", "IT", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(m.id(), lib.getId());
        User mEntity = userRepository.findById(m.id()).orElseThrow();

        // Cashfree disabled -> never fakes success
        fineService.createCopyIncidentFine(mEntity, null, null, FineType.OVERDUE, new BigDecimal("50.00"), "Overdue fine");
        assertThatThrownBy(() -> paymentService.createCashfreeOrder(m.id(), new CreateOrderRequest(new BigDecimal("25.00"), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not configured");

        // Webhook signature verification rejects invalid signatures
        assertThat(cashfreeClient.verifyWebhookSignature("12345", "{}", "bad-sig")).isFalse();

        // Partial desk payment ₹20 -> balance ₹30, No-Dues still blocked
        PaymentDto p1 = paymentService.recordDeskPayment(new DeskPaymentRequest(m.id(), new BigDecimal("20.00"), "Partial"), lib.getId());
        assertThat(p1.receiptNumber()).startsWith("RCP-");
        assertThat(fineService.getOutstandingBalance(m.id())).isEqualByComparingTo("30.00");
        assertThat(reportService.noDuesCheck("ST-PAY-1").cleared()).isFalse();

        // Remaining ₹30 -> balance ₹0, No-Dues cleared
        paymentService.recordDeskPayment(new DeskPaymentRequest(m.id(), new BigDecimal("30.00"), "Full"), lib.getId());
        assertThat(fineService.getOutstandingBalance(m.id())).isEqualByComparingTo("0.00");
        assertThat(reportService.noDuesCheck("ST-PAY-1").cleared()).isTrue();

        // Lost copy workflow without explicit charge does NOT invent a fee
        BookCopy copy = copyRepository.findAll().getFirst();
        ReturnResultDto lost = circulationService.reportLostOrDamaged(new LostDamagedRequest(copy.getAccessionNumber(), CopyCondition.LOST, null, "Reported missing"), lib.getId());
        assertThat(lost.resultingCopyStatus()).isEqualTo(CopyStatus.LOST);
        assertThat(lost.fineAssessed()).isEqualByComparingTo("0.00");
    }
}
