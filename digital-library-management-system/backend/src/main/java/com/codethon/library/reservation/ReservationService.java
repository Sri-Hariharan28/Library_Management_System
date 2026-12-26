package com.codethon.library.reservation;

import com.codethon.library.circulation.dto.CirculationDtos.ReservationDto;
import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.*;
import com.codethon.library.entity.Book;
import com.codethon.library.entity.BookCopy;
import com.codethon.library.entity.LoanPolicy;
import com.codethon.library.entity.Reservation;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ForbiddenOperationException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.policy.PolicyService;
import com.codethon.library.repository.BookCopyRepository;
import com.codethon.library.repository.BookRepository;
import com.codethon.library.repository.ReservationRepository;
import com.codethon.library.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    public static final List<ReservationStatus> ACTIVE_STATUSES = List.of(ReservationStatus.WAITING, ReservationStatus.HELD);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final UserRepository userRepository;
    private final PolicyService policyService;
    private final AuditService auditService;

    public ReservationService(
            ReservationRepository reservationRepository,
            BookRepository bookRepository,
            BookCopyRepository copyRepository,
            UserRepository userRepository,
            PolicyService policyService,
            AuditService auditService
    ) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.userRepository = userRepository;
        this.policyService = policyService;
        this.auditService = auditService;
    }

    @Transactional
    public ReservationDto createReservation(Long memberId, Long bookId) {
        User member = userRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        if (member.getRole() != Role.MEMBER || member.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Only active members can reserve books.");
        }
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + bookId));

        long available = copyRepository.countByBookIdAndCirculationStatus(bookId, CopyStatus.AVAILABLE);
        if (available > 0) {
            throw new BusinessRuleException("Copies are currently available. Please use Borrow Now to borrow directly.");
        }
        if (reservationRepository.existsByBookIdAndMemberIdAndStatusIn(bookId, memberId, ACTIVE_STATUSES)) {
            throw new ConflictException("You already have an active reservation for this title.");
        }

        Reservation r = new Reservation();
        r.setBook(book);
        r.setMember(member);
        r.setStatus(ReservationStatus.WAITING);
        r.setRequestedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        Reservation saved = reservationRepository.saveAndFlush(r);

        auditService.record(member, "RESERVATION_CREATED", "RESERVATION", String.valueOf(saved.getId()),
                "Reserved book: " + book.getTitle());
        return toDto(saved);
    }

    @Transactional
    public ReservationDto cancelReservation(Long reservationId, Long actorId, Role actorRole, String reason) {
        Reservation r = reservationRepository.findDetailedById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + reservationId));
        if (actorRole == Role.MEMBER && !r.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You can only cancel your own reservations.");
        }
        if (!ACTIVE_STATUSES.contains(r.getStatus())) {
            throw new BusinessRuleException("Only waiting or held reservations can be cancelled.");
        }

        BookCopy assignedCopy = r.getCopy();
        ReservationStatus previous = r.getStatus();
        r.setStatus(ReservationStatus.CANCELLED);
        r.setCopy(null);
        r.setResolvedAt(LocalDateTime.now());
        r.setCancellationReason(reason != null && !reason.isBlank() ? reason.trim() : "Cancelled by user");
        Reservation saved = reservationRepository.save(r);

        if (previous == ReservationStatus.HELD && assignedCopy != null) {
            BookCopy lockedCopy = copyRepository.findByIdForUpdate(assignedCopy.getId()).orElse(assignedCopy);
            assignCopyToNextOrRelease(lockedCopy);
        }

        User actor = userRepository.findById(actorId).orElse(null);
        auditService.record(actor, "RESERVATION_CANCELLED", "RESERVATION", String.valueOf(saved.getId()),
                "Cancelled reservation for " + saved.getBook().getTitle());
        return toDto(saved);
    }

    /**
     * Called inside a return or cancellation transaction with the copy already write-locked.
     */
    @Transactional
    public Optional<Reservation> assignCopyToNextOrRelease(BookCopy copy) {
        LoanPolicy policy = policyService.getDefaultPolicyEntity();
        Optional<Reservation> nextOpt = reservationRepository
                .findFirstByBookIdAndStatusOrderByRequestedAtAscIdAsc(copy.getBook().getId(), ReservationStatus.WAITING);
        if (nextOpt.isPresent()) {
            Reservation next = nextOpt.get();
            LocalDateTime now = LocalDateTime.now();
            next.setCopy(copy);
            next.setStatus(ReservationStatus.HELD);
            next.setHeldAt(now);
            next.setHoldExpiresAt(now.plusDays(policy.getReservationHoldDays()));
            reservationRepository.save(next);

            copy.setCirculationStatus(CopyStatus.RESERVED);
            copyRepository.save(copy);
            return Optional.of(next);
        }
        copy.setCirculationStatus(CopyStatus.AVAILABLE);
        copyRepository.save(copy);
        return Optional.empty();
    }

    @Scheduled(cron = "${app.reservations.expiry-cron:0 */10 * * * *}")
    @Transactional
    public int expireOverdueHolds() {
        List<Reservation> expired = reservationRepository.findByStatusAndHoldExpiresAtBefore(
                ReservationStatus.HELD, LocalDateTime.now());
        int count = 0;
        for (Reservation r : expired) {
            BookCopy copy = r.getCopy();
            r.setStatus(ReservationStatus.EXPIRED);
            r.setCopy(null);
            r.setResolvedAt(LocalDateTime.now());
            r.setCancellationReason("2-day pickup hold expired");
            reservationRepository.save(r);
            count++;

            if (copy != null) {
                BookCopy lockedCopy = copyRepository.findByIdForUpdate(copy.getId()).orElse(copy);
                if (lockedCopy.getCirculationStatus() == CopyStatus.RESERVED) {
                    assignCopyToNextOrRelease(lockedCopy);
                }
            }
        }
        if (count > 0) {
            log.info("Expired {} overdue reservation hold(s).", count);
        }
        return count;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReservationDto> getMemberReservations(Long memberId, Pageable pageable) {
        return PageResponse.from(reservationRepository.findByMemberIdOrderByRequestedAtDesc(memberId, pageable), this::toDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReservationDto> searchReservations(Long bookId, ReservationStatus status, Pageable pageable) {
        return PageResponse.from(reservationRepository.searchReservations(bookId, status, pageable), this::toDto);
    }

    @Transactional(readOnly = true)
    public ReservationDto getReservationForMember(Long id, Long actorId, Role actorRole) {
        Reservation r = reservationRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + id));
        if (actorRole == Role.MEMBER && !r.getMember().getId().equals(actorId)) {
            throw new ForbiddenOperationException("You do not have access to this reservation.");
        }
        return toDto(r);
    }

    public ReservationDto toDto(Reservation r) {
        long queuePos = r.getStatus() == ReservationStatus.WAITING
                ? reservationRepository.computeQueuePosition(r.getBook().getId(), r.getRequestedAt(), r.getId())
                : 0L;
        return new ReservationDto(
                r.getId(),
                r.getBook().getId(),
                r.getBook().getTitle(),
                r.getBook().getIsbn13(),
                r.getMember().getId(),
                r.getMember().getCollegeId(),
                r.getMember().getFullName(),
                r.getCopy() != null ? r.getCopy().getId() : null,
                r.getCopy() != null ? r.getCopy().getAccessionNumber() : null,
                r.getStatus(),
                queuePos,
                r.getRequestedAt(),
                r.getHeldAt(),
                r.getHoldExpiresAt(),
                r.getResolvedAt(),
                r.getCancellationReason()
        );
    }
}
