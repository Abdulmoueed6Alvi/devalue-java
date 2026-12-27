package io.github.abdulmoueed6alvi.devalue;

/**
 * Thrown by {@link Devalue#stringify} for a value devalue cannot write, as
 * devalue's {@code DevalueError}: {@link #path()} says where the value sits
 * (such as {@code .users[0].avatar}).
 */
public final class DevalueException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String path;
    private final transient Object value;
    private final transient Object root;

    DevalueException(String message, String path, Object value, Object root) {
        super(message);
        this.path = path;
        this.value = value;
        this.root = root;
    }

    /** @return where the value sits, such as {@code .users[0].avatar} */
    public String path() {
        return path;
    }

    /** @return the value that could not be written */
    public Object value() {
        return value;
    }

    /** @return the value passed to {@code stringify} */
    public Object root() {
        return root;
    }
}
