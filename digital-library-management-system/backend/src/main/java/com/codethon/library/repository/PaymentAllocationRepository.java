package com.codethon.library.repository;

import com.codethon.library.entity.PaymentAllocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {
    @EntityGraph(attributePaths = {"fine"})
    List<PaymentAllocation> findByPaymentId(Long paymentId);
}
