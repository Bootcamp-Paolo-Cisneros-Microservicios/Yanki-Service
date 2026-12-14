package com.bootcamp.yanki_service.event.listener;

import com.bootcamp.yanki_service.config.KafkaTopicConfig;
import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.yanki_service.service.interfaces.YankiPaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccountMovementResultListener {

    private final YankiPaymentService yankiPaymentService;

    @KafkaListener(topics = KafkaTopicConfig.ACCOUNT_MOVEMENT_RESULT_TOPIC)
    public void onMovementResult(AccountMovementResultEvent event) {
        if (!AccountMovementRequestedEvent.ORIGIN_YANKI.equals(event.origin())) {
            log.debug("Ignoring movement result {} from origin {}", event.requestId(), event.origin());
            return;
        }
        log.info("Received AccountMovementResultEvent {} {} (success={})",
                event.requestId(), event.type(), event.success());
        yankiPaymentService.applyMovementResult(event).blockingAwait();
    }
}
