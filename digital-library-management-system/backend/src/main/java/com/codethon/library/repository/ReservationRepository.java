package com.codethon.library.repository;

import com.codethon.library.domain.ReservationStatus;
import com.codethon.library.entity.Reservation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByBookIdAndMemberIdAndStatusIn(Long bookId, Long memberId, Collection<ReservationStatus> statuses);
    boolean existsByBookIdAndStatusIn(Long bookId, Collection<ReservationStatus> statuses);
    long countByStatusIn(Collection<ReservationStatus> statuses);
    long countByMemberIdAndStatusIn(Long memberId, Collection<ReservationStatus> statuses);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    List<Reservation> findByBookIdAndStatusOrderByRequestedAtAscIdAsc(Long bookId, ReservationStatus status);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    Optional<Reservation> findFirstByBookIdAndStatusOrderByRequestedAtAscIdAsc(Long bookId, ReservationStatus status);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    Optional<Reservation> findFirstByBookIdAndMemberIdAndStatusOrderByRequestedAtAsc(Long bookId, Long memberId, ReservationStatus status);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    Optional<Reservation> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    Page<Reservation> findByMemberIdOrderByRequestedAtDesc(Long memberId, Pageable pageable);

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    @Query("""
            SELECT r FROM Reservation r
            WHERE (:bookId IS NULL OR r.book.id = :bookId)
              AND (:status IS NULL OR r.status = :status)
            ORDER BY r.requestedAt ASC, r.id ASC
            """)
    Page<Reservation> searchReservations(
            @Param("bookId") Long bookId,
            @Param("status") ReservationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"book", "member", "copy"})
    List<Reservation> findByStatusAndHoldExpiresAtBefore(ReservationStatus status, LocalDateTime now);

    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.book.id = :bookId
              AND r.status = com.codethon.library.domain.ReservationStatus.WAITING
              AND (r.requestedAt < :requestedAt OR (r.requestedAt = :requestedAt AND r.id <= :id))
            """)
    long computeQueuePosition(
            @Param("bookId") Long bookId,
            @Param("requestedAt") LocalDateTime requestedAt,
            @Param("id") Long id
    );
}
