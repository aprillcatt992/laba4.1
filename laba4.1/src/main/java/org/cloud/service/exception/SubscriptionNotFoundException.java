package org.cloud.service.exception;

public class SubscriptionNotFoundException extends Exception {
    public SubscriptionNotFoundException(String message) {
        super(message);
    }
}