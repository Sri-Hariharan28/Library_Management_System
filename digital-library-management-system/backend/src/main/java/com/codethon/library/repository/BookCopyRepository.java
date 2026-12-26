package com.codethon.library.repository;

import com.codethon.library.domain.CopyStatus;
import com.codethon.library.entity.BookCopy;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    boolean existsByAccessionNumberIgnoreCase(String accessionNumber);

    @EntityGraph(attributePaths = {"book"})
    Optional<BookCopy> findByAccessionNumberIgnoreCase(String accessionNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bc FROM BookCopy bc JOIN FETCH bc.book WHERE LOWER(bc.accessionNumber) = LOWER(:accession)")
    Optional<BookCopy> findByAccessionForUpdate(@Param("accession") String accession);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bc FROM BookCopy bc JOIN FETCH bc.book WHERE bc.id = :id")
    Optional<BookCopy> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT bc FROM BookCopy bc
            WHERE bc.book.id = :bookId
              AND bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE
            ORDER BY bc.accessionNumber ASC
            """)
    List<BookCopy> findAvailableCopiesForUpdate(@Param("bookId") Long bookId, Pageable pageable);

    @Query("SELECT bc.accessionNumber FROM BookCopy bc WHERE UPPER(bc.accessionNumber) LIKE UPPER(CONCAT(:prefix, '%'))")
    List<String> findAccessionNumbersByPrefix(@Param("prefix") String prefix);

    @EntityGraph(attributePaths = {"book"})
    List<BookCopy> findByBookIdOrderByAccessionNumberAsc(Long bookId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bc FROM BookCopy bc WHERE bc.book.id = :bookId ORDER BY bc.accessionNumber ASC")
    List<BookCopy> findByBookIdForUpdate(@Param("bookId") Long bookId);

    long countByBookId(Long bookId);
    long countByBookIdAndCirculationStatus(Long bookId, CopyStatus status);
    long countByCirculationStatus(CopyStatus status);
    boolean existsByBookIdAndCirculationStatus(Long bookId, CopyStatus status);

    @Query("""
            SELECT bc.book.id,
                   COUNT(bc.id),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE THEN 1 ELSE 0 END),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.ON_LOAN THEN 1 ELSE 0 END),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.RESERVED THEN 1 ELSE 0 END),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.LOST THEN 1 ELSE 0 END),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.DAMAGED THEN 1 ELSE 0 END),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.RETIRED THEN 1 ELSE 0 END)
            FROM BookCopy bc
            WHERE bc.book.id IN :bookIds
            GROUP BY bc.book.id
            """)
    List<Object[]> summarizeCountsByBookIds(@Param("bookIds") Collection<Long> bookIds);

    @EntityGraph(attributePaths = {"book"})
    @Query("""
            SELECT bc FROM BookCopy bc
            WHERE (:bookId IS NULL OR bc.book.id = :bookId)
              AND (:status IS NULL OR bc.circulationStatus = :status)
              AND (:q IS NULL OR :q = ''
                   OR LOWER(bc.accessionNumber) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(bc.book.title) LIKE LOWER(CONCAT('%', :q, '%')))
            """)
    Page<BookCopy> searchCopies(
            @Param("bookId") Long bookId,
            @Param("status") CopyStatus status,
            @Param("q") String q,
            Pageable pageable
    );
}
