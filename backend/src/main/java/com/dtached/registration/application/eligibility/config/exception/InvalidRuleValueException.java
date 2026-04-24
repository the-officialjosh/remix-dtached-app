package com.dtached.registration.application.eligibility.config.exception;

/**
 * Thrown when an eligibility-rule override is submitted with a value that
 * does not match the rule's {@code expectedValueType()} (issue #885 H.11).
 *
 * <p>e.g. trying to set {@code FREEZE_DIVISION_AFTER_MINUTE} to {@code "yes"}
 * or {@code REQUIRE_PAYMENT} to {@code "42"}.
 */
public class InvalidRuleValueException extends RuntimeException {

    public InvalidRuleValueException(String message) {
        super(message);
    }
}
