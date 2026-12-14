package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.dto.request.DebitCardAssociationRequest;
import com.bootcamp.yanki_service.dto.request.YankiWalletRequest;
import com.bootcamp.yanki_service.exception.custom.BusinessLogicException;
import com.bootcamp.yanki_service.exception.custom.WalletNotFoundException;
import com.bootcamp.yanki_service.mapper.YankiMapper;
import com.bootcamp.yanki_service.model.document.DebitCardSnapshot;
import com.bootcamp.yanki_service.model.enums.DocumentType;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.repository.DebitCardSnapshotRepository;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class YankiWalletServiceImplTest {

    private static final String WALLET_ID = "wallet-1";
    private static final String PHONE = "987654321";
    private static final String CARD_NUMBER = "4000123456789010";
    private static final String MAIN_ACCOUNT_ID = "account-1";
    private static final BigDecimal BALANCE = new BigDecimal("45.00");

    @Mock
    private WalletStore walletStore;

    @Mock
    private DebitCardSnapshotRepository debitCardSnapshotRepository;

    @Spy
    private YankiMapper yankiMapper = Mappers.getMapper(YankiMapper.class);

    @InjectMocks
    private YankiWalletServiceImpl yankiWalletService;

    @Captor
    private ArgumentCaptor<YankiWallet> walletCaptor;

    @Test
    void create_whenPhoneIsNotRegistered_savesWalletWithZeroBalance() {
        when(walletStore.existsByPhoneNumber(PHONE)).thenReturn(Single.just(false));
        when(walletStore.save(any(YankiWallet.class))).thenAnswer(invocation -> {
            YankiWallet wallet = invocation.getArgument(0);
            wallet.setId(WALLET_ID);
            return Single.just(wallet);
        });

        yankiWalletService.create(walletRequest())
                .test()
                .assertNoErrors()
                .assertValue(response -> WALLET_ID.equals(response.id())
                        && PHONE.equals(response.phoneNumber())
                        && BigDecimal.ZERO.compareTo(response.balance()) == 0
                        && response.debitCardNumber() == null);

        verify(walletStore).save(walletCaptor.capture());
        YankiWallet saved = walletCaptor.getValue();
        assertThat(saved.getDocumentType()).isEqualTo(DocumentType.DNI);
        assertThat(saved.getDocumentNumber()).isEqualTo("12345678");
        assertThat(saved.getPhoneNumber()).isEqualTo(PHONE);
        assertThat(saved.getImei()).isEqualTo("356938035643809");
        assertThat(saved.getEmail()).isEqualTo("user@mail.com");
        assertThat(saved.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(saved.hasDebitCard()).isFalse();
    }

    @Test
    void create_whenPhoneIsAlreadyRegistered_failsWithBusinessError() {
        when(walletStore.existsByPhoneNumber(PHONE)).thenReturn(Single.just(true));

        yankiWalletService.create(walletRequest())
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "Phone number already registered".equals(error.getMessage()));

        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    @Test
    void findByPhoneNumber_whenWalletExists_returnsWallet() {
        when(walletStore.findByPhoneNumber(PHONE)).thenReturn(Single.just(wallet()));

        yankiWalletService.findByPhoneNumber(PHONE)
                .test()
                .assertValue(response -> WALLET_ID.equals(response.id())
                        && PHONE.equals(response.phoneNumber())
                        && BALANCE.equals(response.balance()));
    }

    @Test
    void findByPhoneNumber_whenWalletDoesNotExist_failsWithNotFound() {
        when(walletStore.findByPhoneNumber(PHONE)).thenReturn(Single.error(new WalletNotFoundException(PHONE)));

        yankiWalletService.findByPhoneNumber(PHONE)
                .test()
                .assertError(WalletNotFoundException.class);
    }

    @Test
    void associateDebitCard_whenCardSnapshotExists_linksCardAndMainAccount() {
        when(walletStore.findFromDatabase(PHONE)).thenReturn(Single.just(wallet()));
        when(debitCardSnapshotRepository.findById(CARD_NUMBER)).thenReturn(Maybe.just(cardSnapshot()));
        when(walletStore.save(any(YankiWallet.class))).thenAnswer(invocation -> Single.just(invocation.getArgument(0)));

        yankiWalletService.associateDebitCard(PHONE, new DebitCardAssociationRequest(CARD_NUMBER))
                .test()
                .assertNoErrors()
                .assertValue(response -> CARD_NUMBER.equals(response.debitCardNumber())
                        && MAIN_ACCOUNT_ID.equals(response.mainAccountId()));

        verify(walletStore).save(walletCaptor.capture());
        YankiWallet saved = walletCaptor.getValue();
        assertThat(saved.getId()).isEqualTo(WALLET_ID);
        assertThat(saved.getDebitCardNumber()).isEqualTo(CARD_NUMBER);
        assertThat(saved.getMainAccountId()).isEqualTo(MAIN_ACCOUNT_ID);
        assertThat(saved.getBalance()).isEqualByComparingTo(BALANCE);
        assertThat(saved.hasDebitCard()).isTrue();
    }

    @Test
    void associateDebitCard_whenCardSnapshotDoesNotExist_failsWithBusinessError() {
        when(walletStore.findFromDatabase(PHONE)).thenReturn(Single.just(wallet()));
        when(debitCardSnapshotRepository.findById(CARD_NUMBER)).thenReturn(Maybe.empty());

        yankiWalletService.associateDebitCard(PHONE, new DebitCardAssociationRequest(CARD_NUMBER))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> ("Debit card not found: " + CARD_NUMBER).equals(error.getMessage()));

        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    @Test
    void associateDebitCard_whenWalletDoesNotExist_failsWithNotFound() {
        when(walletStore.findFromDatabase(PHONE)).thenReturn(Single.error(new WalletNotFoundException(PHONE)));
        when(debitCardSnapshotRepository.findById(CARD_NUMBER)).thenReturn(Maybe.just(cardSnapshot()));

        yankiWalletService.associateDebitCard(PHONE, new DebitCardAssociationRequest(CARD_NUMBER))
                .test()
                .assertError(WalletNotFoundException.class);

        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    private static YankiWalletRequest walletRequest() {
        return new YankiWalletRequest(DocumentType.DNI, "12345678", PHONE, "356938035643809", "user@mail.com");
    }

    private static YankiWallet wallet() {
        return YankiWallet.builder()
                .id(WALLET_ID)
                .documentType(DocumentType.DNI)
                .documentNumber("12345678")
                .phoneNumber(PHONE)
                .imei("356938035643809")
                .email("user@mail.com")
                .balance(BALANCE)
                .build();
    }

    private static DebitCardSnapshot cardSnapshot() {
        return DebitCardSnapshot.builder()
                .cardNumber(CARD_NUMBER)
                .debitCardId("card-1")
                .mainAccountId(MAIN_ACCOUNT_ID)
                .build();
    }
}
