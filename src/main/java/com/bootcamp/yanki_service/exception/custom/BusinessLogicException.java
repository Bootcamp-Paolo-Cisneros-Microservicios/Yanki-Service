package com.bootcamp.yanki_service.exception.custom;

public class BusinessLogicException extends RuntimeException {
    public BusinessLogicException(String message) {
        super(message);
    }
}
