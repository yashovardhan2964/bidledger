package com.yash.bidledger.exception;

public class ConcurrentBidConflictException extends RuntimeException {
    public ConcurrentBidConflictException(String message) {
        super(message);
    }
}