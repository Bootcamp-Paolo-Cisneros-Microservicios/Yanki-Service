package com.bootcamp.yanki_service.exception.custom;

public class WalletNotFoundException extends RuntimeException {
    public WalletNotFoundException(String phoneNumber) {
        super("Yanki wallet not found with phone number: " + phoneNumber);
    }
}
