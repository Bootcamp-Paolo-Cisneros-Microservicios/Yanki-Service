package com.bootcamp.yanki_service.service.impl;

import com.bootcamp.yanki_service.dto.request.YankiPaymentRequest;
import com.bootcamp.yanki_service.dto.response.YankiPaymentResponse;
import com.bootcamp.yanki_service.event.dto.AccountMovementRequestedEvent;
import com.bootcamp.yanki_service.event.dto.AccountMovementResultEvent;
import com.bootcamp.yanki_service.event.publisher.YankiEventPublisher;
import com.bootcamp.yanki_service.exception.custom.BusinessLogicException;
import com.bootcamp.yanki_service.exception.custom.PaymentNotFoundException;
import com.bootcamp.yanki_service.mapper.YankiMapper;
import com.bootcamp.yanki_service.model.document.YankiPayment;
import com.bootcamp.yanki_service.model.document.YankiWallet;
import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.model.enums.PaymentStep;
import com.bootcamp.yanki_service.repository.YankiPaymentRepository;
import com.bootcamp.yanki_service.service.interfaces.YankiPaymentService;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class YankiPaymentServiceImpl implements YankiPaymentService {

    private static final String PAYMENT_COMPLETED = "Payment completed";

    private final WalletStore walletStore;
    private final YankiPaymentRepository yankiPaymentRepository;
    private final YankiEventPublisher yankiEventPublisher;
    private final YankiMapper yankiMapper;

    @Override
    public Single<YankiPaymentResponse> pay(YankiPaymentRequest paymentRequest) {
        log.info("Yanki payment of {} from {} to {}",
                paymentRequest.amount(), paymentRequest.senderPhone(), paymentRequest.receiverPhone());
        if (paymentRequest.senderPhone().equals(paymentRequest.receiverPhone())) {
            return Single.error(new BusinessLogicException("Sender and receiver must be different wallets"));
        }
        return Single.zip(
                        walletStore.findFromDatabase(paymentRequest.senderPhone()),
                        walletStore.findFromDatabase(paymentRequest.receiverPhone()),
                        PaymentWallets::new)
                .flatMap(wallets -> wallets.sender().hasDebitCard()
                        ? payWithSenderCard(paymentRequest, wallets.sender())
                        : payWithSenderWallet(paymentRequest, wallets.sender(), wallets.receiver()))
                .map(yankiMapper::toPaymentResponse);
    }

    @Override
    public Single<YankiPaymentResponse> findById(String id) {
        log.debug("Finding Yanki payment {}", id);
        return yankiPaymentRepository.findById(id)
                .switchIfEmpty(Single.error(new PaymentNotFoundException(id)))
                .map(yankiMapper::toPaymentResponse);
    }

    @Override
    public Completable applyMovementResult(AccountMovementResultEvent event) {
        return yankiPaymentRepository.findById(event.requestId())
                .switchIfEmpty(Single.error(new PaymentNotFoundException(event.requestId())))
                .flatMapCompletable(payment -> continuePayment(payment, event))
                .doOnError(error -> log.error("Movement result {} was not applied", event.requestId(), error))
                .onErrorComplete();
    }

    private Single<YankiPayment> payWithSenderCard(YankiPaymentRequest paymentRequest, YankiWallet sender) {
        return yankiPaymentRepository.save(buildPendingPayment(paymentRequest, PaymentStep.DEBIT))
                .flatMap(payment -> requestMovement(payment, AccountMovementRequestedEvent.DEBIT,
                        sender.getMainAccountId()));
    }

    private Single<YankiPayment> payWithSenderWallet(YankiPaymentRequest paymentRequest, YankiWallet sender,
                                                     YankiWallet receiver) {
        if (sender.getBalance().compareTo(paymentRequest.amount()) < 0) {
            return Single.error(new BusinessLogicException("Insufficient wallet balance"));
        }
        sender.setBalance(sender.getBalance().subtract(paymentRequest.amount()));
        return walletStore.save(sender)
                .flatMap(savedSender -> yankiPaymentRepository.save(
                        buildPendingPayment(paymentRequest, PaymentStep.CREDIT)))
                .flatMap(payment -> creditReceiverOrRefund(payment, sender, receiver));
    }

    private Single<YankiPayment> creditReceiverOrRefund(YankiPayment payment, YankiWallet sender,
                                                        YankiWallet receiver) {
        if (receiver.hasDebitCard()) {
            return requestMovement(payment, AccountMovementRequestedEvent.CREDIT, receiver.getMainAccountId())
                    .onErrorResumeNext(error -> refundSender(sender, payment.getAmount())
                            .andThen(Single.error(error)));
        }
        return creditReceiverWallet(payment, receiver)
                .onErrorResumeNext(error -> refundSender(sender, payment.getAmount())
                        .andThen(Single.error(error)))
                .flatMap(savedReceiver -> finish(payment, PaymentStatus.COMPLETED, PAYMENT_COMPLETED));
    }

    private Single<YankiPayment> creditReceiver(YankiPayment payment, YankiWallet receiver) {
        payment.setStep(PaymentStep.CREDIT);
        if (receiver.hasDebitCard()) {
            return yankiPaymentRepository.save(payment)
                    .flatMap(saved -> requestMovement(saved, AccountMovementRequestedEvent.CREDIT,
                            receiver.getMainAccountId()));
        }
        return creditReceiverWallet(payment, receiver)
                .flatMap(savedReceiver -> finish(payment, PaymentStatus.COMPLETED, PAYMENT_COMPLETED));
    }

    private Single<YankiWallet> creditReceiverWallet(YankiPayment payment, YankiWallet receiver) {
        receiver.setBalance(receiver.getBalance().add(payment.getAmount()));
        return walletStore.save(receiver)
                .onErrorResumeNext(error -> markFailed(payment, "Credit failed: receiver wallet could not be updated")
                        .andThen(Single.error(error)));
    }

    private Completable refundSender(YankiWallet sender, BigDecimal amount) {
        log.warn("Refunding {} to wallet {}", amount, sender.getPhoneNumber());
        sender.setBalance(sender.getBalance().add(amount));
        return walletStore.save(sender).ignoreElement();
    }

    private Completable continuePayment(YankiPayment payment, AccountMovementResultEvent event) {
        if (!isWaitingFor(payment, event)) {
            log.warn("Movement result {} does not match the payment state, ignored", event.requestId());
            return Completable.complete();
        }
        if (!event.success()) {
            String message = payment.getStep() == PaymentStep.DEBIT
                    ? event.message()
                    : "Credit failed: " + event.message();
            return markFailed(payment, message);
        }
        if (payment.getStep() == PaymentStep.DEBIT) {
            return walletStore.findFromDatabase(payment.getReceiverPhone())
                    .flatMap(receiver -> creditReceiver(payment, receiver))
                    .ignoreElement();
        }
        return finish(payment, PaymentStatus.COMPLETED, PAYMENT_COMPLETED).ignoreElement();
    }

    private boolean isWaitingFor(YankiPayment payment, AccountMovementResultEvent event) {
        return payment.getStatus() == PaymentStatus.PENDING && payment.getStep().name().equals(event.type());
    }

    private Single<YankiPayment> requestMovement(YankiPayment payment, String type, String accountId) {
        return yankiEventPublisher.publishMovementRequested(payment, type, accountId)
                .andThen(Single.just(payment))
                .onErrorResumeNext(error -> markFailed(payment, "Payment request could not be sent")
                        .andThen(Single.error(error)));
    }

    private Completable markFailed(YankiPayment payment, String message) {
        return finish(payment, PaymentStatus.FAILED, message).ignoreElement();
    }

    private Single<YankiPayment> finish(YankiPayment payment, PaymentStatus status, String message) {
        payment.setStatus(status);
        payment.setMessage(message);
        return yankiPaymentRepository.save(payment)
                .doOnSuccess(saved -> log.info("Yanki payment {} is now {}", saved.getId(), saved.getStatus()));
    }

    private YankiPayment buildPendingPayment(YankiPaymentRequest paymentRequest, PaymentStep step) {
        return YankiPayment.builder()
                .senderPhone(paymentRequest.senderPhone())
                .receiverPhone(paymentRequest.receiverPhone())
                .amount(paymentRequest.amount())
                .status(PaymentStatus.PENDING)
                .step(step)
                .date(LocalDateTime.now())
                .build();
    }

    private record PaymentWallets(YankiWallet sender, YankiWallet receiver) {
    }
}
