package com.codethon.library.report;

import com.codethon.library.circulation.CirculationService;
import com.codethon.library.circulation.dto.CirculationDtos.EligibilityDto;
import com.codethon.library.circulation.dto.CirculationDtos.LoanDto;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.*;
import com.codethon.library.entity.User;
import com.codethon.library.fine.FineService;
import com.codethon.library.repository.*;
import com.codethon.library.reservation.ReservationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReportService {

    public record MemberDashboardDto(
            EligibilityDto eligibility,
            long activeReservations,
            long heldReservations,
            long completedLoans,
            List<LoanDto> activeLoans
    ) {}

    public record StockAlertDto(Long bookId, String title, long totalCopies, long availableCopies) {}

    public record ActivityItemDto(String action, String entityType, String actorName, String details, LocalDateTime createdAt) {}

    public record LibrarianDashboardDto(
            long totalTitles,
            long totalCopies,
            long availableCopies,
            long onLoanCopies,
            long overdueLoans,
            long pendingReservations,
            long pendingActivations,
            BigDecimal outstandingFines,
            List<StockAlertDto> lowStockAlerts,
            List<ActivityItemDto> recentActivity
    ) {}

    public record AdminDashboardDto(
            long totalMembers,
            long activeMembers,
            long activeLibrarians,
            long pendingActivations,
            long deactivatedAccounts,
            long totalTitles,
            long totalCopies,
            long activeLoans,
            long overdueLoans,
            long pendingOverrides,
            BigDecimal outstandingFines,
            BigDecimal verifiedCollections,
            List<ActivityItemDto> recentActivity
    ) {}

    public record MostBorrowedDto(Long bookId, String title, String isbn13, long borrowCount) {}

    public record NoDuesDto(
            Long memberId,
            String collegeId,
            String fullName,
            String department,
            MemberType memberType,
            long activeLoans,
            boolean hasOverdueLoans,
            BigDecimal unpaidFines,
            long activeReservations,
            boolean cleared,
            List<String> blockers,
            LocalDateTime checkedAt
    ) {}

    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final OverrideRequestRepository overrideRepository;
    private final AuditLogRepository auditLogRepository;
    private final CirculationService circulationService;
    private final FineService fineService;

    public ReportService(
            BookRepository bookRepository,
            BookCopyRepository copyRepository,
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            FineRepository fineRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            OverrideRequestRepository overrideRepository,
            AuditLogRepository auditLogRepository,
            CirculationService circulationService,
            FineService fineService
    ) {
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.overrideRepository = overrideRepository;
        this.auditLogRepository = auditLogRepository;
        this.circulationService = circulationService;
        this.fineService = fineService;
    }

    @Transactional(readOnly = true)
    public MemberDashboardDto memberDashboard(Long memberId) {
        EligibilityDto elig = circulationService.checkEligibilityByMemberId(memberId);
        long activeRes = reservationRepository.countByMemberIdAndStatusIn(memberId, ReservationService.ACTIVE_STATUSES);
        long heldRes = reservationRepository.countByMemberIdAndStatusIn(memberId, List.of(ReservationStatus.HELD));
        long completed = loanRepository.countByMemberIdAndStatus(memberId, LoanStatus.RETURNED);
        List<LoanDto> loans = circulationService.getMemberActiveLoans(memberId, PageRequest.of(0, 10)).content();
        return new MemberDashboardDto(elig, activeRes, heldRes, completed, loans);
    }

    @Transactional(readOnly = true)
    public LibrarianDashboardDto librarianDashboard() {
        List<StockAlertDto> alerts = bookRepository.findLowOrOutOfStockBooks(PageRequest.of(0, 6)).stream()
                .map(r -> new StockAlertDto(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        r[2] != null ? ((Number) r[2]).longValue() : 0L,
                        r[3] != null ? ((Number) r[3]).longValue() : 0L
                )).toList();

        return new LibrarianDashboardDto(
                bookRepository.count(),
                copyRepository.count(),
                copyRepository.countByCirculationStatus(CopyStatus.AVAILABLE),
                copyRepository.countByCirculationStatus(CopyStatus.ON_LOAN),
                loanRepository.countByStatusAndDueDateBefore(LoanStatus.ACTIVE, LocalDate.now()),
                reservationRepository.countByStatusIn(ReservationService.ACTIVE_STATUSES),
                userRepository.countByRoleAndAccountStatus(Role.MEMBER, AccountStatus.PENDING_ACTIVATION),
                fineRepository.sumAllOutstanding(FineService.UNPAID_STATUSES),
                alerts,
                recentActivity(8)
        );
    }

    @Transactional(readOnly = true)
    public AdminDashboardDto adminDashboard() {
        return new AdminDashboardDto(
                userRepository.countByRole(Role.MEMBER),
                userRepository.countByRoleAndAccountStatus(Role.MEMBER, AccountStatus.ACTIVE),
                userRepository.countByRoleAndAccountStatus(Role.LIBRARIAN, AccountStatus.ACTIVE),
                userRepository.countByRoleAndAccountStatus(Role.MEMBER, AccountStatus.PENDING_ACTIVATION),
                userRepository.countByAccountStatus(AccountStatus.DEACTIVATED),
                bookRepository.count(),
                copyRepository.count(),
                loanRepository.countByStatus(LoanStatus.ACTIVE),
                loanRepository.countByStatusAndDueDateBefore(LoanStatus.ACTIVE, LocalDate.now()),
                overrideRepository.countByStatus(OverrideStatus.PENDING),
                fineRepository.sumAllOutstanding(FineService.UNPAID_STATUSES),
                paymentRepository.sumByStatus(PaymentStatus.SUCCESSFUL),
                recentActivity(10)
        );
    }

    @Transactional(readOnly = true)
    public List<MostBorrowedDto> mostBorrowed(LocalDate fromDate, LocalDate toDate, int limit) {
        LocalDate from = fromDate != null ? fromDate : LocalDate.now().minusMonths(6);
        LocalDate to = toDate != null ? toDate : LocalDate.now();
        return loanRepository.findMostBorrowedBetween(from, to, PageRequest.of(0, Math.min(Math.max(limit, 1), 50))).stream()
                .map(r -> new MostBorrowedDto(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        ((Number) r[3]).longValue()
                )).toList();
    }

    @Transactional(readOnly = true)
    public NoDuesDto noDuesCheck(String collegeId) {
        User member = userRepository.findByCollegeIdIgnoreCase(collegeId.trim())
                .orElseThrow(() -> new com.codethon.library.exception.ResourceNotFoundException("Member not found: " + collegeId));
        long activeLoans = loanRepository.countByMemberIdAndStatus(member.getId(), LoanStatus.ACTIVE);
        boolean overdue = loanRepository.existsByMemberIdAndStatusAndDueDateBefore(member.getId(), LoanStatus.ACTIVE, LocalDate.now());
        BigDecimal unpaid = fineService.getOutstandingBalance(member.getId());
        long activeRes = reservationRepository.countByMemberIdAndStatusIn(member.getId(), ReservationService.ACTIVE_STATUSES);

        List<String> blockers = new java.util.ArrayList<>();
        if (activeLoans > 0) blockers.add(activeLoans + " active loan(s) must be returned.");
        if (overdue) blockers.add("Overdue loan(s) remain unreturned.");
        if (unpaid.compareTo(BigDecimal.ZERO) > 0) blockers.add("Unpaid fines of ₹" + unpaid.toPlainString() + " remain.");
        if (activeRes > 0) blockers.add(activeRes + " active reservation(s) must be resolved or cancelled.");

        return new NoDuesDto(
                member.getId(),
                member.getCollegeId(),
                member.getFullName(),
                member.getDepartment(),
                member.getMemberType(),
                activeLoans,
                overdue,
                unpaid,
                activeRes,
                blockers.isEmpty(),
                blockers,
                LocalDateTime.now()
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityItemDto> auditLogs(int page, int size) {
        return PageResponse.from(auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size)),
                a -> new ActivityItemDto(
                        a.getAction(),
                        a.getEntityType(),
                        a.getActor() != null ? a.getActor().getFullName() : "System",
                        a.getDetails(),
                        a.getCreatedAt()
                ));
    }

    private List<ActivityItemDto> recentActivity(int limit) {
        return auditLogs(0, limit).content();
    }
}
