package com.example.siddemo.core.models;

/**
 * Reasons a safety information block is not fit to be shown to visitors.
 */
public enum SafetyInfoProblem {

    MISSING_BODY("The safety text is empty."),
    MISSING_APPROVAL_CODE("The approval code is missing."),
    BAD_APPROVAL_CODE("The approval code does not match the pattern XX-ABC123-1234."),
    MISSING_REVIEW_DATE("The date of the last compliance review is missing."),
    REVIEW_DATE_IN_FUTURE("The last compliance review date is in the future."),
    REVIEW_EXPIRED("The last compliance review is older than "
        + SafetyInfoRules.MAX_REVIEW_AGE_MONTHS + " months.");

    private final String message;

    SafetyInfoProblem(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
