package com.example.demo.repository;

import com.example.demo.entity.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * PaymentRepository - Data access for payments
 */
@Repository
public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {

    Optional<PaymentEntity> findByPaypalOrderId(String paypalOrderId);
    List<PaymentEntity> findByStatus(PaymentEntity.PaymentStatus status);
    List<PaymentEntity> findByPayerEmail(String payerEmail);
    Long countByStatus(PaymentEntity.PaymentStatus status);
}
