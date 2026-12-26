package com.codethon.library.repository;

import com.codethon.library.entity.LoanPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LoanPolicyRepository extends JpaRepository<LoanPolicy, Long> {
    Optional<LoanPolicy> findByPolicyKey(String policyKey);
}
