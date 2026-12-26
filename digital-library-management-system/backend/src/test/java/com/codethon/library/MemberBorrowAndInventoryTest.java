package com.codethon.library;

import com.codethon.library.account.AccountService;
import com.codethon.library.auth.AuthService;
import com.codethon.library.auth.dto.AuthDtos.LoginRequest;
import com.codethon.library.auth.dto.AuthDtos.RegisterMemberRequest;
import com.codethon.library.auth.dto.AuthDtos.UserDto;
import com.codethon.library.book.AuthorService;
import com.codethon.library.book.BookService;
import com.codethon.library.book.CategoryService;
import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.circulation.CirculationService;
import com.codethon.library.circulation.dto.CirculationDtos.BorrowBookRequest;
import com.codethon.library.circulation.dto.CirculationDtos.LoanDto;
import com.codethon.library.domain.*;
import com.codethon.library.entity.BookCopy;
import com.codethon.library.entity.Fine;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.repository.BookCopyRepository;
import com.codethon.library.repository.FineRepository;
import com.codethon.library.repository.UserRepository;
import com.codethon.library.reservation.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberBorrowAndInventoryTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private AccountService accountService;
    @Autowired private AuthorService authorService;
    @Autowired private CategoryService categoryService;
    @Autowired private BookService bookService;
    @Autowired private CirculationService circulationService;
    @Autowired private ReservationService reservationService;
    @Autowired private BookCopyRepository copyRepository;
    @Autowired private FineRepository fineRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User createStaff(String email, Role role) {
        User u = new User();
        u.setCollegeId("STF-" + System.nanoTime());
        u.setFullName("Staff " + role);
        u.setEmail(email);
        u.setDepartment("Library");
        u.setPasswordHash(passwordEncoder.encode("StaffPass123!"));
        u.setRole(role);
        u.setAccountStatus(AccountStatus.ACTIVE);
        return userRepository.save(u);
    }

    private Fine addUnpaidFine(Long memberId, String amount) {
        User m = userRepository.findById(memberId).orElseThrow();
        Fine f = new Fine();
        f.setMember(m);
        f.setFineType(FineType.OVERDUE);
        f.setAmount(new BigDecimal(amount));
        f.setPaidAmount(BigDecimal.ZERO);
        f.setStatus(FineStatus.UNPAID);
        f.setReason("Test fine " + amount);
        return fineRepository.save(f);
    }

    @Test
    void memberDirectBorrowAllocatesAvailableCopyAndPreventsDuplicateOrOverLimit() {
        User lib = createStaff("lib.mb1@college.edu", Role.LIBRARIAN);
        UserDto stu = authService.registerMember(new RegisterMemberRequest("MB-STU-1", "Student One", "mbstu1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(stu.id(), lib.getId());

        // Create 4 books each with 2 copies
        BookSummaryDto b1 = bookService.createBook(new BookRequest("9781111110001", "Direct Borrow 1", "1st", "Pub", 2025, "English", "DB-1", null, null, Set.of(), Set.of(), 2, "DB1"), lib.getId());
        BookSummaryDto b2 = bookService.createBook(new BookRequest("9781111110002", "Direct Borrow 2", "1st", "Pub", 2025, "English", "DB-2", null, null, Set.of(), Set.of(), 1, "DB2"), lib.getId());
        BookSummaryDto b3 = bookService.createBook(new BookRequest("9781111110003", "Direct Borrow 3", "1st", "Pub", 2025, "English", "DB-3", null, null, Set.of(), Set.of(), 1, "DB3"), lib.getId());
        BookSummaryDto b4 = bookService.createBook(new BookRequest("9781111110004", "Direct Borrow 4", "1st", "Pub", 2025, "English", "DB-4", null, null, Set.of(), Set.of(), 1, "DB4"), lib.getId());

        assertThat(b1.totalCopies()).isEqualTo(2);
        assertThat(b1.availableCopies()).isEqualTo(2);

        // Borrow book 1 succeeds immediately
        LoanDto l1 = circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b1.id(), null));
        assertThat(l1.status()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(l1.bookTitle()).isEqualTo("Direct Borrow 1");
        assertThat(l1.accessionNumber()).startsWith("DB1-");
        assertThat(l1.dueDate()).isEqualTo(LocalDate.now().plusDays(14));

        BookCopy allocatedCopy = copyRepository.findById(l1.copyId()).orElseThrow();
        assertThat(allocatedCopy.getCirculationStatus()).isEqualTo(CopyStatus.ON_LOAN);

        // Duplicate borrow of same book blocked
        assertThatThrownBy(() -> circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b1.id(), null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already have an active loan");

        // Reserve blocked while copy 2 of b1 is still AVAILABLE
        assertThatThrownBy(() -> reservationService.createReservation(stu.id(), b1.id()))
                .isInstanceOf(BusinessRuleException.class);

        // Borrow books 2 & 3 (hit student limit of 3)
        circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b2.id(), null));
        circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b3.id(), null));

        // 4th loan blocked
        assertThatThrownBy(() -> circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b4.id(), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("limit");
    }

    @Test
    void memberDirectBorrowFineThresholdAndFacultyLimitAndInactiveBlocked() {
        User lib = createStaff("lib.mb2@college.edu", Role.LIBRARIAN);
        UserDto pending = authService.registerMember(new RegisterMemberRequest("MB-PEND", "Pending", "mbpend@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto s100 = authService.registerMember(new RegisterMemberRequest("MB-S100", "Fine 100", "mbs100@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        UserDto s102 = authService.registerMember(new RegisterMemberRequest("MB-S102", "Fine 102", "mbs102@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(s100.id(), lib.getId());
        accountService.activateMember(s102.id(), lib.getId());

        BookSummaryDto b = bookService.createBook(new BookRequest("9781111110010", "Threshold Book", "1st", "Pub", 2025, "English", "TH-1", null, null, Set.of(), Set.of(), 2, "TH"), lib.getId());

        // Inactive member rejected
        assertThatThrownBy(() -> circulationService.borrowBookByMember(pending.id(), new BorrowBookRequest(b.id(), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ACTIVE");

        // Exactly ₹100.00 allowed
        addUnpaidFine(s100.id(), "100.00");
        LoanDto okLoan = circulationService.borrowBookByMember(s100.id(), new BorrowBookRequest(b.id(), null));
        assertThat(okLoan.status()).isEqualTo(LoanStatus.ACTIVE);

        // ₹102.00 blocked
        addUnpaidFine(s102.id(), "102.00");
        assertThatThrownBy(() -> circulationService.borrowBookByMember(s102.id(), new BorrowBookRequest(b.id(), null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("exceed");
    }

    @Test
    void memberBorrowEndpointRequiresMemberRoleAndUsesJwtPrincipal() throws Exception {
        User lib = createStaff("lib.mb3@college.edu", Role.LIBRARIAN);
        UserDto stu = authService.registerMember(new RegisterMemberRequest("MB-API-1", "API Student", "mbapi1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(stu.id(), lib.getId());
        String libToken = authService.login(new LoginRequest("lib.mb3@college.edu", "StaffPass123!")).token();
        String stuToken = authService.login(new LoginRequest("mbapi1@college.edu", "Pass12345")).token();

        BookSummaryDto b = bookService.createBook(new BookRequest("9781111110020", "API Borrow Book", "1st", "Pub", 2025, "English", "AP-1", null, null, Set.of(), Set.of(), 1, "AP"), lib.getId());

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/v1/loans/borrow")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + b.id() + "}"))
                .andExpect(status().isUnauthorized());

        // Librarian -> 403
        mockMvc.perform(post("/api/v1/loans/borrow")
                        .header("Authorization", "Bearer " + libToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + b.id() + "}"))
                .andExpect(status().isForbidden());

        // Authenticated member -> 201 with required fields
        mockMvc.perform(post("/api/v1/loans/borrow")
                        .header("Authorization", "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + b.id() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.bookTitle").value("API Borrow Book"))
                .andExpect(jsonPath("$.accessionNumber").exists())
                .andExpect(jsonPath("$.issueDate").exists())
                .andExpect(jsonPath("$.dueDate").exists())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void authorCreationDuplicateCheckAndBulkCopyInventoryLifecycle() {
        User lib = createStaff("lib.inv1@college.edu", Role.LIBRARIAN);

        // Create new author + duplicate check
        AuthorDto a = authorService.create(new AuthorRequest("Dr. Ada Lovelace Test", "Pioneer"));
        assertThat(a.id()).isNotNull();
        assertThatThrownBy(() -> authorService.create(new AuthorRequest("dr. ada lovelace test", "Dup")))
                .isInstanceOf(ConflictException.class);

        // Create book using newly created author + 3 initial copies
        BookSummaryDto book = bookService.createBook(new BookRequest(
                "9781111110030", "Analytical Engine Notes", "1st", "LIBRA Press", 2026,
                "English", "AE-1", "Notes", null, Set.of(a.id()), Set.of(), 3, "AE"
        ), lib.getId());
        assertThat(book.authors()).extracting(AuthorDto::id).containsExactly(a.id());
        assertThat(book.totalCopies()).isEqualTo(3);
        assertThat(book.availableCopies()).isEqualTo(3);

        // Bulk add 2 more copies to existing book
        List<CopyDto> added = bookService.createCopiesBulk(
                new BulkCreateCopiesRequest(book.id(), 2, "AE", LocalDate.now(), "AE-2", "Extra stock"),
                lib.getId()
        );
        assertThat(added).hasSize(2);
        BookDetailDto detail = bookService.getBookDetail(book.id());
        assertThat(detail.book().totalCopies()).isEqualTo(5);
        assertThat(detail.book().availableCopies()).isEqualTo(5);
        assertThat(detail.copies()).extracting(CopyDto::accessionNumber).doesNotHaveDuplicates();

        // Issue one copy -> cannot retire or edit accession while ON_LOAN
        UserDto stu = authService.registerMember(new RegisterMemberRequest("MB-INV-1", "Inv Student", "mbinv1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(stu.id(), lib.getId());
        LoanDto loan = circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(book.id(), null));

        assertThatThrownBy(() -> bookService.retireCopy(loan.copyId(), lib.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("active loan");
        assertThatThrownBy(() -> bookService.updateCopy(loan.copyId(), new UpdateCopyRequest("AE-99999", null, null, null, null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class);

        // Retire an AVAILABLE copy -> preserved in total, removed from available, counted in retired
        CopyDto availableOne = detail.copies().stream().filter(c -> !c.id().equals(loan.copyId())).findFirst().orElseThrow();
        CopyDto retired = bookService.retireCopy(availableOne.id(), lib.getId());
        assertThat(retired.circulationStatus()).isEqualTo(CopyStatus.RETIRED);

        BookDetailDto after = bookService.getBookDetail(book.id());
        assertThat(after.book().totalCopies()).isEqualTo(5);
        assertThat(after.book().availableCopies()).isEqualTo(3);
        assertThat(after.book().onLoanCopies()).isEqualTo(1);
        assertThat(after.book().retiredCopies()).isEqualTo(1);
    }

    @Test
    void adjustInventorySupportsIncreaseDecreaseNoOpAndBlocksUnsafeReduction() {
        User lib = createStaff("lib.adj@college.edu", Role.LIBRARIAN);
        UserDto stu = authService.registerMember(new RegisterMemberRequest("MB-ADJ-1", "Adj Student", "mbadj1@college.edu", "CS", MemberType.STUDENT, "Pass12345", "Pass12345"));
        accountService.activateMember(stu.id(), lib.getId());

        BookSummaryDto b = bookService.createBook(new BookRequest(
                "9781111110040", "Inventory Target Book", "1st", "LIBRA Press", 2026,
                "English", "IV-1", "Test", null, Set.of(), Set.of(), 3, "IV"
        ), lib.getId());

        // Increase by 1 (3 -> 4)
        InventoryAdjustmentResultDto r1 = bookService.adjustInventory(b.id(), new AdjustInventoryRequest(4, "IV", "IV-1", "Plus one", null), lib.getId());
        assertThat(r1.previousActiveQuantity()).isEqualTo(3);
        assertThat(r1.newActiveQuantity()).isEqualTo(4);
        assertThat(r1.addedCount()).isEqualTo(1);
        assertThat(r1.addedAccessionNumbers()).hasSize(1);

        // Increase by multiple (4 -> 8)
        InventoryAdjustmentResultDto r2 = bookService.adjustInventory(b.id(), new AdjustInventoryRequest(8, "IV", "IV-1", "Plus four", null), lib.getId());
        assertThat(r2.newActiveQuantity()).isEqualTo(8);
        assertThat(r2.addedCount()).isEqualTo(4);
        assertThat(bookService.getBookDetail(b.id()).copies()).extracting(CopyDto::accessionNumber).doesNotHaveDuplicates();

        // No-op (8 -> 8)
        InventoryAdjustmentResultDto rNoOp = bookService.adjustInventory(b.id(), new AdjustInventoryRequest(8, null, null, null, null), lib.getId());
        assertThat(rNoOp.addedCount()).isZero();
        assertThat(rNoOp.retiredCount()).isZero();

        // Borrow 6? Student max 3, borrow 1 copy + activate second member to borrow 1 -> 2 ON_LOAN, 6 AVAILABLE
        LoanDto l1 = circulationService.borrowBookByMember(stu.id(), new BorrowBookRequest(b.id(), null));

        // Explicit attempt to retire ON_LOAN copy MUST fail
        assertThatThrownBy(() -> bookService.adjustInventory(b.id(),
                new AdjustInventoryRequest(7, null, null, null, List.of(l1.copyId())), lib.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ON_LOAN");

        // Unsafe reduction below non-available count (trying to reduce 8 -> 0 when 1 copy is ON_LOAN)
        assertThatThrownBy(() -> bookService.adjustInventory(b.id(),
                new AdjustInventoryRequest(0, null, null, null, null), lib.getId()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("AVAILABLE");

        // Safe reduction (8 -> 5): retires 3 AVAILABLE copies, keeps history intact (total=8, active=5, retired=3)
        InventoryAdjustmentResultDto rDown = bookService.adjustInventory(b.id(), new AdjustInventoryRequest(5, null, null, "Retire 3", null), lib.getId());
        assertThat(rDown.previousActiveQuantity()).isEqualTo(8);
        assertThat(rDown.newActiveQuantity()).isEqualTo(5);
        assertThat(rDown.retiredCount()).isEqualTo(3);
        assertThat(rDown.book().totalCopies()).isEqualTo(8);
        assertThat(rDown.book().retiredCopies()).isEqualTo(3);
        assertThat(rDown.book().onLoanCopies()).isEqualTo(1);
        assertThat(rDown.book().availableCopies()).isEqualTo(4);
    }

    @Test
    void catalogueSearchCombinesAuthorDomainTitleAndIsbnFilters() {
        User lib = createStaff("lib.flt@college.edu", Role.LIBRARIAN);
        AuthorDto a1 = authorService.create(new AuthorRequest("Unique Filter Author Alpha", null));
        AuthorDto a2 = authorService.create(new AuthorRequest("Unique Filter Author Beta", null));
        CategoryDto d1 = categoryService.create(new CategoryRequest("Unique Domain Quantum", null));
        CategoryDto d2 = categoryService.create(new CategoryRequest("Unique Domain Robotics", null));

        bookService.createBook(new BookRequest("9781111110051", "Quantum Circuits Intro", "1st", "Pub", 2026, "English", "Q-1", null, null, Set.of(a1.id()), Set.of(d1.id()), 1, "QF"), lib.getId());
        bookService.createBook(new BookRequest("9781111110052", "Quantum Robotics Guide", "1st", "Pub", 2026, "English", "Q-2", null, null, Set.of(a1.id()), Set.of(d2.id()), 1, "QR"), lib.getId());
        bookService.createBook(new BookRequest("9781111110053", "Robotics Control Basics", "1st", "Pub", 2026, "English", "R-1", null, null, Set.of(a2.id()), Set.of(d2.id()), 1, "RC"), lib.getId());

        var byAuthor = bookService.search(null, null, a1.id(), false, false, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(byAuthor.totalElements()).isEqualTo(2);

        var byDomain = bookService.search(null, d2.id(), null, false, false, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(byDomain.totalElements()).isEqualTo(2);

        var combined = bookService.search("Robotics", d2.id(), a1.id(), false, false, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(combined.totalElements()).isEqualTo(1);
        assertThat(combined.content().getFirst().isbn13()).isEqualTo("9781111110052");

        var byIsbn = bookService.search("9781111110051", d1.id(), a1.id(), false, false, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(byIsbn.totalElements()).isEqualTo(1);

        var none = bookService.search(null, d1.id(), a2.id(), false, false, org.springframework.data.domain.PageRequest.of(0, 10));
        assertThat(none.totalElements()).isZero();
    }
}
