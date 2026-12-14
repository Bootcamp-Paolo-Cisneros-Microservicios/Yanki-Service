package com.bootcamp.yanki_service.repository;

import com.bootcamp.yanki_service.model.document.YankiWallet;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.springframework.data.repository.reactive.RxJava3CrudRepository;

public interface YankiWalletRepository extends RxJava3CrudRepository<YankiWallet, String> {
    Maybe<YankiWallet> findByPhoneNumber(String phoneNumber);
    Single<Boolean> existsByPhoneNumber(String phoneNumber);
}
