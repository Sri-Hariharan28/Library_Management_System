package com.codethon.library.circulation;

import com.codethon.library.circulation.dto.CirculationDtos.*;
import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.*;
import com.codethon.library.entity.*;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ForbiddenOperationException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.fine.FineService;
import com.codethon.library.policy.PolicyService;
import com.codethon.library.repository.*;
import com.codethon.library.reservation.ReservationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class CirculationService {

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final OverrideRequestRepository overrideRepository;
    private final PolicyService policyService;
    private final FineService fineService;
    private final ReservationService reservationService;
    private final AuditService auditService;

    public CirculationService(
            LoanRepository loanRepository,
            BookRepository bookRepository,
            BookCopyRepository copyRepository,
            UserRepository userRepository,
            ReservationRepository reservationRepository,
            OverrideRequestRepository overrideRepository,
            PolicyService policyService,
            FineService fineService,
            ReservationService reservationService,
            AuditService auditService
    ) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.userRepository = userRepository;
        this.reservationRepository = reservationRepository;
        this.overrideRepository = overrideRepository;
        this.policyService = policyService;
        this.fineService = fineService;
        this.reservationService = reservationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public EligibilityDto checkEligibility(String collegeId) {
        User member = userRepository.findByCollegeIdIgnoreCase(collegeId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with College ID: " + collegeId));
        return buildEligibility(member);
    }

    @Transactional(readOnly = true)
    public EligibilityDto checkEligibilityByMemberId(Long memberId) {
        User member = userRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        return buildEligibility(member);
    }

    private EligibilityDto buildEligibility(User member) {
        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        MemberType type = member.getMemberType() != null ? member.getMemberType() : MemberType.STUDENT;
        int maxBooks = type == MemberType.FACULTY ? policy.getFacultyMaxBooks() : policy.getStudentMaxBooks();
        int loanDays = type == MemberType.FACULTY ? policy.getFacultyLoanDays() : policy.getStudentLoanDays();
        long activeLoans = loanRepository.countByMemberIdAndStatus(member.getId(), LoanStatus.ACTIVE);
        BigDecimal unpaid = fineService.getOutstandingBalance(member.getId());
        boolean hasOverdue = loanRepository.existsByMemberIdAndStatusAndDueDateBefore(member.getId(), LoanStatus.ACTIVE, LocalDate.now());
        // Strictly greater than ₹100 blocks issue; exactly ₹100.00 is permitted.
        boolean fineBlocked = unpaid.compareTo(policy.getFineBlockThreshold()) > 0;
        boolean limitReached = activeLoans >= maxBooks;
        boolean activeAccount = member.getRole() == Role.MEMBER && member.getAccountStatus() == AccountStatus.ACTIVE;

        Optional<OverrideRequest> approvedOverride = overrideRepository
                .findFirstByMemberIdAndStatusOrderByReviewedAtDesc(member.getId(), OverrideStatus.APPROVED);

        boolean eligible = activeAccount && !fineBlocked && !limitReached;
        String blockingReason = null;
        if (!activeAccount) {
            blockingReason = "Account is not active (" + member.getAccountStatus() + ").";
        } else if (fineBlocked) {
            blockingReason = "Outstanding unpaid fines (₹" + unpaid.toPlainString()
                    + ") exceed the ₹" + policy.getFineBlockThreshold().toPlainString() + " limit.";
        } else if (limitReached) {
            blockingReason = "Maximum active loan limit reached (" + activeLoans + "/" + maxBooks + ").";
        }

        return new EligibilityDto(
                member.getId(),
                member.getCollegeId(),
                member.getFullName(),
                member.getDepartment(),
                type,
                member.getAccountStatus(),
                activeLoans,
                maxBooks,
                loanDays,
                unpaid,
                policy.getFineBlockThreshold(),
                hasOverdue,
                fineBlocked,
                limitReached,
                eligible,
                blockingReason,
                approvedOverride.map(OverrideRequest::getId).orElse(null)
        );
    }

    @Transactional
    public LoanDto issueBook(IssueRequest req, Long librarianId) {
        User member = userRepository.findByCollegeIdIgnoreCase(req.collegeId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with College ID: " + req.collegeId()));
        if (member.getRole() != Role.MEMBER || member.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Member account must be ACTIVE before issuing books.");
        }
        User librarian = userRepository.findById(librarianId)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian account not found."));

        BookCopy copy = copyRepository.findByAccessionForUpdate(req.accessionNumber().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + req.accessionNumber()));

        if (loanRepository.existsByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE)) {
            throw new ConflictException("This physical copy already has an active loan.");
        }

        Reservation fulfilledReservation = null;
        if (copy.getCirculationStatus() == CopyStatus.RESERVED) {
            fulfilledReservation = reservationRepository
                    .findFirstByBookIdAndMemberIdAndStatusOrderByRequestedAtAsc(
                            copy.getBook().getId(), member.getId(), ReservationStatus.HELD)
                    .filter(r -> r.getCopy() != null && r.getCopy().getId().equals(copy.getId()))
                    .orElseThrow(() -> new BusinessRuleException("This copy is RESERVED for another member in the FIFO queue."));
        } else if (copy.getCirculationStatus() != CopyStatus.AVAILABLE) {
            throw new BusinessRuleException("Copy is not available for issue (current status: " + copy.getCirculationStatus() + ").");
        }

        EligibilityDto eligibility = buildEligibility(member);
        OverrideRequest usedOverride = null;
        if (!eligibility.eligibleToBorrow()) {
            if (req.overrideRequestId() == null) {
                throw new BusinessRuleException(eligibility.blockingReason());
            }
            OverrideRequest override = overrideRepository.findDetailedById(req.overrideRequestId())
                    .orElseThrow(() -> new ResourceNotFoundException("Override request not found."));
            if (!override.getMember().getId().equals(member.getId())) {
                throw new BusinessRuleException("Override request does not belong to this member.");
            }
            if (override.getStatus() != OverrideStatus.APPROVED) {
                throw new BusinessRuleException("Override request is not APPROVED (status: " + override.getStatus() + ").");
            }
            override.setStatus(OverrideStatus.CONSUMED);
            override.setConsumedAt(LocalDateTime.now());
            usedOverride = overrideRepository.save(override);
        }

        LocalDate today = LocalDate.now();
        Loan loan = new Loan();
        loan.setMember(member);
        loan.setCopy(copy);
        loan.setIssuedBy(librarian);
        loan.setIssueDate(today);
        loan.setDueDate(today.plusDays(eligibility.loanDays()));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewalCount(0);
        loan.setActiveCopyLock(copy.getId());
        loan.setOverrideRequest(usedOverride);
        loan.setNotes(req.notes());
        Loan saved = loanRepository.save(loan);

        copy.setCirculationStatus(CopyStatus.ON_LOAN);
        copyRepository.save(copy);

        if (fulfilledReservation != null) {
            fulfilledReservation.setStatus(ReservationStatus.FULFILLED);
            fulfilledReservation.setResolvedAt(LocalDateTime.now());
            reservationRepository.save(fulfilledReservation);
        }

        auditService.record(librarian, "BOOK_ISSUED", "LOAN", String.valueOf(saved.getId()),
                "Issued " + copy.getAccessionNumber() + " to " + member.getCollegeId()
                        + (usedOverride != null ? " (override #" + usedOverride.getId() + ")" : ""));
        return toLoanDto(saved);
    }

    /**
     * Direct online self-borrowing by an authenticated ACTIVE member.
     * Member identity is derived strictly from the JWT principal, never from the client body.
     * Locks an AVAILABLE physical copy with PESSIMISTIC_WRITE to prevent concurrent double-allocation.
     */
    @Transactional
    public LoanDto borrowBookByMember(Long authenticatedMemberId, BorrowBookRequest req) {
        User member = userRepository.findById(authenticatedMemberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member account not found."));
        if (member.getRole() != Role.MEMBER || member.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Your member account must be ACTIVE to borrow books.");
        }

        Book book = bookRepository.findById(req.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + req.bookId()));

        if (loanRepository.existsByMemberIdAndCopyBookIdAndStatus(member.getId(), book.getId(), LoanStatus.ACTIVE)) {
            throw new ConflictException("You already have an active loan for \"" + book.getTitle() + "\".");
        }

        EligibilityDto eligibility = buildEligibility(member);
        if (!eligibility.eligibleToBorrow()) {
            throw new BusinessRuleException(eligibility.blockingReason());
        }

        List<BookCopy> availableCopies = copyRepository.findAvailableCopiesForUpdate(book.getId(), PageRequest.of(0, 1));
        if (availableCopies.isEmpty()) {
            throw new BusinessRuleException("No physical copies are currently available to borrow. You can reserve this book instead.");
        }

        BookCopy copy = availableCopies.get(0);
        if (copy.getCirculationStatus() != CopyStatus.AVAILABLE
                || loanRepository.existsByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE)) {
            throw new ConflictException("The selected physical copy is no longer available. Please try again.");
        }

        LocalDate today = LocalDate.now();
        Loan loan = new Loan();
        loan.setMember(member);
        loan.setCopy(copy);
        loan.setIssuedBy(member);
        loan.setIssueDate(today);
        loan.setDueDate(today.plusDays(eligibility.loanDays()));
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setRenewalCount(0);
        loan.setActiveCopyLock(copy.getId());
        loan.setNotes(req.notes() != null && !req.notes().isBlank() ? req.notes().trim() : "Borrowed online by member");
        Loan saved = loanRepository.save(loan);

        copy.setCirculationStatus(CopyStatus.ON_LOAN);
        copyRepository.save(copy);

        auditService.record(member, "MEMBER_SELF_BORROWED", "LOAN", String.valueOf(saved.getId()),
                "Member " + member.getCollegeId() + " borrowed " + copy.getAccessionNumber()
                        + " (" + book.getTitle() + "), due " + saved.getDueDate());
        return toLoanDto(saved);
    }

    @Transactional
    public ReturnResultDto returnBook(ReturnRequest req, Long librarianId) {
        User librarian = userRepository.findById(librarianId)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian account not found."));
        BookCopy copy = copyRepository.findByAccessionForUpdate(req.accessionNumber().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + req.accessionNumber()));
        Loan loan = loanRepository.findByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE)
                .orElseThrow(() -> new BusinessRuleException("No active loan found for copy: " + copy.getAccessionNumber()));

        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        LocalDate today = LocalDate.now();
        long overdueDays = Math.max(0L, ChronoUnit.DAYS.between(loan.getDueDate(), today));
        Fine fine = fineService.createOverdueFineIfAbsent(loan, overdueDays, policy.getFinePerDay());

        loan.setStatus(LoanStatus.RETURNED);
        loan.setReturnDate(today);
        loan.setReturnedTo(librarian);
        loan.setActiveCopyLock(null);
        if (req.notes() != null && !req.notes().isBlank()) {
            loan.setNotes(req.notes().trim());
        }
        Loan savedLoan = loanRepository.save(loan);

        Optional<Reservation> heldOpt = reservationService.assignCopyToNextOrRelease(copy);

        auditService.record(librarian, "BOOK_RETURNED", "LOAN", String.valueOf(savedLoan.getId()),
                "Returned " + copy.getAccessionNumber() + " (overdueDays=" + overdueDays + ").");

        return new ReturnResultDto(
                toLoanDto(savedLoan),
                overdueDays,
                fine != null ? fine.getAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                copy.getCirculationStatus(),
                heldOpt.map(Reservation::getId).orElse(null),
                heldOpt.map(r -> r.getMember().getCollegeId()).orElse(null),
                heldOpt.map(Reservation::getHoldExpiresAt).orElse(null)
        );
    }

    /**
     * Separate workflow for LOST and DAMAGED copies. Never applies an arbitrary fee:
     * only creates a fine if an explicit chargeAmount is supplied or configured in loan_policies.
     */
    @Transactional
    public ReturnResultDto reportLostOrDamaged(LostDamagedRequest req, Long librarianId) {
        if (req.incidentType() == CopyCondition.GOOD) {
            throw new BusinessRuleException("Incident type must be LOST or DAMAGED. Use normal return for GOOD copies.");
        }
        User librarian = userRepository.findById(librarianId)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian account not found."));
        BookCopy copy = copyRepository.findByAccessionForUpdate(req.accessionNumber().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + req.accessionNumber()));

        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        Optional<Loan> activeLoanOpt = loanRepository.findByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE);

        CopyStatus targetStatus = req.incidentType() == CopyCondition.LOST ? CopyStatus.LOST : CopyStatus.DAMAGED;
        copy.setConditionStatus(req.incidentType());
        copy.setCirculationStatus(targetStatus);
        if (req.notes() != null && !req.notes().isBlank()) {
            copy.setNotes(req.notes().trim());
        }
        copyRepository.save(copy);

        Loan savedLoan = null;
        Fine incidentFine = null;
        if (activeLoanOpt.isPresent()) {
            Loan loan = activeLoanOpt.get();
            loan.setStatus(req.incidentType() == CopyCondition.LOST ? LoanStatus.LOST : LoanStatus.DAMAGED);
            loan.setReturnDate(LocalDate.now());
            loan.setReturnedTo(librarian);
            loan.setActiveCopyLock(null);
            loan.setNotes(req.notes());
            savedLoan = loanRepository.save(loan);

            BigDecimal charge = req.chargeAmount();
            if (charge == null) {
                charge = req.incidentType() == CopyCondition.LOST ? policy.getLostReplacementFee() : policy.getDamagedFee();
            }
            if (charge != null && charge.compareTo(BigDecimal.ZERO) > 0) {
                incidentFine = fineService.createCopyIncidentFine(
                        loan.getMember(),
                        savedLoan,
                        copy,
                        req.incidentType() == CopyCondition.LOST ? FineType.LOST : FineType.DAMAGED,
                        charge,
                        req.incidentType().name() + " copy " + copy.getAccessionNumber()
                                + (req.notes() != null && !req.notes().isBlank() ? " — " + req.notes().trim() : "")
                );
            }
        }

        auditService.record(librarian, "COPY_" + req.incidentType().name(), "BOOK_COPY", String.valueOf(copy.getId()),
                "Reported " + req.incidentType().name() + " for " + copy.getAccessionNumber()
                        + (incidentFine != null ? " (charge=₹" + incidentFine.getAmount().toPlainString() + ")" : " (no charge applied)"));

        return new ReturnResultDto(
                savedLoan != null ? toLoanDto(savedLoan) : null,
                0L,
                incidentFine != null ? incidentFine.getAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                copy.getCirculationStatus(),
                null,
                null,
                null
        );
    }

    @Transactional
    public LoanDto renewLoan(Long loanId, Long actorId, Role actorRole) {
        Loan loan = loanRepository.findDetailedById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found: " + loanId));
        if (actorRole == Role.MEMBER && !loan.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You can only renew your own loans.");
        }
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new BusinessRuleException("Only active loans can be renewed.");
        }
        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        if (loan.getRenewalCount() >= policy.getMaxRenewals()) {
            throw new BusinessRuleException("This loan has already been renewed the maximum number of times (" + policy.getMaxRenewals() + ").");
        }
        if (reservationRepository.existsByBookIdAndStatusIn(loan.getCopy().getBook().getId(), ReservationService.ACTIVE_STATUSES)) {
            throw new BusinessRuleException("Renewal is not allowed because an active reservation exists for this book.");
        }

        int extensionDays = loan.getMember().getMemberType() == MemberType.FACULTY
                ? policy.getFacultyLoanDays()
                : policy.getStudentLoanDays();
        loan.setDueDate(loan.getDueDate().plusDays(extensionDays));
        loan.setRenewalCount(loan.getRenewalCount() + 1);
        Loan saved = loanRepository.save(loan);

        User actor = userRepository.findById(actorId).orElse(null);
        auditService.record(actor, "LOAN_RENEWED", "LOAN", String.valueOf(saved.getId()),
                "Renewed " + saved.getCopy().getAccessionNumber() + " to due date " + saved.getDueDate());
        return toLoanDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<LoanDto> getMemberActiveLoans(Long memberId, Pageable pageable) {
        return PageResponse.from(loanRepository.findByMemberIdAndStatusOrderByDueDateAsc(memberId, LoanStatus.ACTIVE, pageable), this::toLoanDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<LoanDto> getMemberLoanHistory(Long memberId, Pageable pageable) {
        return PageResponse.from(loanRepository.findByMemberIdOrderByIssueDateDesc(memberId, pageable), this::toLoanDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<LoanDto> getOverdueLoans(Pageable pageable) {
        return PageResponse.from(loanRepository.findOverdueLoans(LocalDate.now(), pageable), this::toLoanDto);
    }

    @Transactional(readOnly = true)
    public LoanDto getLoanForActor(Long loanId, Long actorId, Role actorRole) {
        Loan loan = loanRepository.findDetailedById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found: " + loanId));
        if (actorRole == Role.MEMBER && !loan.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You do not have access to this loan.");
        }
        return toLoanDto(loan);
    }

    public LoanDto toLoanDto(Loan l) {
        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        LocalDate referenceDate = l.getStatus() == LoanStatus.ACTIVE ? LocalDate.now() : (l.getReturnDate() != null ? l.getReturnDate() : LocalDate.now());
        long overdueDays = Math.max(0L, ChronoUnit.DAYS.between(l.getDueDate(), referenceDate));
        BigDecimal estFine = policy.getFinePerDay().multiply(BigDecimal.valueOf(overdueDays)).setScale(2, RoundingMode.HALF_UP);

        boolean hasReservation = l.getStatus() == LoanStatus.ACTIVE
                && reservationRepository.existsByBookIdAndStatusIn(l.getCopy().getBook().getId(), ReservationService.ACTIVE_STATUSES);
        boolean canRenew = l.getStatus() == LoanStatus.ACTIVE
                && l.getRenewalCount() < policy.getMaxRenewals()
                && !hasReservation;
        String blockedReason = null;
        if (l.getStatus() == LoanStatus.ACTIVE && !canRenew) {
            if (l.getRenewalCount() >= policy.getMaxRenewals()) {
                blockedReason = "Maximum renewal limit reached (" + policy.getMaxRenewals() + ")";
            } else if (hasReservation) {
                blockedReason = "Reserved by another member";
            }
        }

        return new LoanDto(
                l.getId(),
                l.getMember().getId(),
                l.getMember().getCollegeId(),
                l.getMember().getFullName(),
                l.getMember().getMemberType(),
                l.getCopy().getBook().getId(),
                l.getCopy().getBook().getTitle(),
                l.getCopy().getBook().getIsbn13(),
                l.getCopy().getId(),
                l.getCopy().getAccessionNumber(),
                l.getIssueDate(),
                l.getDueDate(),
                l.getReturnDate(),
                l.getStatus(),
                l.getRenewalCount(),
                policy.getMaxRenewals(),
                canRenew,
                blockedReason,
                overdueDays,
                estFine,
                l.getNotes()
        );
    }
}
