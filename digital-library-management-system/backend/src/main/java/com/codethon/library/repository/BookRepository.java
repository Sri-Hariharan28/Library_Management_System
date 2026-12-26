package com.codethon.library.repository;

import com.codethon.library.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    boolean existsByIsbn13(String isbn13);
    Optional<Book> findByIsbn13(String isbn13);

    @EntityGraph(attributePaths = {"authors", "categories"})
    @Query("SELECT b FROM Book b WHERE b.id = :id")
    Optional<Book> findDetailedById(@Param("id") Long id);

    @Query(
            value = """
                    SELECT DISTINCT b FROM Book b
                    LEFT JOIN b.authors a
                    LEFT JOIN b.categories c
                    WHERE (:q IS NULL OR :q = ''
                           OR LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(b.isbn13, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(a.name, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :q, '%')))
                      AND (:categoryId IS NULL OR EXISTS (
                           SELECT 1 FROM Book b2 JOIN b2.categories c2 WHERE b2.id = b.id AND c2.id = :categoryId))
                      AND (:authorId IS NULL OR EXISTS (
                           SELECT 1 FROM Book b3 JOIN b3.authors a3 WHERE b3.id = b.id AND a3.id = :authorId))
                      AND (:newArrivalsSince IS NULL OR b.createdAt >= :newArrivalsSince)
                      AND (:availableOnly = FALSE OR EXISTS (
                           SELECT 1 FROM BookCopy bc WHERE bc.book.id = b.id AND bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE))
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT b.id) FROM Book b
                    LEFT JOIN b.authors a
                    LEFT JOIN b.categories c
                    WHERE (:q IS NULL OR :q = ''
                           OR LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(b.isbn13, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(a.name, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                           OR LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :q, '%')))
                      AND (:categoryId IS NULL OR EXISTS (
                           SELECT 1 FROM Book b2 JOIN b2.categories c2 WHERE b2.id = b.id AND c2.id = :categoryId))
                      AND (:authorId IS NULL OR EXISTS (
                           SELECT 1 FROM Book b3 JOIN b3.authors a3 WHERE b3.id = b.id AND a3.id = :authorId))
                      AND (:newArrivalsSince IS NULL OR b.createdAt >= :newArrivalsSince)
                      AND (:availableOnly = FALSE OR EXISTS (
                           SELECT 1 FROM BookCopy bc WHERE bc.book.id = b.id AND bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE))
                    """
    )
    Page<Book> searchCatalogue(
            @Param("q") String q,
            @Param("categoryId") Long categoryId,
            @Param("authorId") Long authorId,
            @Param("newArrivalsSince") LocalDateTime newArrivalsSince,
            @Param("availableOnly") boolean availableOnly,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"authors", "categories"})
    List<Book> findTop8ByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(LocalDateTime since);

    long countByCreatedAtGreaterThanEqual(LocalDateTime since);

    @Query("""
            SELECT b.id, b.title,
                   COUNT(bc.id),
                   SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE THEN 1 ELSE 0 END)
            FROM Book b
            LEFT JOIN BookCopy bc ON bc.book.id = b.id
            GROUP BY b.id, b.title
            HAVING SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE THEN 1 ELSE 0 END) <= 1
            ORDER BY SUM(CASE WHEN bc.circulationStatus = com.codethon.library.domain.CopyStatus.AVAILABLE THEN 1 ELSE 0 END) ASC, b.title ASC
            """)
    List<Object[]> findLowOrOutOfStockBooks(Pageable pageable);
}
