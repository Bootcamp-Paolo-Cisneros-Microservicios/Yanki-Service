package com.bootcamp.yanki_service.mapper;

import com.bootcamp.yanki_service.dto.response.YankiPaymentResponse;
import com.bootcamp.yanki_service.dto.request.YankiWalletRequest;
import com.bootcamp.yanki_service.dto.response.YankiWalletResponse;
import com.bootcamp.yanki_service.model.document.YankiPayment;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface YankiMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "balance", ignore = true)
    @Mapping(target = "debitCardNumber", ignore = true)
    @Mapping(target = "mainAccountId", ignore = true)
    YankiWallet toWallet(YankiWalletRequest walletRequest);

    YankiWalletResponse toWalletResponse(YankiWallet wallet);

    YankiPaymentResponse toPaymentResponse(YankiPayment payment);
}
