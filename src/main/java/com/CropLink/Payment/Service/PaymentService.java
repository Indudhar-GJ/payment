package com.CropLink.Payment.Service;

import com.CropLink.Payment.Dto.PaymentCallbackDTO;
import com.CropLink.Payment.Dto.PaymentRequestDTO;
import com.CropLink.Payment.Dto.PaymentResponseDTO;
import com.CropLink.Payment.Model.PaymentStatus;

import java.util.List;

public interface PaymentService {

    PaymentResponseDTO createPayment(PaymentRequestDTO paymentRequest);

    PaymentResponseDTO verifyPayment(String orderId, PaymentCallbackDTO callbackDTO);

    PaymentResponseDTO getPaymentById(Long id);

    PaymentResponseDTO getPaymentByOrderId(String orderId);

    PaymentResponseDTO getPaymentByPaymentId(String paymentId);

    List<PaymentResponseDTO> getPaymentsByDealer(Long dealerId);

    List<PaymentResponseDTO> getPaymentsByFarmer(Long farmerId);

    List<PaymentResponseDTO> getPaymentsByCrop(Long cropId);

    List<PaymentResponseDTO> getPaymentsByStatus(PaymentStatus status);

    PaymentResponseDTO updatePaymentStatus(Long id, PaymentStatus status);

    PaymentResponseDTO processRefund(Long id);
}