package com.web.automation.database.guard;

/** A query was refused because it is not a single read statement. */
public class ReadOnlyViolationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReadOnlyViolationException(String message) {
        super(message);
    }
}
