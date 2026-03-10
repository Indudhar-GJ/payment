package com.CropLink.Payment.Repository;

import com.CropLink.Payment.Model.Payment;
import com.CropLink.Payment.Model.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByPaymentId(String paymentId);

    Optional<Payment> findByOrderId(String orderId);

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    List<Payment> findByDealerId(Long dealerId);

    List<Payment> findByFarmerId(Long farmerId);

    List<Payment> findByCropId(Long cropId);

    List<Payment> findByStatus(PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE p.dealerId = :dealerId AND p.status = :status")
    List<Payment> findByDealerIdAndStatus(@Param("dealerId") Long dealerId, @Param("status") PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE p.farmerId = :farmerId AND p.status = :status")
    List<Payment> findByFarmerIdAndStatus(@Param("farmerId") Long farmerId, @Param("status") PaymentStatus status);

    boolean existsByOrderId(String orderId);

    boolean existsByRazorpayOrderId(String razorpayOrderId);
}