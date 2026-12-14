package com.bootcamp.yanki_service.cache;

import com.bootcamp.yanki_service.config.YankiCacheProperties;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class WalletCache {

    private static final String KEY_PREFIX = "yanki:wallet:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;
    private final YankiCacheProperties cacheProperties;

    public Maybe<YankiWallet> get(String phoneNumber) {
        return Maybe.fromPublisher(redisTemplate.opsForValue().get(key(phoneNumber)))
                .map(json -> jsonMapper.readValue(json, YankiWallet.class))
                .doOnSuccess(wallet -> log.debug("Wallet {} read from cache", phoneNumber))
                .doOnError(error -> log.warn("Could not read wallet {} from cache: {}",
                        phoneNumber, error.getMessage()))
                .onErrorComplete();
    }

    public Completable put(YankiWallet wallet) {
        return Completable.defer(() -> {
                    String json = jsonMapper.writeValueAsString(wallet);
                    return Completable.fromPublisher(redisTemplate.opsForValue()
                            .set(key(wallet.getPhoneNumber()), json, cacheProperties.walletTtl()));
                })
                .doOnError(error -> log.warn("Could not cache wallet {}: {}",
                        wallet.getPhoneNumber(), error.getMessage()))
                .onErrorComplete();
    }

    public Completable evict(String phoneNumber) {
        return Completable.fromPublisher(redisTemplate.delete(key(phoneNumber)))
                .doOnError(error -> log.warn("Could not evict wallet {} from cache: {}",
                        phoneNumber, error.getMessage()))
                .onErrorComplete();
    }

    private String key(String phoneNumber) {
        return KEY_PREFIX + phoneNumber;
    }
}
