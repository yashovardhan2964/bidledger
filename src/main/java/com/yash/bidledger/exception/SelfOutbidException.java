package com.yash.bidledger.exception;

public class SelfOutbidException extends RuntimeException {
    public SelfOutbidException(String message) {
        super(message);
    }
}