package io.github.abdulmoueed6alvi.devalue;

/**
 * Thrown by {@link Devalue#parse} and {@link Devalue#unflatten} for text or
 * data devalue would refuse. The messages are devalue's own
 * ("Invalid input", "Unknown type Foo", ...).
 */
public final class ParseException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    ParseException(String message) {
        super(message);
    }

    ParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
