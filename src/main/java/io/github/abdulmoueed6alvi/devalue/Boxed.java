package io.github.abdulmoueed6alvi.devalue;

import java.math.BigInteger;
import java.util.Objects;

/** A boxed primitive, such as JavaScript's {@code new Number(5)}, {@code new String("s")} or {@code Object(1n)}. */
public final class Boxed {
    private final Object value;

    /** @param value a Number, String, Boolean or BigInteger */
    public Boxed(Object value) {
        if (!(value instanceof Number || value instanceof String || value instanceof Boolean)) {
            throw new IllegalArgumentException("only a number, string, boolean or bigint can be boxed");
        }
        this.value = value;
    }

    /** @return the boxed value */
    public Object value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Boxed)) {
            return false;
        }
        Object other = ((Boxed) o).value;
        if (value instanceof Number && other instanceof Number && !(value instanceof BigInteger) && !(other instanceof BigInteger)) {
            return Double.compare(((Number) value).doubleValue(), ((Number) other).doubleValue()) == 0;
        }
        return Objects.equals(value, other);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value instanceof Number && !(value instanceof BigInteger) ? ((Number) value).doubleValue() : value);
    }

    @Override
    public String toString() {
        return "Boxed(" + value + ")";
    }
}
