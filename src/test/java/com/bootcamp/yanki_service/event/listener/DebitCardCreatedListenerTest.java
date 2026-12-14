package com.bootcamp.yanki_service.event.listener;

import com.bootcamp.yanki_service.event.dto.DebitCardCreatedEvent;
import com.bootcamp.yanki_service.model.document.DebitCardSnapshot;
import com.bootcamp.yanki_service.repository.DebitCardSnapshotRepository;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebitCardCreatedListenerTest {

    private static final String CARD_NUMBER = "4000123456789010";

    @Mock
    private DebitCardSnapshotRepository debitCardSnapshotRepository;

    @InjectMocks
    private DebitCardCreatedListener debitCardCreatedListener;

    @Captor
    private ArgumentCaptor<DebitCardSnapshot> snapshotCaptor;

    @Test
    void onDebitCardCreated_savesSnapshotKeyedByCardNumber() {
        when(debitCardSnapshotRepository.save(any(DebitCardSnapshot.class)))
                .thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

        debitCardCreatedListener.onDebitCardCreated(debitCardCreated());

        verify(debitCardSnapshotRepository).save(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue()).isEqualTo(DebitCardSnapshot.builder()
                .cardNumber(CARD_NUMBER)
                .debitCardId("card-1")
                .mainAccountId("account-1")
                .build());
    }

    @Test
    void onDebitCardCreated_whenSaveFails_throwsSoTheEventCanBeRetried() {
        when(debitCardSnapshotRepository.save(any(DebitCardSnapshot.class)))
                .thenReturn(Single.error(new IllegalStateException("MongoDB unavailable")));

        assertThatThrownBy(() -> debitCardCreatedListener.onDebitCardCreated(debitCardCreated()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("MongoDB unavailable");
    }

    private static DebitCardCreatedEvent debitCardCreated() {
        return new DebitCardCreatedEvent("card-1", CARD_NUMBER, "customer-1", "account-1");
    }
}
