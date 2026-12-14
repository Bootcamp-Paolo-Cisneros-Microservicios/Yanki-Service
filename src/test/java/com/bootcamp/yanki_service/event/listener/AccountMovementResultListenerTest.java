package com.bootcamp.yanki_service.event.listener;

import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.yanki_service.service.interfaces.YankiPaymentService;
import io.reactivex.rxjava3.core.Completable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountMovementResultListenerTest {

    @Mock
    private YankiPaymentService yankiPaymentService;

    @InjectMocks
    private AccountMovementResultListener accountMovementResultListener;

    @Test
    void onMovementResult_whenOriginIsYanki_appliesResult() {
        AccountMovementResultEvent event = result(AccountMovementRequestedEvent.ORIGIN_YANKI);
        AtomicBoolean applied = new AtomicBoolean(false);
        when(yankiPaymentService.applyMovementResult(event))
                .thenReturn(Completable.fromAction(() -> applied.set(true)));

        accountMovementResultListener.onMovementResult(event);

        verify(yankiPaymentService).applyMovementResult(event);
        assertThat(applied).isTrue();
    }

    @Test
    void onMovementResult_whenOriginIsNotYanki_ignoresResult() {
        accountMovementResultListener.onMovementResult(result("DEBIT_CARD"));

        verifyNoInteractions(yankiPaymentService);
    }

    private static AccountMovementResultEvent result(String origin) {
        return new AccountMovementResultEvent("payment-1", origin, AccountMovementRequestedEvent.DEBIT, true,
                "account-1", "Movement applied");
    }
}
