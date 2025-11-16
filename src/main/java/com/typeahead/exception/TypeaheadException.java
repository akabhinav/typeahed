package com.typeahead.exception;

/**
 * Base exception class for Typeahead system errors.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
public class TypeaheadException extends RuntimeException {

    public TypeaheadException(String message) {
        super(message);
    }

    public TypeaheadException(String message, Throwable cause) {
        super(message, cause);
    }
}
