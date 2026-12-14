package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.cache.WalletCache;
import com.bootcamp.yanki_service.exception.custom.WalletNotFoundException;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.repository.YankiWalletRepository;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletStoreTest {

    private static final String PHONE = "987654321";

    @Mock
    private YankiWalletRepository yankiWalletRepository;

    @Mock
    private WalletCache walletCache;

    @InjectMocks
    private WalletStore walletStore;

    @Test
    void findByPhoneNumber_whenWalletIsCached_returnsCachedWalletWithoutReadingMongo() {
        YankiWallet cached = wallet();
        when(walletCache.get(PHONE)).thenReturn(Maybe.just(cached));

        walletStore.findByPhoneNumber(PHONE)
                .test()
                .assertValue(cached);

        verifyNoInteractions(yankiWalletRepository);
        verify(walletCache, never()).put(any(YankiWallet.class));
    }

    @Test
    void findByPhoneNumber_whenCacheMisses_readsMongoAndCachesWallet() {
        YankiWallet stored = wallet();
        when(walletCache.get(PHONE)).thenReturn(Maybe.empty());
        when(yankiWalletRepository.findByPhoneNumber(PHONE)).thenReturn(Maybe.just(stored));
        when(walletCache.put(stored)).thenReturn(Completable.complete());

        walletStore.findByPhoneNumber(PHONE)
                .test()
                .assertValue(stored);

        verify(walletCache).put(stored);
    }

    @Test
    void findByPhoneNumber_whenWalletDoesNotExist_failsWithNotFound() {
        when(walletCache.get(PHONE)).thenReturn(Maybe.empty());
        when(yankiWalletRepository.findByPhoneNumber(PHONE)).thenReturn(Maybe.empty());

        walletStore.findByPhoneNumber(PHONE)
                .test()
                .assertError(WalletNotFoundException.class)
                .assertError(error -> ("Yanki wallet not found with phone number: " + PHONE)
                        .equals(error.getMessage()));

        verify(walletCache, never()).put(any(YankiWallet.class));
    }

    @Test
    void findFromDatabase_whenWalletExists_readsMongoAndNeverTheCache() {
        YankiWallet stored = wallet();
        when(yankiWalletRepository.findByPhoneNumber(PHONE)).thenReturn(Maybe.just(stored));

        walletStore.findFromDatabase(PHONE)
                .test()
                .assertValue(stored);

        verifyNoInteractions(walletCache);
    }

    @Test
    void findFromDatabase_whenWalletDoesNotExist_failsWithNotFound() {
        when(yankiWalletRepository.findByPhoneNumber(PHONE)).thenReturn(Maybe.empty());

        walletStore.findFromDatabase(PHONE)
                .test()
                .assertError(WalletNotFoundException.class);

        verifyNoInteractions(walletCache);
    }

    @Test
    void existsByPhoneNumber_delegatesToRepository() {
        when(yankiWalletRepository.existsByPhoneNumber(PHONE)).thenReturn(Single.just(true));

        walletStore.existsByPhoneNumber(PHONE)
                .test()
                .assertValue(true);

        verifyNoInteractions(walletCache);
    }

    @Test
    void save_savesWalletAndThenEvictsCachedCopy() {
        YankiWallet wallet = wallet();
        when(yankiWalletRepository.save(wallet)).thenReturn(Single.just(wallet));
        when(walletCache.evict(PHONE)).thenReturn(Completable.complete());

        walletStore.save(wallet)
                .test()
                .assertValue(wallet);

        InOrder inOrder = inOrder(yankiWalletRepository, walletCache);
        inOrder.verify(yankiWalletRepository).save(wallet);
        inOrder.verify(walletCache).evict(PHONE);
    }

    private static YankiWallet wallet() {
        return YankiWallet.builder()
                .id("wallet-1")
                .phoneNumber(PHONE)
                .balance(new BigDecimal("45.00"))
                .build();
    }
}
