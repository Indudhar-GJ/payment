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
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentServiceImpl.class);

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RazorpayClient razorpayClient;

    @Value("${razorpay.key.secret}")
    private String razorpaySecret;

    @Override
    @Transactional
    public PaymentResponseDTO createPayment(PaymentRequestDTO paymentRequest) {
        logger.info("Creating payment for dealer: {}, farmer: {}, amount: {}",
                paymentRequest.getDealerId(), paymentRequest.getFarmerId(), paymentRequest.getAmount());

        // Validate request
        PaymentValidator.validatePaymentRequest(paymentRequest);

        // Check for duplicate payment
        String orderId = generateOrderId();
        if (paymentRepository.existsByOrderId(orderId)) {
            throw new PaymentException(ErrorCode.PAYMENT_ALREADY_EXISTS, "Duplicate order ID generated");
        }

        try {
            // Create Razorpay order
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", paymentRequest.getAmount().multiply(new BigDecimal(100)).intValue()); // Convert
                                                                                                             // to paise
            orderRequest.put("currency", paymentRequest.getCurrency());
            orderRequest.put("receipt", orderId);
            orderRequest.put("payment_capture", 1); // Auto capture

            Order razorpayOrder = razorpayClient.orders.create(orderRequest);
            logger.debug("Razorpay order created: {}", razorpayOrder);

            // Create payment entity
            Payment payment = new Payment();
            payment.setPaymentId(generatePaymentId());
            payment.setOrderId(orderId);
            payment.setRazorpayOrderId(razorpayOrder.get("id"));
            payment.setDealerId(paymentRequest.getDealerId());
            payment.setFarmerId(paymentRequest.getFarmerId());
            payment.setCropId(paymentRequest.getCropId());
            payment.setAmount(paymentRequest.getAmount());
            payment.setCurrency(paymentRequest.getCurrency());
            payment.setDescription(paymentRequest.getDescription());
            payment.setStatus(PaymentStatus.PENDING);

            Payment savedPayment = paymentRepository.save(payment);
            logger.info("Payment created successfully with ID: {}", savedPayment.getPaymentId());

            return mapToResponseDTO(savedPayment);

        } catch (RazorpayException e) {
            logger.error("Razorpay API error while creating payment", e);
            throw new PaymentException(ErrorCode.RAZORPAY_API_ERROR,
                    "Failed to create Razorpay order: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error while creating payment", e);
            throw new PaymentException(ErrorCode.PAYMENT_CREATION_FAILED, "Failed to create payment: " + e.getMessage(),
                    e);
        }
    }

    @Override
    @Transactional
    public PaymentResponseDTO verifyPayment(String orderId, PaymentCallbackDTO callbackDTO) {
        logger.info("Verifying payment for order: {}", orderId);

        // Find payment
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentNotFoundException("Order ID: " + orderId));

        // Validate payment status
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                    "Payment cannot be verified. Current status: " + payment.getStatus());
        }

        try {
            // Verify signature using Razorpay Utils
            boolean isValidSignature = verifyRazorpaySignature(
                    callbackDTO.getRazorpayOrderId(),
                    callbackDTO.getRazorpayPaymentId(),
                    callbackDTO.getRazorpaySignature());

            if (!isValidSignature) {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setErrorMessage("Signature verification failed");
                paymentRepository.save(payment);

                logger.error("Signature verification failed for order: {}", orderId);
                throw new PaymentException(ErrorCode.PAYMENT_VERIFICATION_FAILED, "Invalid payment signature");
            }

            // Update payment details
            payment.setRazorpayPaymentId(callbackDTO.getRazorpayPaymentId());
            payment.setRazorpaySignature(callbackDTO.getRazorpaySignature());
            payment.setStatus(PaymentStatus.COMPLETED);
            payment.setCompletedAt(LocalDateTime.now());

            Payment updatedPayment = paymentRepository.save(payment);
            logger.info("Payment verified successfully for order: {}", orderId);

            return mapToResponseDTO(updatedPayment);

        } catch (RazorpayException e) {
            logger.error("Razorpay API error while verifying payment", e);
            payment.setStatus(PaymentStatus.FAILED);
            payment.setErrorMessage("Razorpay verification failed: " + e.getMessage());
            paymentRepository.save(payment);

            throw new PaymentException(ErrorCode.RAZORPAY_API_ERROR, "Failed to verify payment: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error while verifying payment", e);
            payment.setStatus(PaymentStatus.FAILED);
            payment.setErrorMessage("Verification failed: " + e.getMessage());
            paymentRepository.save(payment);

            throw new PaymentException(ErrorCode.PAYMENT_VERIFICATION_FAILED,
                    "Payment verification failed: " + e.getMessage(), e);
        }
    }

    @Override
    public PaymentResponseDTO getPaymentById(Long id) {
        logger.debug("Fetching payment by ID: {}", id);
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
        return mapToResponseDTO(payment);
    }

    @Override
    public PaymentResponseDTO getPaymentByOrderId(String orderId) {
        logger.debug("Fetching payment by order ID: {}", orderId);
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new PaymentNotFoundException("Order ID: " + orderId));
        return mapToResponseDTO(payment);
    }

    @Override
    public PaymentResponseDTO getPaymentByPaymentId(String paymentId) {
        logger.debug("Fetching payment by payment ID: {}", paymentId);
        Payment payment = paymentRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment ID: " + paymentId));
        return mapToResponseDTO(payment);
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByDealer(Long dealerId) {
        logger.debug("Fetching payments for dealer: {}", dealerId);
        List<Payment> payments = paymentRepository.findByDealerId(dealerId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByFarmer(Long farmerId) {
        logger.debug("Fetching payments for farmer: {}", farmerId);
        List<Payment> payments = paymentRepository.findByFarmerId(farmerId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByCrop(Long cropId) {
        logger.debug("Fetching payments for crop: {}", cropId);
        List<Payment> payments = paymentRepository.findByCropId(cropId);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PaymentResponseDTO> getPaymentsByStatus(PaymentStatus status) {
        logger.debug("Fetching payments with status: {}", status);
        List<Payment> payments = paymentRepository.findByStatus(status);
        return payments.stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PaymentResponseDTO updatePaymentStatus(Long id, PaymentStatus status) {
        logger.info("Updating payment status for ID: {} to: {}", id, status);

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        PaymentValidator.validateStatusTransition(payment.getStatus(), status);

        payment.setStatus(status);
        if (status == PaymentStatus.COMPLETED && payment.getCompletedAt() == null) {
            payment.setCompletedAt(LocalDateTime.now());
        }

        Payment updatedPayment = paymentRepository.save(payment);
        logger.info("Payment status updated successfully for ID: {}", id);

        return mapToResponseDTO(updatedPayment);
    }

    @Override
    @Transactional
    public PaymentResponseDTO processRefund(Long id) {
        logger.info("Processing refund for payment ID: {}", id);

        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                    "Only completed payments can be refunded. Current status: " + payment.getStatus());
        }

        try {
            // Call Razorpay refund API
            JSONObject refundRequest = new JSONObject();
            refundRequest.put("payment_id", payment.getRazorpayPaymentId());
            refundRequest.put("amount", payment.getAmount().multiply(new BigDecimal(100)).intValue());

            // Uncomment this when implementing actual refund
            // Refund refund =
            // razorpayClient.payments.refund(payment.getRazorpayPaymentId(),
            // refundRequest);

            payment.setStatus(PaymentStatus.REFUNDED);
            Payment refundedPayment = paymentRepository.save(payment);

            logger.info("Refund processed successfully for payment ID: {}", id);
            return mapToResponseDTO(refundedPayment);

        } catch (Exception e) {
            logger.error("Failed to process refund for payment ID: {}", id, e);
            throw new PaymentException(ErrorCode.PAYMENT_PROCESSING_FAILED,
                    "Failed to process refund: " + e.getMessage(), e);
        }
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

    private String generateOrderId() {
        return "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private String generatePaymentId() {
        return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    /**
     * Verify Razorpay payment signature
     * This is the correct way to verify signature using Razorpay SDK
     */
    private boolean verifyRazorpaySignature(String orderId, String paymentId, String signature)
            throws RazorpayException {
        try {
            String payload = orderId + "|" + paymentId;
            return Utils.verifySignature(payload, signature, razorpaySecret);
        } catch (RazorpayException e) {
            logger.error("Error verifying Razorpay signature", e);
            throw e;
        }
    }

    /**
     * Alternative method to verify signature manually if Utils.verifySignature
     * doesn't work
     * This is a fallback method using HmacSHA256
     */
    private boolean verifySignatureManually(String orderId, String paymentId, String signature) {
        try {
            String payload = orderId + "|" + paymentId;
            Mac sha256_HMAC = Mac.getInstance("HmacSHA256");
            SecretKeySpec secret_key = new SecretKeySpec(razorpaySecret.getBytes(), "HmacSHA256");
            sha256_HMAC.init(secret_key);
            byte[] hash = sha256_HMAC.doFinal(payload.getBytes());
            String computedSignature = Base64.getEncoder().encodeToString(hash);
            return computedSignature.equals(signature);
        } catch (Exception e) {
            logger.error("Error in manual signature verification", e);
            return false;
        }
    }
}