package com.codethon.library.override;

import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.OverrideStatus;
import com.codethon.library.domain.RestrictionType;
import com.codethon.library.entity.OverrideRequest;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.repository.OverrideRequestRepository;
import com.codethon.library.repository.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class OverrideService {

    public record CreateOverrideRequest(
            @NotNull Long memberId,
            @NotNull RestrictionType restrictionType,
            @Size(max = 500) String restrictionSnapshot,
            @NotBlank @Size(max = 500) String reason
    ) {}

    public record ReviewOverrideRequest(
            @NotNull Boolean approve,
            @Size(max = 500) String adminRemarks
    ) {}

    public record OverrideDto(
            Long id,
            Long memberId,
            String memberCollegeId,
            String memberName,
            Long requestedById,
            String requestedByName,
            Long reviewedById,
            String reviewedByName,
            RestrictionType restrictionType,
            String restrictionSnapshot,
            String reason,
            OverrideStatus status,
            String adminRemarks,
            LocalDateTime requestedAt,
            LocalDateTime reviewedAt,
            LocalDateTime consumedAt
    ) {}

    private final OverrideRequestRepository overrideRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public OverrideService(OverrideRequestRepository overrideRepository, UserRepository userRepository, AuditService auditService) {
        this.overrideRepository = overrideRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public OverrideDto createRequest(CreateOverrideRequest req, Long librarianId) {
        User member = userRepository.findById(req.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        User librarian = userRepository.findById(librarianId)
                .orElseThrow(() -> new ResourceNotFoundException("Librarian not found."));

        OverrideRequest or = new OverrideRequest();
        or.setMember(member);
        or.setRequestedBy(librarian);
        or.setRestrictionType(req.restrictionType());
        or.setRestrictionSnapshot(req.restrictionSnapshot());
        or.setReason(req.reason().trim());
        or.setStatus(OverrideStatus.PENDING);
        OverrideRequest saved = overrideRepository.save(or);

        auditService.record(librarian, "OVERRIDE_REQUESTED", "OVERRIDE_REQUEST", String.valueOf(saved.getId()),
                "Requested " + req.restrictionType() + " override for " + member.getCollegeId());
        return toDto(saved);
    }

    @Transactional
    public OverrideDto reviewRequest(Long id, ReviewOverrideRequest req, Long adminId) {
        OverrideRequest or = overrideRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Override request not found: " + id));
        if (or.getStatus() != OverrideStatus.PENDING) {
            throw new BusinessRuleException("Only PENDING override requests can be reviewed.");
        }
        if (or.getRequestedBy().getId().equals(adminId)) {
            throw new BusinessRuleException("Self-approval of override requests is not permitted.");
        }
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin not found."));
        or.setStatus(Boolean.TRUE.equals(req.approve()) ? OverrideStatus.APPROVED : OverrideStatus.REJECTED);
        or.setReviewedBy(admin);
        or.setReviewedAt(LocalDateTime.now());
        or.setAdminRemarks(req.adminRemarks());
        OverrideRequest saved = overrideRepository.save(or);

        auditService.record(admin, "OVERRIDE_" + saved.getStatus().name(), "OVERRIDE_REQUEST", String.valueOf(saved.getId()),
                "Decision: " + saved.getStatus().name());
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<OverrideDto> list(OverrideStatus status, Pageable pageable) {
        return PageResponse.from(
                status != null
                        ? overrideRepository.findByStatusOrderByRequestedAtDesc(status, pageable)
                        : overrideRepository.findAllByOrderByRequestedAtDesc(pageable),
                this::toDto
        );
    }

    private OverrideDto toDto(OverrideRequest o) {
        return new OverrideDto(
                o.getId(),
                o.getMember().getId(),
                o.getMember().getCollegeId(),
                o.getMember().getFullName(),
                o.getRequestedBy().getId(),
                o.getRequestedBy().getFullName(),
                o.getReviewedBy() != null ? o.getReviewedBy().getId() : null,
                o.getReviewedBy() != null ? o.getReviewedBy().getFullName() : null,
                o.getRestrictionType(),
                o.getRestrictionSnapshot(),
                o.getReason(),
                o.getStatus(),
                o.getAdminRemarks(),
                o.getRequestedAt(),
                o.getReviewedAt(),
                o.getConsumedAt()
        );
    }
}
