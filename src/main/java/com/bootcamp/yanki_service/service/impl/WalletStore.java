package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.cache.WalletCache;
import com.bootcamp.yanki_service.exception.custom.WalletNotFoundException;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.repository.YankiWalletRepository;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WalletStore {

    private final YankiWalletRepository yankiWalletRepository;
    private final WalletCache walletCache;

    public Single<YankiWallet> findByPhoneNumber(String phoneNumber) {
        return walletCache.get(phoneNumber)
                .switchIfEmpty(Single.defer(() -> findFromDatabaseAndCache(phoneNumber)));
    }

    public Single<YankiWallet> findFromDatabase(String phoneNumber) {
        return yankiWalletRepository.findByPhoneNumber(phoneNumber)
                .switchIfEmpty(Single.error(new WalletNotFoundException(phoneNumber)));
    }

    public Single<Boolean> existsByPhoneNumber(String phoneNumber) {
        return yankiWalletRepository.existsByPhoneNumber(phoneNumber);
    }

    public Single<YankiWallet> save(YankiWallet wallet) {
        return yankiWalletRepository.save(wallet)
                .flatMap(saved -> walletCache.evict(saved.getPhoneNumber()).andThen(Single.just(saved)));
    }

    private Single<YankiWallet> findFromDatabaseAndCache(String phoneNumber) {
        return findFromDatabase(phoneNumber)
                .flatMap(wallet -> walletCache.put(wallet).andThen(Single.just(wallet)));
    }
}
