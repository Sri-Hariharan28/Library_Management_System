package com.codethon.library.policy;

import com.codethon.library.policy.PolicyDtos.PolicyDto;
import com.codethon.library.policy.PolicyDtos.UpdatePolicyRequest;
import com.codethon.library.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Loan Policies")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping("/api/v1/policies/current")
    @Operation(summary = "View active library borrowing policies")
    public PolicyDto current() {
        return policyService.getCurrentPolicy();
    }

    @PutMapping("/api/v1/admin/policies")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update library borrowing policies (Admin only)")
    public PolicyDto update(@Valid @RequestBody UpdatePolicyRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return policyService.updatePolicy(request, principal.getId());
    }
}
