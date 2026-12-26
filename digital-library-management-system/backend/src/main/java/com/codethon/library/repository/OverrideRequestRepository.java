package com.codethon.library.repository;

import com.codethon.library.domain.OverrideStatus;
import com.codethon.library.entity.OverrideRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OverrideRequestRepository extends JpaRepository<OverrideRequest, Long> {

    long countByStatus(OverrideStatus status);

    @EntityGraph(attributePaths = {"member", "requestedBy", "reviewedBy"})
    Optional<OverrideRequest> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"member", "requestedBy", "reviewedBy"})
    Page<OverrideRequest> findByStatusOrderByRequestedAtDesc(OverrideStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"member", "requestedBy", "reviewedBy"})
    Page<OverrideRequest> findAllByOrderByRequestedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"member", "requestedBy", "reviewedBy"})
    Optional<OverrideRequest> findFirstByMemberIdAndStatusOrderByReviewedAtDesc(Long memberId, OverrideStatus status);
}
