package com.codethon.library.repository;

import com.codethon.library.domain.FineStatus;
import com.codethon.library.domain.FineType;
import com.codethon.library.entity.Fine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface FineRepository extends JpaRepository<Fine, Long> {

    boolean existsByLoanIdAndFineType(Long loanId, FineType fineType);

    @Query("""
            SELECT COALESCE(SUM(f.amount - f.paidAmount), 0)
            FROM Fine f
            WHERE f.member.id = :memberId
              AND f.status IN :statuses
            """)
    BigDecimal sumOutstandingByMemberId(
            @Param("memberId") Long memberId,
            @Param("statuses") Collection<FineStatus> statuses
    );

    @Query("SELECT COALESCE(SUM(f.amount - f.paidAmount), 0) FROM Fine f WHERE f.status IN :statuses")
    BigDecimal sumAllOutstanding(@Param("statuses") Collection<FineStatus> statuses);

    @Query("SELECT COALESCE(SUM(f.paidAmount), 0) FROM Fine f")
    BigDecimal sumAllPaid();

    @EntityGraph(attributePaths = {"member", "loan", "copy", "copy.book"})
    List<Fine> findByMemberIdAndStatusInOrderByAssessedAtAscIdAsc(Long memberId, Collection<FineStatus> statuses);

    @EntityGraph(attributePaths = {"member", "loan", "copy", "copy.book"})
    Page<Fine> findByMemberIdOrderByAssessedAtDesc(Long memberId, Pageable pageable);

    @EntityGraph(attributePaths = {"member", "loan", "copy", "copy.book"})
    @Query("""
            SELECT f FROM Fine f
            WHERE (:memberId IS NULL OR f.member.id = :memberId)
              AND (:status IS NULL OR f.status = :status)
              AND (:fineType IS NULL OR f.fineType = :fineType)
            ORDER BY f.assessedAt DESC
            """)
    Page<Fine> searchFines(
            @Param("memberId") Long memberId,
            @Param("status") FineStatus status,
            @Param("fineType") FineType fineType,
            Pageable pageable
    );
}
