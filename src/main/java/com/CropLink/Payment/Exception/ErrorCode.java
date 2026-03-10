package com.CropLink.Payment.Exception;

public enum ErrorCode {
    PAYMENT_NOT_FOUND("PAYMENT-001", "Payment not found"),
    PAYMENT_ALREADY_EXISTS("PAYMENT-002", "Payment already exists"),
    PAYMENT_CREATION_FAILED("PAYMENT-003", "Failed to create payment"),
    PAYMENT_VERIFICATION_FAILED("PAYMENT-004", "Payment verification failed"),
    PAYMENT_PROCESSING_FAILED("PAYMENT-005", "Payment processing failed"),
    INVALID_PAYMENT_STATUS("PAYMENT-006", "Invalid payment status"),
    RAZORPAY_API_ERROR("PAYMENT-007", "Razorpay API error"),
    VALIDATION_ERROR("PAYMENT-008", "Validation error");

    private final String code;
    private final String message;

    ErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}