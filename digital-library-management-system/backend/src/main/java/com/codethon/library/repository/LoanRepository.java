package com.codethon.library.repository;

import com.codethon.library.domain.LoanStatus;
import com.codethon.library.entity.Loan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByMemberIdAndStatus(Long memberId, LoanStatus status);
    long countByStatus(LoanStatus status);
    long countByStatusAndDueDateBefore(LoanStatus status, LocalDate date);
    boolean existsByCopyIdAndStatus(Long copyId, LoanStatus status);
    boolean existsByCopyBookIdAndStatus(Long bookId, LoanStatus status);
    boolean existsByMemberIdAndCopyBookIdAndStatus(Long memberId, Long bookId, LoanStatus status);
    boolean existsByMemberIdAndStatusAndDueDateBefore(Long memberId, LoanStatus status, LocalDate date);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book", "issuedBy"})
    Optional<Loan> findByCopyIdAndStatus(Long copyId, LoanStatus status);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book", "issuedBy"})
    Optional<Loan> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book"})
    Page<Loan> findByMemberIdAndStatusOrderByDueDateAsc(Long memberId, LoanStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book"})
    Page<Loan> findByMemberIdOrderByIssueDateDesc(Long memberId, Pageable pageable);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book"})
    @Query("SELECT l FROM Loan l WHERE l.status = com.codethon.library.domain.LoanStatus.ACTIVE AND l.dueDate < :today ORDER BY l.dueDate ASC")
    Page<Loan> findOverdueLoans(@Param("today") LocalDate today, Pageable pageable);

    @EntityGraph(attributePaths = {"member", "copy", "copy.book"})
    List<Loan> findTop10ByOrderByUpdatedAtDesc();

    @Query("""
            SELECT l.copy.book.id, l.copy.book.title, l.copy.book.isbn13, COUNT(l.id) AS borrowCount
            FROM Loan l
            WHERE l.issueDate BETWEEN :fromDate AND :toDate
            GROUP BY l.copy.book.id, l.copy.book.title, l.copy.book.isbn13
            ORDER BY COUNT(l.id) DESC
            """)
    List<Object[]> findMostBorrowedBetween(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );
}
