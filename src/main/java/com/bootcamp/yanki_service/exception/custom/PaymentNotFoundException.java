package com.bootcamp.yanki_service.exception.custom;

public class PaymentNotFoundException extends RuntimeException {
    public PaymentNotFoundException(String id) {
        super("Payment not found with id: " + id);
    }
}
