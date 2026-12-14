package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.dto.request.YankiPaymentRequest;
import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.yanki_service.event.publisher.YankiEventPublisher;
import com.bootcamp.yanki_service.exception.custom.BusinessLogicException;
import com.bootcamp.yanki_service.exception.custom.PaymentNotFoundException;
import com.bootcamp.yanki_service.exception.custom.WalletNotFoundException;
import com.bootcamp.yanki_service.mapper.YankiMapper;
import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.model.enums.PaymentStep;
import com.bootcamp.yanki_service.model.document.YankiPayment;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.repository.YankiPaymentRepository;
import io.reactivex.rxjava3.core.Completable;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class YankiPaymentServiceImplTest {

    private static final String PAYMENT_ID = "payment-1";
    private static final String SENDER_PHONE = "911111111";
    private static final String RECEIVER_PHONE = "922222222";
    private static final String SENDER_ACCOUNT_ID = "account-sender";
    private static final String RECEIVER_ACCOUNT_ID = "account-receiver";
    private static final BigDecimal AMOUNT = new BigDecimal("30.00");

    @Mock
    private WalletStore walletStore;

    @Mock
    private YankiPaymentRepository yankiPaymentRepository;

    @Mock
    private YankiEventPublisher yankiEventPublisher;

    @Spy
    private YankiMapper yankiMapper = Mappers.getMapper(YankiMapper.class);

    @InjectMocks
    private YankiPaymentServiceImpl yankiPaymentService;

    @Captor
    private ArgumentCaptor<YankiPayment> paymentCaptor;

    private final List<YankiPayment> savedPayments = new ArrayList<>();
    private final List<YankiWallet> savedWallets = new ArrayList<>();

    @Test
    void pay_whenSenderAndReceiverAreTheSame_failsWithBusinessError() {
        yankiPaymentService.pay(new YankiPaymentRequest(SENDER_PHONE, SENDER_PHONE, AMOUNT))
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "Sender and receiver must be different wallets".equals(error.getMessage()));

        verifyNoInteractions(walletStore, yankiPaymentRepository, yankiEventPublisher);
    }

    @Test
    void pay_whenSenderWalletDoesNotExist_failsWithNotFound() {
        when(walletStore.findFromDatabase(SENDER_PHONE))
                .thenReturn(Single.error(new WalletNotFoundException(SENDER_PHONE)));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.just(walletWithoutCard(RECEIVER_PHONE, "5.00")));

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(WalletNotFoundException.class)
                .assertError(error -> error.getMessage().endsWith(SENDER_PHONE));

        verifyNoInteractions(yankiPaymentRepository, yankiEventPublisher);
    }

    @Test
    void pay_whenReceiverWalletDoesNotExist_failsWithNotFound() {
        when(walletStore.findFromDatabase(SENDER_PHONE))
                .thenReturn(Single.just(walletWithoutCard(SENDER_PHONE, "100.00")));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.error(new WalletNotFoundException(RECEIVER_PHONE)));

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(WalletNotFoundException.class)
                .assertError(error -> error.getMessage().endsWith(RECEIVER_PHONE));

        verify(walletStore, never()).save(any(YankiWallet.class));
        verifyNoInteractions(yankiPaymentRepository, yankiEventPublisher);
    }

    @Test
    void pay_whenSenderHasCard_requestsDebitOfSenderMainAccount() {
        stubWallets(walletWithCard(SENDER_PHONE, SENDER_ACCOUNT_ID), walletWithoutCard(RECEIVER_PHONE, "5.00"));
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.complete());

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertNoErrors()
                .assertValue(response -> PAYMENT_ID.equals(response.id())
                        && response.status() == PaymentStatus.PENDING
                        && response.step() == PaymentStep.DEBIT
                        && AMOUNT.equals(response.amount()));

        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getStep)
                .containsExactly(tuple(PaymentStatus.PENDING, PaymentStep.DEBIT));
        verify(yankiEventPublisher).publishMovementRequested(
                paymentCaptor.capture(), eq(AccountMovementRequestedEvent.DEBIT), eq(SENDER_ACCOUNT_ID));
        assertPublishedPayment(paymentCaptor.getValue());
        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    @Test
    void pay_whenSenderHasCardAndDebitCommandCannotBePublished_marksPaymentFailed() {
        stubWallets(walletWithCard(SENDER_PHONE, SENDER_ACCOUNT_ID), walletWithoutCard(RECEIVER_PHONE, "5.00"));
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.error(new IllegalStateException("Kafka unavailable")));

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(IllegalStateException.class)
                .assertError(error -> "Kafka unavailable".equals(error.getMessage()));

        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(
                        tuple(PaymentStatus.PENDING, PaymentStep.DEBIT, null),
                        tuple(PaymentStatus.FAILED, PaymentStep.DEBIT, "Payment request could not be sent"));
        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    @Test
    void pay_whenSenderHasNoCardAndInsufficientBalance_failsWithBusinessError() {
        YankiWallet sender = walletWithoutCard(SENDER_PHONE, "10.00");
        stubWallets(sender, walletWithoutCard(RECEIVER_PHONE, "5.00"));

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(BusinessLogicException.class)
                .assertError(error -> "Insufficient wallet balance".equals(error.getMessage()));

        assertThat(sender.getBalance()).isEqualByComparingTo("10.00");
        verify(walletStore, never()).save(any(YankiWallet.class));
        verifyNoInteractions(yankiPaymentRepository, yankiEventPublisher);
    }

    @Test
    void pay_whenSenderAndReceiverHaveNoCard_movesWalletBalancesAndCompletesPayment() {
        stubWallets(walletWithoutCard(SENDER_PHONE, "100.00"), walletWithoutCard(RECEIVER_PHONE, "5.00"));
        stubWalletSave();
        stubPaymentSave();

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertNoErrors()
                .assertValue(response -> PAYMENT_ID.equals(response.id())
                        && response.status() == PaymentStatus.COMPLETED
                        && response.step() == PaymentStep.CREDIT
                        && "Payment completed".equals(response.message()));

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(
                        tuple(SENDER_PHONE, new BigDecimal("70.00")),
                        tuple(RECEIVER_PHONE, new BigDecimal("35.00")));
        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getStep)
                .containsExactly(
                        tuple(PaymentStatus.PENDING, PaymentStep.CREDIT),
                        tuple(PaymentStatus.COMPLETED, PaymentStep.CREDIT));
        verifyNoInteractions(yankiEventPublisher);
    }

    @Test
    void pay_whenSenderHasNoCardAndReceiverHasCard_requestsCredit() {
        YankiWallet receiver = walletWithCard(RECEIVER_PHONE, RECEIVER_ACCOUNT_ID);
        stubWallets(walletWithoutCard(SENDER_PHONE, "100.00"), receiver);
        stubWalletSave();
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.complete());

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertNoErrors()
                .assertValue(response -> PAYMENT_ID.equals(response.id())
                        && response.status() == PaymentStatus.PENDING
                        && response.step() == PaymentStep.CREDIT);

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(tuple(SENDER_PHONE, new BigDecimal("70.00")));
        assertThat(receiver.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(yankiEventPublisher).publishMovementRequested(
                paymentCaptor.capture(), eq(AccountMovementRequestedEvent.CREDIT), eq(RECEIVER_ACCOUNT_ID));
        assertPublishedPayment(paymentCaptor.getValue());
        assertThat(paymentCaptor.getValue().getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void pay_whenCreditCommandCannotBePublished_refundsSenderAndPropagatesError() {
        stubWallets(walletWithoutCard(SENDER_PHONE, "100.00"), walletWithCard(RECEIVER_PHONE, RECEIVER_ACCOUNT_ID));
        stubWalletSave();
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.error(new IllegalStateException("Kafka unavailable")));

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(IllegalStateException.class)
                .assertError(error -> "Kafka unavailable".equals(error.getMessage()));

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(
                        tuple(SENDER_PHONE, new BigDecimal("70.00")),
                        tuple(SENDER_PHONE, new BigDecimal("100.00")));
        assertThat(savedPayments).last()
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(PaymentStatus.FAILED, PaymentStep.CREDIT, "Payment request could not be sent");
    }

    @Test
    void pay_whenReceiverWalletCannotBeSaved_marksPaymentFailedRefundsSenderAndPropagatesError() {
        stubWallets(walletWithoutCard(SENDER_PHONE, "100.00"), walletWithoutCard(RECEIVER_PHONE, "5.00"));
        when(walletStore.save(any(YankiWallet.class))).thenAnswer(invocation -> {
            YankiWallet wallet = invocation.getArgument(0);
            if (RECEIVER_PHONE.equals(wallet.getPhoneNumber())) {
                return Single.error(new IllegalStateException("MongoDB unavailable"));
            }
            savedWallets.add(copyOf(wallet));
            return Single.just(wallet);
        });
        stubPaymentSave();

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(IllegalStateException.class)
                .assertError(error -> "MongoDB unavailable".equals(error.getMessage()));

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(
                        tuple(SENDER_PHONE, new BigDecimal("70.00")),
                        tuple(SENDER_PHONE, new BigDecimal("100.00")));
        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getMessage)
                .containsExactly(
                        tuple(PaymentStatus.PENDING, null),
                        tuple(PaymentStatus.FAILED, "Credit failed: receiver wallet could not be updated"));
        verifyNoInteractions(yankiEventPublisher);
    }

    @Test
    void pay_whenReceiverWasCreditedButFinalPaymentSaveFails_doesNotRefundSender() {
        stubWallets(walletWithoutCard(SENDER_PHONE, "100.00"), walletWithoutCard(RECEIVER_PHONE, "5.00"));
        stubWalletSave();
        when(yankiPaymentRepository.save(any(YankiPayment.class))).thenAnswer(invocation -> {
            YankiPayment payment = invocation.getArgument(0);
            if (payment.getStatus() == PaymentStatus.COMPLETED) {
                return Single.error(new IllegalStateException("MongoDB unavailable"));
            }
            payment.setId(PAYMENT_ID);
            savedPayments.add(copyOf(payment));
            return Single.just(payment);
        });

        yankiPaymentService.pay(paymentRequest())
                .test()
                .assertError(IllegalStateException.class);

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(
                        tuple(SENDER_PHONE, new BigDecimal("70.00")),
                        tuple(RECEIVER_PHONE, new BigDecimal("35.00")));
        verifyNoInteractions(yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenPaymentIsUnknown_ignoresResult() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.empty());

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.DEBIT, true, "Debited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository, never()).save(any(YankiPayment.class));
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenPaymentIsNotPending_ignoresResult() {
        YankiPayment payment = payment(PaymentStep.CREDIT);
        payment.setStatus(PaymentStatus.FAILED);
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment));

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.CREDIT, true, "Credited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(yankiPaymentRepository, never()).save(any(YankiPayment.class));
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenResultTypeDoesNotMatchPaymentStep_ignoresResult() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.CREDIT, true, "Credited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository, never()).save(any(YankiPayment.class));
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenDebitFailed_marksPaymentFailedWithResultMessage() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));
        stubPaymentSave();

        yankiPaymentService.applyMovementResult(
                        result(AccountMovementRequestedEvent.DEBIT, false, "Insufficient balance"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository).save(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue())
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(PaymentStatus.FAILED, PaymentStep.DEBIT, "Insufficient balance");
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenDebitSucceededAndReceiverHasNoCard_creditsWalletAndCompletesPayment() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.just(walletWithoutCard(RECEIVER_PHONE, "5.00")));
        stubWalletSave();
        stubPaymentSave();

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.DEBIT, true, "Debited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        assertThat(savedWallets)
                .extracting(YankiWallet::getPhoneNumber, YankiWallet::getBalance)
                .containsExactly(tuple(RECEIVER_PHONE, new BigDecimal("35.00")));
        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(tuple(PaymentStatus.COMPLETED, PaymentStep.CREDIT, "Payment completed"));
        verifyNoInteractions(yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenDebitSucceededAndReceiverHasCard_requestsCredit() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.just(walletWithCard(RECEIVER_PHONE, RECEIVER_ACCOUNT_ID)));
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.complete());

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.DEBIT, true, "Debited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        assertThat(savedPayments)
                .extracting(YankiPayment::getStatus, YankiPayment::getStep)
                .containsExactly(tuple(PaymentStatus.PENDING, PaymentStep.CREDIT));
        verify(yankiEventPublisher).publishMovementRequested(
                paymentCaptor.capture(), eq(AccountMovementRequestedEvent.CREDIT), eq(RECEIVER_ACCOUNT_ID));
        assertPublishedPayment(paymentCaptor.getValue());
        verify(walletStore, never()).save(any(YankiWallet.class));
    }

    @Test
    void applyMovementResult_whenCreditCommandCannotBePublished_marksPaymentFailedWithoutError() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.just(walletWithCard(RECEIVER_PHONE, RECEIVER_ACCOUNT_ID)));
        stubPaymentSave();
        when(yankiEventPublisher.publishMovementRequested(any(YankiPayment.class), anyString(), anyString()))
                .thenReturn(Completable.error(new IllegalStateException("Kafka unavailable")));

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.DEBIT, true, "Debited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        assertThat(savedPayments).last()
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(PaymentStatus.FAILED, PaymentStep.CREDIT, "Payment request could not be sent");
    }

    @Test
    void applyMovementResult_whenReceiverWalletIsMissing_completesWithoutError() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));
        when(walletStore.findFromDatabase(RECEIVER_PHONE))
                .thenReturn(Single.error(new WalletNotFoundException(RECEIVER_PHONE)));

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.DEBIT, true, "Debited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository, never()).save(any(YankiPayment.class));
        verifyNoInteractions(yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenCreditFailed_marksPaymentFailedWithoutCompensation() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.CREDIT)));
        stubPaymentSave();

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.CREDIT, false, "Account blocked"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository).save(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue())
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(PaymentStatus.FAILED, PaymentStep.CREDIT, "Credit failed: Account blocked");
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void applyMovementResult_whenCreditSucceeded_completesPayment() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.CREDIT)));
        stubPaymentSave();

        yankiPaymentService.applyMovementResult(result(AccountMovementRequestedEvent.CREDIT, true, "Credited"))
                .test()
                .assertComplete()
                .assertNoErrors();

        verify(yankiPaymentRepository).save(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue())
                .extracting(YankiPayment::getStatus, YankiPayment::getStep, YankiPayment::getMessage)
                .containsExactly(PaymentStatus.COMPLETED, PaymentStep.CREDIT, "Payment completed");
        verifyNoInteractions(walletStore, yankiEventPublisher);
    }

    @Test
    void findById_whenPaymentExists_returnsPayment() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.just(payment(PaymentStep.DEBIT)));

        yankiPaymentService.findById(PAYMENT_ID)
                .test()
                .assertValue(response -> PAYMENT_ID.equals(response.id())
                        && SENDER_PHONE.equals(response.senderPhone())
                        && RECEIVER_PHONE.equals(response.receiverPhone())
                        && response.status() == PaymentStatus.PENDING);
    }

    @Test
    void findById_whenPaymentDoesNotExist_failsWithNotFound() {
        when(yankiPaymentRepository.findById(PAYMENT_ID)).thenReturn(Maybe.empty());

        yankiPaymentService.findById(PAYMENT_ID)
                .test()
                .assertError(PaymentNotFoundException.class)
                .assertError(error -> ("Payment not found with id: " + PAYMENT_ID).equals(error.getMessage()));
    }

    private void stubWallets(YankiWallet sender, YankiWallet receiver) {
        when(walletStore.findFromDatabase(SENDER_PHONE)).thenReturn(Single.just(sender));
        when(walletStore.findFromDatabase(RECEIVER_PHONE)).thenReturn(Single.just(receiver));
    }

    private void stubWalletSave() {
        when(walletStore.save(any(YankiWallet.class))).thenAnswer(invocation -> {
            YankiWallet wallet = invocation.getArgument(0);
            savedWallets.add(copyOf(wallet));
            return Single.just(wallet);
        });
    }

    private void stubPaymentSave() {
        when(yankiPaymentRepository.save(any(YankiPayment.class))).thenAnswer(invocation -> {
            YankiPayment payment = invocation.getArgument(0);
            if (payment.getId() == null) {
                payment.setId(PAYMENT_ID);
            }
            savedPayments.add(copyOf(payment));
            return Single.just(payment);
        });
    }

    private static void assertPublishedPayment(YankiPayment published) {
        assertThat(published.getId()).isEqualTo(PAYMENT_ID);
        assertThat(published.getAmount()).isEqualByComparingTo(AMOUNT);
        assertThat(published.getSenderPhone()).isEqualTo(SENDER_PHONE);
        assertThat(published.getReceiverPhone()).isEqualTo(RECEIVER_PHONE);
    }

    private static YankiPaymentRequest paymentRequest() {
        return new YankiPaymentRequest(SENDER_PHONE, RECEIVER_PHONE, AMOUNT);
    }

    private static YankiWallet walletWithoutCard(String phone, String balance) {
        return YankiWallet.builder()
                .id("wallet-" + phone)
                .phoneNumber(phone)
                .balance(new BigDecimal(balance))
                .build();
    }

    private static YankiWallet walletWithCard(String phone, String mainAccountId) {
        return YankiWallet.builder()
                .id("wallet-" + phone)
                .phoneNumber(phone)
                .balance(BigDecimal.ZERO)
                .debitCardNumber("4000123456789010")
                .mainAccountId(mainAccountId)
                .build();
    }

    private static YankiPayment payment(PaymentStep step) {
        return YankiPayment.builder()
                .id(PAYMENT_ID)
                .senderPhone(SENDER_PHONE)
                .receiverPhone(RECEIVER_PHONE)
                .amount(AMOUNT)
                .status(PaymentStatus.PENDING)
                .step(step)
                .date(LocalDateTime.now())
                .build();
    }

    private static AccountMovementResultEvent result(String type, boolean success, String message) {
        return new AccountMovementResultEvent(PAYMENT_ID, AccountMovementRequestedEvent.ORIGIN_YANKI, type, success,
                "account-1", message);
    }

    private static YankiPayment copyOf(YankiPayment payment) {
        return YankiPayment.builder()
                .id(payment.getId())
                .senderPhone(payment.getSenderPhone())
                .receiverPhone(payment.getReceiverPhone())
                .amount(payment.getAmount())
                .status(payment.getStatus())
                .step(payment.getStep())
                .message(payment.getMessage())
                .date(payment.getDate())
                .build();
    }

    private static YankiWallet copyOf(YankiWallet wallet) {
        return YankiWallet.builder()
                .id(wallet.getId())
                .phoneNumber(wallet.getPhoneNumber())
                .balance(wallet.getBalance())
                .debitCardNumber(wallet.getDebitCardNumber())
                .mainAccountId(wallet.getMainAccountId())
                .build();
    }
}
