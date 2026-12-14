package com.bootcamp.yanki_service.event.publisher;

import com.bootcamp.yanki_service.config.KafkaTopicConfig;
import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.model.document.YankiPayment;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class YankiEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public Completable publishMovementRequested(YankiPayment payment, String type, String accountId) {
        AccountMovementRequestedEvent event = new AccountMovementRequestedEvent(
                payment.getId(), AccountMovementRequestedEvent.ORIGIN_YANKI, type, List.of(accountId),
                payment.getAmount()
        );
        String topic = KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC;
        return Single.defer(() -> Single.fromCompletionStage(kafkaTemplate.send(topic, payment.getId(), event)))
                .observeOn(Schedulers.io())
                .doOnSuccess(result -> log.info("Published {} command for payment {}", type, payment.getId()))
                .doOnError(error -> log.error("Could not publish {} command for payment {}",
                        type, payment.getId(), error))
                .ignoreElement();
    }
}
