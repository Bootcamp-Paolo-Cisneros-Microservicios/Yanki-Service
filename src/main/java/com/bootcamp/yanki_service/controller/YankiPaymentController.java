package com.bootcamp.yanki_service.controller;

import com.bootcamp.yanki_service.dto.request.YankiPaymentRequest;
import com.bootcamp.yanki_service.dto.response.YankiPaymentResponse;
import com.bootcamp.yanki_service.model.enums.PaymentStatus;
import com.bootcamp.yanki_service.service.interfaces.YankiPaymentService;
import io.reactivex.rxjava3.core.Single;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/yanki/payments")
@RequiredArgsConstructor
public class YankiPaymentController {

    private final YankiPaymentService yankiPaymentService;

    @PostMapping
    public Single<ResponseEntity<YankiPaymentResponse>> pay(@Valid @RequestBody YankiPaymentRequest paymentRequest) {
        return yankiPaymentService.pay(paymentRequest)
                .map(payment -> ResponseEntity
                        .status(payment.status() == PaymentStatus.COMPLETED ? HttpStatus.CREATED : HttpStatus.ACCEPTED)
                        .body(payment));
    }

    @GetMapping("/{id}")
    public Single<YankiPaymentResponse> findById(@PathVariable String id) {
        return yankiPaymentService.findById(id);
    }
}
