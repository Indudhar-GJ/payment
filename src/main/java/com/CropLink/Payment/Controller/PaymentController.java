package com.CropLink.Payment.Controller;

import com.CropLink.Payment.Dto.PaymentCallbackDTO;
import com.CropLink.Payment.Dto.PaymentRequestDTO;
import com.CropLink.Payment.Dto.PaymentResponseDTO;
import com.CropLink.Payment.Model.PaymentStatus;
import com.CropLink.Payment.Service.PaymentService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private static final Logger logger = LoggerFactory.getLogger(PaymentController.class);

    @Autowired
    private PaymentService paymentService;

    @PostMapping("/create")
    public ResponseEntity<PaymentResponseDTO> createPayment(@Valid @RequestBody PaymentRequestDTO paymentRequest) {
        logger.info("Received request to create payment for dealer: {}, farmer: {}",
                paymentRequest.getDealerId(), paymentRequest.getFarmerId());

        PaymentResponseDTO response = paymentService.createPayment(paymentRequest);

        logger.info("Payment created successfully with ID: {}", response.getPaymentId());
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/verify/{orderId}")
    public ResponseEntity<PaymentResponseDTO> verifyPayment(
            @PathVariable String orderId,
            @Valid @RequestBody PaymentCallbackDTO callbackDTO) {

        logger.info("Received payment verification request for order: {}", orderId);

        PaymentResponseDTO response = paymentService.verifyPayment(orderId, callbackDTO);

        logger.info("Payment verified successfully for order: {}", orderId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponseDTO> getPaymentById(@PathVariable Long id) {
        logger.debug("Fetching payment by ID: {}", id);

        PaymentResponseDTO response = paymentService.getPaymentById(id);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<PaymentResponseDTO> getPaymentByOrderId(@PathVariable String orderId) {
        logger.debug("Fetching payment by order ID: {}", orderId);

        PaymentResponseDTO response = paymentService.getPaymentByOrderId(orderId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/payment/{paymentId}")
    public ResponseEntity<PaymentResponseDTO> getPaymentByPaymentId(@PathVariable String paymentId) {
        logger.debug("Fetching payment by payment ID: {}", paymentId);

        PaymentResponseDTO response = paymentService.getPaymentByPaymentId(paymentId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/dealer/{dealerId}")
    public ResponseEntity<List<PaymentResponseDTO>> getPaymentsByDealer(@PathVariable Long dealerId) {
        logger.debug("Fetching payments for dealer: {}", dealerId);

        List<PaymentResponseDTO> responses = paymentService.getPaymentsByDealer(dealerId);

        return ResponseEntity.ok(responses);
    }

    @GetMapping("/farmer/{farmerId}")
    public ResponseEntity<List<PaymentResponseDTO>> getPaymentsByFarmer(@PathVariable Long farmerId) {
        logger.debug("Fetching payments for farmer: {}", farmerId);

        List<PaymentResponseDTO> responses = paymentService.getPaymentsByFarmer(farmerId);

        return ResponseEntity.ok(responses);
    }

    @GetMapping("/crop/{cropId}")
    public ResponseEntity<List<PaymentResponseDTO>> getPaymentsByCrop(@PathVariable Long cropId) {
        logger.debug("Fetching payments for crop: {}", cropId);

        List<PaymentResponseDTO> responses = paymentService.getPaymentsByCrop(cropId);

        return ResponseEntity.ok(responses);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<PaymentResponseDTO>> getPaymentsByStatus(@PathVariable PaymentStatus status) {
        logger.debug("Fetching payments with status: {}", status);

        List<PaymentResponseDTO> responses = paymentService.getPaymentsByStatus(status);

        return ResponseEntity.ok(responses);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<PaymentResponseDTO> updatePaymentStatus(
            @PathVariable Long id,
            @RequestParam PaymentStatus status) {

        logger.info("Updating payment status for ID: {} to: {}", id, status);

        PaymentResponseDTO response = paymentService.updatePaymentStatus(id, status);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<PaymentResponseDTO> processRefund(@PathVariable Long id) {
        logger.info("Processing refund for payment ID: {}", id);

        PaymentResponseDTO response = paymentService.processRefund(id);

        logger.info("Refund processed successfully for payment ID: {}", id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Payment service is up and running");
    }
}