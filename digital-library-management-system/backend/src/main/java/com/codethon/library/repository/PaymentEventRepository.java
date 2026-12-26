package com.codethon.library.repository;

import com.codethon.library.entity.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {
    boolean existsByEventId(String eventId);
}
