package com.CropLink.Payment.util;

import com.CropLink.Payment.Exception.ErrorCode;
import com.CropLink.Payment.Exception.PaymentException;
import com.CropLink.Payment.Dto.PaymentRequestDTO;
import com.CropLink.Payment.Model.PaymentStatus;

import java.math.BigDecimal;

public class PaymentValidator {

    public static void validatePaymentRequest(PaymentRequestDTO request) {
        if (request.getDealerId() == null || request.getDealerId() <= 0) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Invalid dealer ID");
        }

        if (request.getFarmerId() == null || request.getFarmerId() <= 0) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Invalid farmer ID");
        }

        if (request.getCropId() == null || request.getCropId() <= 0) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Invalid crop ID");
        }

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Amount must be greater than zero");
        }

        if (request.getAmount().scale() > 2) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Amount cannot have more than 2 decimal places");
        }

        if (request.getCurrency() == null || request.getCurrency().trim().isEmpty()) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Currency is required");
        }

        if (!request.getCurrency().matches("^[A-Z]{3}$")) {
            throw new PaymentException(ErrorCode.VALIDATION_ERROR, "Currency must be a 3-letter ISO code");
        }
    }

    public static void validateStatusTransition(PaymentStatus currentStatus, PaymentStatus newStatus) {
        if (currentStatus == newStatus) {
            return;
        }

        // Define valid status transitions
        switch (currentStatus) {
            case PENDING:
                if (newStatus != PaymentStatus.PROCESSING &&
                        newStatus != PaymentStatus.CANCELLED &&
                        newStatus != PaymentStatus.FAILED) {
                    throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                            "Cannot transition from PENDING to " + newStatus);
                }
                break;

            case PROCESSING:
                if (newStatus != PaymentStatus.COMPLETED &&
                        newStatus != PaymentStatus.FAILED) {
                    throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                            "Cannot transition from PROCESSING to " + newStatus);
                }
                break;

            case COMPLETED:
                if (newStatus != PaymentStatus.REFUNDED) {
                    throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                            "Completed payments can only be refunded");
                }
                break;

            case FAILED:
            case CANCELLED:
            case REFUNDED:
                throw new PaymentException(ErrorCode.INVALID_PAYMENT_STATUS,
                        "Cannot change status of " + currentStatus + " payments");
        }
    }
}