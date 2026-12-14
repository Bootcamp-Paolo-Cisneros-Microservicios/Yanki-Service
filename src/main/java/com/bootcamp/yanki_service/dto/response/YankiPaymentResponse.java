package com.bootcamp.yanki_service.dto.response;

import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.model.enums.PaymentStep;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record YankiPaymentResponse(
        String id,
        String senderPhone,
        String receiverPhone,
        BigDecimal amount,
        PaymentStatus status,
        PaymentStep step,
        String message,
        LocalDateTime date
) {
}
