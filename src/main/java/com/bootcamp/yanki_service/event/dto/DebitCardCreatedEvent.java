package com.bootcamp.yanki_service.event.dto;

public record DebitCardCreatedEvent(
        String debitCardId,
        String cardNumber,
        String customerId,
        String mainAccountId
) {
}
