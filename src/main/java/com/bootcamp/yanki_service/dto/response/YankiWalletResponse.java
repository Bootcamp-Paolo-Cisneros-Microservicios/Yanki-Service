package com.bootcamp.yanki_service.dto.response;

import com.bootcamp.yanki_service.model.enums.DocumentType;

import java.math.BigDecimal;

public record YankiWalletResponse(
        String id,
        DocumentType documentType,
        String documentNumber,
        String phoneNumber,
        String email,
        BigDecimal balance,
        String debitCardNumber,
        String mainAccountId
) {
}
