package io.github.abdulmoueed6alvi.devalue;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** A Temporal value ({@code Temporal.PlainDate} and so on), kept as its kind and text. */
public final class Temporal {
    /** The kinds devalue writes. */
    public static final List<String> KINDS = Arrays.asList("Temporal.Duration", "Temporal.Instant", "Temporal.PlainDate",
        "Temporal.PlainTime", "Temporal.PlainDateTime", "Temporal.PlainMonthDay", "Temporal.PlainYearMonth",
        "Temporal.ZonedDateTime");

    private final String kind;
    private final String text;

    /**
     * @param kind such as {@code Temporal.PlainDate}
     * @param text its text, such as {@code 2026-12-27}
     */
    public Temporal(String kind, String text) {
        if (!KINDS.contains(kind)) {
            throw new IllegalArgumentException("unknown Temporal kind: " + kind);
        }
        this.kind = kind;
        this.text = Objects.requireNonNull(text);
    }

    /** @return the kind, such as {@code Temporal.PlainDate} */
    public String kind() {
        return kind;
    }

    /** @return the text */
    public String text() {
        return text;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Temporal && ((Temporal) o).kind.equals(kind) && ((Temporal) o).text.equals(text);
    }

    @Override
    public int hashCode() {
        return kind.hashCode() * 31 + text.hashCode();
    }

    @Override
    public String toString() {
        return kind + " " + text;
    }
}
