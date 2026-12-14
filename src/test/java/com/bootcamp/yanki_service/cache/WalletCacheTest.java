package com.bootcamp.yanki_service.cache;

import com.bootcamp.yanki_service.config.YankiCacheProperties;
import com.bootcamp.yanki_service.model.enums.DocumentType;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletCacheTest {

    private static final String PHONE = "987654321";
    private static final String KEY = "yanki:wallet:" + PHONE;
    private static final Duration TTL = Duration.ofMinutes(10);

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    @Mock
    private ReactiveValueOperations<String, String> valueOperations;

    @Captor
    private ArgumentCaptor<String> jsonCaptor;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private WalletCache walletCache;

    @BeforeEach
    void setUp() {
        walletCache = new WalletCache(redisTemplate, jsonMapper, new YankiCacheProperties(TTL));
    }

    @Test
    void get_whenWalletIsCached_returnsDeserializedWallet() {
        YankiWallet wallet = wallet();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(Mono.just(jsonMapper.writeValueAsString(wallet)));

        walletCache.get(PHONE)
                .test()
                .assertValue(wallet)
                .assertComplete();
    }

    @Test
    void get_whenKeyIsMissing_completesEmpty() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(Mono.empty());

        walletCache.get(PHONE)
                .test()
                .assertNoValues()
                .assertComplete();
    }

    @Test
    void get_whenRedisFails_completesEmptyWithoutError() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(Mono.error(new IllegalStateException("Redis unavailable")));

        walletCache.get(PHONE)
                .test()
                .assertNoValues()
                .assertNoErrors()
                .assertComplete();
    }

    @Test
    void get_whenCachedJsonIsInvalid_completesEmptyWithoutError() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(Mono.just("{not-json"));

        walletCache.get(PHONE)
                .test()
                .assertNoValues()
                .assertNoErrors()
                .assertComplete();
    }

    @Test
    void put_storesWalletAsJsonWithConfiguredTtl() {
        YankiWallet wallet = wallet();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.set(eq(KEY), anyString(), eq(TTL))).thenReturn(Mono.just(true));

        walletCache.put(wallet)
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(valueOperations).set(eq(KEY), jsonCaptor.capture(), eq(TTL));
        assertThat(jsonMapper.readValue(jsonCaptor.getValue(), YankiWallet.class)).isEqualTo(wallet);
    }

    @Test
    void put_whenRedisFails_completesWithoutError() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.set(eq(KEY), anyString(), eq(TTL)))
                .thenReturn(Mono.error(new IllegalStateException("Redis unavailable")));

        walletCache.put(wallet())
                .test()
                .assertComplete()
                .assertNoErrors();
    }

    @Test
    void evict_deletesWalletKey() {
        when(redisTemplate.delete(KEY)).thenReturn(Mono.just(1L));

        walletCache.evict(PHONE)
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(redisTemplate).delete(KEY);
    }

    @Test
    void evict_whenRedisFails_completesWithoutError() {
        when(redisTemplate.delete(KEY)).thenReturn(Mono.error(new IllegalStateException("Redis unavailable")));

        walletCache.evict(PHONE)
                .test()
                .assertComplete()
                .assertNoErrors();
    }

    private static YankiWallet wallet() {
        return YankiWallet.builder()
                .id("wallet-1")
                .documentType(DocumentType.DNI)
                .documentNumber("12345678")
                .phoneNumber(PHONE)
                .imei("356938035643809")
                .email("user@mail.com")
                .balance(new BigDecimal("45.00"))
                .debitCardNumber("4000123456789010")
                .mainAccountId("account-1")
                .build();
    }
}
