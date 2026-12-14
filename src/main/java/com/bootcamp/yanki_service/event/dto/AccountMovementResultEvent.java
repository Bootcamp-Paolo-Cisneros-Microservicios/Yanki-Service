package com.bootcamp.yanki_service.event.dto;

public record AccountMovementResultEvent(
        String requestId,
        String origin,
        String type,
        boolean success,
        String accountId,
        String message
) {
}
