package com.bootcamp.yanki_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DebitCardAssociationRequest(
        @NotBlank @Pattern(regexp = "^\\d{16}$", message = "must have 16 digits") String cardNumber
) {
}
