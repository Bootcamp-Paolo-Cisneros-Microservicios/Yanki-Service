package com.bootcamp.yanki_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record YankiPaymentRequest(
        @NotBlank @Pattern(regexp = YankiWalletRequest.PHONE_PATTERN,
                message = "must have 9 digits and start with 9") String senderPhone,
        @NotBlank @Pattern(regexp = YankiWalletRequest.PHONE_PATTERN,
                message = "must have 9 digits and start with 9") String receiverPhone,
        @NotNull @Positive BigDecimal amount
) {
}
