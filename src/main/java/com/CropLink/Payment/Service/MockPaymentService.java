package com.CropLink.Payment.Service;

import com.CropLink.Payment.Exception.ErrorCode;
import com.CropLink.Payment.Exception.PaymentException;
import com.CropLink.Payment.Exception.PaymentNotFoundException;
import com.CropLink.Payment.Dto.PaymentCallbackDTO;
import com.CropLink.Payment.Dto.PaymentRequestDTO;
import com.CropLink.Payment.Dto.PaymentResponseDTO;
import com.CropLink.Payment.Model.Payment;
import com.CropLink.Payment.Model.PaymentStatus;
import com.CropLink.Payment.Repository.PaymentRepository;
import com.CropLink.Payment.util.PaymentValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(name = "app.payment.mock-mode", havingValue = "true")
@Primary
public class MockPaymentService implements PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(MockPaymentService.class);

    @Autowired
    private PaymentRepository paymentRepository;

    @Override
    @Transactional
    public PaymentResponseDTO createPayment(PaymentRequestDTO paymentRequest) {
        logger.info("MOCK MODE: Creating payment for dealer: {}, farmer: {}, amount: {}",
                paymentRequest.getDealerId(), paymentRequest.getFarmerId(), paymentRequest.getAmount());

        // Validate request
        PaymentValidator.validatePaymentRequest(paymentRequest);

        // Generate mock IDs
        String orderId = generateMockOrderId();
        String paymentId = generateMockPaymentId();
        String razorpayOrderId = "mock_order_" + System.currentTimeMillis();

        // Create payment entity
        Payment payment = new Payment();
        payment.setPaymentId(paymentId);
        payment.setOrderId(orderId);
        payment.setRazorpayOrderId(razorpayOrderId);
        payment.setDealerId(paymentRequest.getDealerId());
        payment.setFarmerId(paymentRequest.getFarmerId());
        payment.setCropId(paymentRequest.getCropId());
        payment.setAmount(paymentRequest.getAmount());
        payment.setCurrency(paymentRequest.getCurrency());
        payment.setDescription(paymentRequest.getDescription());
        payment.setStatus(PaymentStatus.PENDING);
        payment.setCreatedAt(LocalDateTime.now());

        Payment savedPayment = paymentRepository.save(payment);
        logger.info("MOCK MODE: Payment created successfully with ID: {}", savedPayment.getPaymentId());

        return mapToResponseDTO(savedPayment);
    }

    @Override
    @Transactional
    public PaymentResponseDTO verifyPayment(String orderId, PaymentCallbackDTO callbackDTO) {
        logger.info("MOCK MODE: Verifying payment for order: {}", orderId);

        // Find payment
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentNotFoundException("Order ID: " + orderId));

        // Validate payment status
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                    "Payment cannot be verified. Current status: " + payment.getStatus());
        }

        // Mock verification - always succeeds in mock mode
        String mockPaymentId = "mock_payment_" + System.currentTimeMillis();
        String mockSignature = "mock_signature_" + UUID.randomUUID().toString().substring(0, 8);

        // Update payment details
        payment.setRazorpayPaymentId(mockPaymentId);
        payment.setRazorpaySignature(mockSignature);
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setCompletedAt(LocalDateTime.now());

        Payment updatedPayment = paymentRepository.save(payment);
        logger.info("MOCK MODE: Payment verified successfully for order: {}", orderId);

        return mapToResponseDTO(updatedPayment);
    }

    @Override
    public PaymentResponseDTO getPaymentById(Long id) {
        logger.debug("MOCK MODE: Fetching payment by ID: {}", id);
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
        return mapToResponseDTO(payment);
    }

    @Override
    public PaymentResponseDTO getPaymentByOrderId(String orderId) {
        logger.debug("MOCK MODE: Fetching payment by order ID: {}", orderId);
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentNotFoundException("Order ID: " + orderId));
        return mapToResponseDTO(payment);
    }

    @Override
    public PaymentResponseDTO getPaymentByPaymentId(String paymentId) {
        logger.debug("MOCK MODE: Fetching payment by payment ID: {}", paymentId);
        Payment payment = paymentRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment ID: " + paymentId));
        return mapToResponseDTO(payment);
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByDealer(Long dealerId) {
        logger.debug("MOCK MODE: Fetching payments for dealer: {}", dealerId);
        List<Payment> payments = paymentRepository.findByDealerId(dealerId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByFarmer(Long farmerId) {
        logger.debug("MOCK MODE: Fetching payments for farmer: {}", farmerId);
        List<Payment> payments = paymentRepository.findByFarmerId(farmerId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByCrop(Long cropId) {
        logger.debug("MOCK MODE: Fetching payments for crop: {}", cropId);
        List<Payment> payments = paymentRepository.findByCropId(cropId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByStatus(PaymentStatus status) {
        logger.debug("MOCK MODE: Fetching payments with status: {}", status);
        List<Payment> payments = paymentRepository.findByStatus(status);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PaymentResponseDTO updatePaymentStatus(Long id, PaymentStatus status) {
        logger.info("MOCK MODE: Updating payment status for ID: {} to: {}", id, status);

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        PaymentValidator.validateStatusTransition(payment.getStatus(), status);

        payment.setStatus(status);
        if (status == PaymentStatus.COMPLETED && payment.getCompletedAt() == null) {
            payment.setCompletedAt(LocalDateTime.now());
        }

        Payment updatedPayment = paymentRepository.save(payment);
        logger.info("MOCK MODE: Payment status updated successfully for ID: {}", id);

        return mapToResponseDTO(updatedPayment);
    }

    @Override
    @Transactional
    public PaymentResponseDTO processRefund(Long id) {
        logger.info("MOCK MODE: Processing refund for payment ID: {}", id);

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                    "Only completed payments can be refunded. Current status: " + payment.getStatus());
        }

        // Mock refund - always succeeds
        payment.setStatus(PaymentStatus.REFUNDED);
        Payment refundedPayment = paymentRepository.save(payment);

        logger.info("MOCK MODE: Refund processed successfully for payment ID: {}", id);
        return mapToResponseDTO(refundedPayment);
    }

    private PaymentResponseDTO mapToResponseDTO(Payment payment) {
        PaymentResponseDTO dto = new PaymentResponseDTO();
        dto.setId(payment.getId());
        dto.setPaymentId(payment.getPaymentId());
        dto.setOrderId(payment.getOrderId());
        dto.setRazorpayOrderId(payment.getRazorpayOrderId());
        dto.setDealerId(payment.getDealerId());
        dto.setFarmerId(payment.getFarmerId());
        dto.setCropId(payment.getCropId());
        dto.setInvoiceId(payment.getInvoiceId());
        dto.setAmount(payment.getAmount());
        dto.setCurrency(payment.getCurrency());
        dto.setStatus(payment.getStatus());
        dto.setPaymentMethod(payment.getPaymentMethod());
        dto.setDescription(payment.getDescription());
        dto.setCreatedAt(payment.getCreatedAt());
        dto.setCompletedAt(payment.getCompletedAt());
        return dto;
    }

    private String generateMockOrderId() {
        return "MOCK-ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private String generateMockPaymentId() {
        return "MOCK-PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}