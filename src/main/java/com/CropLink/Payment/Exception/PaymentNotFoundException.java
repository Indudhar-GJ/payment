package com.CropLink.Payment.Exception;

public class PaymentNotFoundException extends PaymentException {

    public PaymentNotFoundException(String paymentId) {
        super(ErrorCode.PAYMENT_NOT_FOUND, "Payment not found with ID: " + paymentId);
    }

    public PaymentNotFoundException(Long id) {
        super(ErrorCode.PAYMENT_NOT_FOUND, "Payment not found with ID: " + id);
    }
}