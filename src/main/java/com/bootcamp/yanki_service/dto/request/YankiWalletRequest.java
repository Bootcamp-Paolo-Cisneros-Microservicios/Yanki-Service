package com.bootcamp.yanki_service.dto.request;

import com.bootcamp.yanki_service.model.enums.DocumentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record YankiWalletRequest(
        @NotNull DocumentType documentType,
        @NotBlank String documentNumber,
        @NotBlank @Pattern(regexp = YankiWalletRequest.PHONE_PATTERN,
                message = "must have 9 digits and start with 9") String phoneNumber,
        @NotBlank @Pattern(regexp = "^\\d{15}$", message = "must have 15 digits") String imei,
        @NotBlank @Email String email
) {
    public static final String PHONE_PATTERN = "^9\\d{8}$";
}
