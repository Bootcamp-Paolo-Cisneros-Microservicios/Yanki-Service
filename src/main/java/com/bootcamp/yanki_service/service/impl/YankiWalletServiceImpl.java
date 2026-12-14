package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.dto.request.DebitCardAssociationRequest;
import com.bootcamp.yanki_service.dto.request.YankiWalletRequest;
import com.bootcamp.yanki_service.dto.response.YankiWalletResponse;
import com.bootcamp.yanki_service.exception.custom.BusinessLogicException;
import com.bootcamp.yanki_service.mapper.YankiMapper;
import com.bootcamp.yanki_service.model.document.DebitCardSnapshot;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.repository.DebitCardSnapshotRepository;
import com.bootcamp.yanki_service.service.interfaces.YankiWalletService;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class YankiWalletServiceImpl implements YankiWalletService {

    private final WalletStore walletStore;
    private final DebitCardSnapshotRepository debitCardSnapshotRepository;
    private final YankiMapper yankiMapper;

    @Override
    public Single<YankiWalletResponse> create(YankiWalletRequest walletRequest) {
        log.info("Creating Yanki wallet for phone number {}", walletRequest.phoneNumber());
        return walletStore.existsByPhoneNumber(walletRequest.phoneNumber())
                .flatMap(exists -> {
                    if (Boolean.TRUE.equals(exists)) {
                        return Single.error(new BusinessLogicException("Phone number already registered"));
                    }
                    YankiWallet wallet = yankiMapper.toWallet(walletRequest);
                    wallet.setBalance(BigDecimal.ZERO);
                    return walletStore.save(wallet);
                })
                .map(yankiMapper::toWalletResponse);
    }

    @Override
    public Single<YankiWalletResponse> findByPhoneNumber(String phoneNumber) {
        log.debug("Finding Yanki wallet {}", phoneNumber);
        return walletStore.findByPhoneNumber(phoneNumber)
                .map(yankiMapper::toWalletResponse);
    }

    @Override
    public Single<YankiWalletResponse> associateDebitCard(String phoneNumber,
                                                          DebitCardAssociationRequest associationRequest) {
        log.info("Associating debit card to Yanki wallet {}", phoneNumber);
        return Single.zip(
                        walletStore.findFromDatabase(phoneNumber),
                        findDebitCard(associationRequest.cardNumber()),
                        (wallet, debitCard) -> {
                            wallet.setDebitCardNumber(debitCard.getCardNumber());
                            wallet.setMainAccountId(debitCard.getMainAccountId());
                            return wallet;
                        })
                .flatMap(walletStore::save)
                .map(yankiMapper::toWalletResponse);
    }

    private Single<DebitCardSnapshot> findDebitCard(String cardNumber) {
        return debitCardSnapshotRepository.findById(cardNumber)
                .switchIfEmpty(Single.error(new BusinessLogicException("Debit card not found: " + cardNumber)));
    }
}
