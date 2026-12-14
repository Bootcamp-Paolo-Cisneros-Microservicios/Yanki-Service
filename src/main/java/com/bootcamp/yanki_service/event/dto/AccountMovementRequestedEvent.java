package com.bootcamp.yanki_service.event.dto;

import java.math.BigDecimal;
import java.util.List;

public record AccountMovementRequestedEvent(
        String requestId,
        String origin,
        String type,
        List<String> accountIds,
        BigDecimal amount
) {
    public static final String ORIGIN_YANKI = "YANKI";
    public static final String DEBIT = "DEBIT";
    public static final String CREDIT = "CREDIT";
}
