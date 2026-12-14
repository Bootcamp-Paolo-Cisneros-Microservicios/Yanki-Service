package com.bootcamp.yanki_service.event.listener;

import com.bootcamp.yanki_service.config.KafkaTopicConfig;
import com.bootcamp.yanki_service.event.dto.DebitCardCreatedEvent;
import com.bootcamp.yanki_service.model.document.DebitCardSnapshot;
import com.bootcamp.yanki_service.repository.DebitCardSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DebitCardCreatedListener {

    private final DebitCardSnapshotRepository debitCardSnapshotRepository;

    @KafkaListener(topics = KafkaTopicConfig.DEBIT_CARD_CREATED_TOPIC)
    public void onDebitCardCreated(DebitCardCreatedEvent event) {
        log.info("Received DebitCardCreatedEvent for debit card {}", event.debitCardId());
        DebitCardSnapshot snapshot = DebitCardSnapshot.builder()
                .cardNumber(event.cardNumber())
                .debitCardId(event.debitCardId())
                .mainAccountId(event.mainAccountId())
                .build();
        debitCardSnapshotRepository.save(snapshot)
                .ignoreElement()
                .blockingAwait();
    }
}
