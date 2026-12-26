package com.codethon.library.policy;

import com.codethon.library.common.AuditService;
import com.codethon.library.entity.LoanPolicy;
import com.codethon.library.entity.User;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.policy.PolicyDtos.PolicyDto;
import com.codethon.library.policy.PolicyDtos.UpdatePolicyRequest;
import com.codethon.library.repository.LoanPolicyRepository;
import com.codethon.library.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PolicyService {

    public static final String DEFAULT_KEY = "DEFAULT";

    private final LoanPolicyRepository policyRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public PolicyService(LoanPolicyRepository policyRepository, UserRepository userRepository, AuditService auditService) {
        this.policyRepository = policyRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public LoanPolicy getDefaultPolicyEntity() {
        return policyRepository.findByPolicyKey(DEFAULT_KEY)
                .orElseThrow(() -> new ResourceNotFoundException("Default loan policy is not configured."));
    }

    @Transactional(readOnly = true)
    public PolicyDto getCurrentPolicy() {
        return PolicyDto.from(getDefaultPolicyEntity());
    }

    @Transactional
    public PolicyDto updatePolicy(UpdatePolicyRequest req, Long adminId) {
        LoanPolicy p = getDefaultPolicyEntity();
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin account not found."));
        p.setStudentMaxBooks(req.studentMaxBooks());
        p.setStudentLoanDays(req.studentLoanDays());
        p.setFacultyMaxBooks(req.facultyMaxBooks());
        p.setFacultyLoanDays(req.facultyLoanDays());
        p.setFinePerDay(req.finePerDay());
        p.setFineBlockThreshold(req.fineBlockThreshold());
        p.setMaxRenewals(req.maxRenewals());
        p.setReservationHoldDays(req.reservationHoldDays());
        p.setLostReplacementFee(req.lostReplacementFee());
        p.setDamagedFee(req.damagedFee());
        p.setUpdatedBy(admin);
        LoanPolicy saved = policyRepository.save(p);
        auditService.record(admin, "POLICY_UPDATED", "LOAN_POLICY", saved.getPolicyKey(),
                "Updated library borrowing policy settings.");
        return PolicyDto.from(saved);
    }
}
