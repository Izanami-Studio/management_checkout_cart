package com.izanami.management_checkout_cart.exception;

// TODO: this should be split into specific exceptions
public class GenericException extends RuntimeException {

    public GenericException(String message) {
        super(message);
    }

    public GenericException(String message, Throwable cause) {
        super(message, cause);
    }
}
