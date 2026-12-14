package com.bootcamp.yanki_service.event.publisher;

import com.bootcamp.yanki_service.config.KafkaTopicConfig;
import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.model.enums.PaymentStep;
import com.bootcamp.yanki_service.model.document.YankiPayment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class YankiEventPublisherTest {

    private static final String PAYMENT_ID = "payment-1";
    private static final String ACCOUNT_ID = "account-receiver";
    private static final BigDecimal AMOUNT = new BigDecimal("30.00");

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private YankiEventPublisher yankiEventPublisher;

    @Captor
    private ArgumentCaptor<Object> eventCaptor;

    @Test
    void publishMovementRequested_whenCommandIsSent_completes() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(PAYMENT_ID), any()))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<>(null, null)));

        yankiEventPublisher.publishMovementRequested(payment(), AccountMovementRequestedEvent.CREDIT, ACCOUNT_ID)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertComplete()
                .assertNoErrors();

        verify(kafkaTemplate).send(
                eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(PAYMENT_ID), eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOfSatisfying(AccountMovementRequestedEvent.class, command -> {
            assertThat(command.requestId()).isEqualTo(PAYMENT_ID);
            assertThat(command.origin()).isEqualTo(AccountMovementRequestedEvent.ORIGIN_YANKI);
            assertThat(command.type()).isEqualTo(AccountMovementRequestedEvent.CREDIT);
            assertThat(command.accountIds()).containsExactly(ACCOUNT_ID);
            assertThat(command.amount()).isEqualByComparingTo(AMOUNT);
        });
    }

    @Test
    void publishMovementRequested_whenSendFails_propagatesError() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(PAYMENT_ID), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka unavailable")));

        yankiEventPublisher.publishMovementRequested(payment(), AccountMovementRequestedEvent.DEBIT, ACCOUNT_ID)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertError(IllegalStateException.class)
                .assertError(error -> "Kafka unavailable".equals(error.getMessage()));
    }

    @Test
    void publishMovementRequested_whenSendThrows_propagatesError() {
        when(kafkaTemplate.send(eq(KafkaTopicConfig.ACCOUNT_MOVEMENT_REQUESTED_TOPIC), eq(PAYMENT_ID), any()))
                .thenThrow(new IllegalStateException("Metadata not available"));

        yankiEventPublisher.publishMovementRequested(payment(), AccountMovementRequestedEvent.DEBIT, ACCOUNT_ID)
                .test()
                .awaitDone(5, TimeUnit.SECONDS)
                .assertError(IllegalStateException.class)
                .assertError(error -> "Metadata not available".equals(error.getMessage()));
    }

    private static YankiPayment payment() {
        return YankiPayment.builder()
                .id(PAYMENT_ID)
                .senderPhone("911111111")
                .receiverPhone("922222222")
                .amount(AMOUNT)
                .status(PaymentStatus.PENDING)
                .step(PaymentStep.CREDIT)
                .date(LocalDateTime.now())
                .build();
    }
}
