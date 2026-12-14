package com.bootcamp.yanki_service.service.interfaces;

import com.bootcamp.yanki_service.dto.request.YankiPaymentRequest;
import com.bootcamp.yanki_service.dto.response.YankiPaymentResponse;
import com.bootcamp.yanki_service.event.dto.AccountMovementResultEvent;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;

public interface YankiPaymentService {

    Single<YankiPaymentResponse> pay(YankiPaymentRequest paymentRequest);

    Single<YankiPaymentResponse> findById(String id);

    Completable applyMovementResult(AccountMovementResultEvent event);
}
