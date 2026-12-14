package com.bootcamp.yanki_service.controller;

import com.bootcamp.yanki_service.dto.request.DebitCardAssociationRequest;
import com.bootcamp.yanki_service.dto.request.YankiWalletRequest;
import com.bootcamp.yanki_service.dto.response.YankiWalletResponse;
import com.bootcamp.yanki_service.service.interfaces.YankiWalletService;
import io.reactivex.rxjava3.core.Single;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/yanki/wallets")
@RequiredArgsConstructor
public class YankiWalletController {

    private final YankiWalletService yankiWalletService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Single<YankiWalletResponse> create(@Valid @RequestBody YankiWalletRequest walletRequest) {
        return yankiWalletService.create(walletRequest);
    }

    @GetMapping("/{phoneNumber}")
    public Single<YankiWalletResponse> findByPhoneNumber(@PathVariable String phoneNumber) {
        return yankiWalletService.findByPhoneNumber(phoneNumber);
    }

    @PutMapping("/{phoneNumber}/debit-card")
    public Single<YankiWalletResponse> associateDebitCard(
            @PathVariable String phoneNumber,
            @Valid @RequestBody DebitCardAssociationRequest associationRequest) {
        return yankiWalletService.associateDebitCard(phoneNumber, associationRequest);
    }
}
