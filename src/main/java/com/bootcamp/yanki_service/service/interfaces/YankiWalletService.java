package com.bootcamp.yanki_service.service.interfaces;

import com.bootcamp.yanki_service.dto.request.DebitCardAssociationRequest;
import com.bootcamp.yanki_service.dto.request.YankiWalletRequest;
import com.bootcamp.yanki_service.dto.response.YankiWalletResponse;
import io.reactivex.rxjava3.core.Single;

public interface YankiWalletService {

    Single<YankiWalletResponse> create(YankiWalletRequest walletRequest);

    Single<YankiWalletResponse> findByPhoneNumber(String phoneNumber);

    Single<YankiWalletResponse> associateDebitCard(String phoneNumber, DebitCardAssociationRequest associationRequest);
}
