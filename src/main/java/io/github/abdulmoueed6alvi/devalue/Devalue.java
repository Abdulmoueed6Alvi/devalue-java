package io.github.abdulmoueed6alvi.devalue;

import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

/**
 * Reads and writes devalue payloads (https://github.com/sveltejs/devalue),
 * the format SvelteKit uses for page data and form actions. It keeps what
 * JSON loses: dates, Map, Set, bigints, undefined, NaN, typed arrays and
 * repeated or circular references.
 *
 * <pre>{@code
 * String text = Devalue.stringify(Map.of("when", Instant.parse("2026-01-02T00:00:00Z")));
 * // [{"when":1},["Date","2026-01-02T00:00:00.000Z"]]
 * Map<?, ?> data = (Map<?, ?>) Devalue.parse(text);
 * }</pre>
 */
public final class Devalue {
    /** This library's version. */
    public static final String VERSION = "0.1.0";

    private Devalue() {
    }

    /**
     * Writes a value as {@code devalue.stringify} would: the same text, byte for byte.
     *
     * @param value the value
     * @return the devalue text
     * @throws DevalueException for a value devalue cannot write
     */
    public static String stringify(Object value) {
        return stringify(value, Collections.emptyMap());
    }

    /**
     * Writes a value, with reducers for custom types: each maps a type name to
     * a function that returns something truthy (as JavaScript sees it) for
     * values of that type, as in devalue. They are tried in the map's order.
     *
     * @param value the value
     * @param reducers type name to reducer
     * @return the devalue text
     * @throws DevalueException for a value devalue cannot write
     */
    public static String stringify(Object value, Map<String, ? extends Function<Object, Object>> reducers) {
        return Stringifier.run(value, reducers);
    }

    /**
     * Reads text written by {@code devalue.stringify}. Objects become
     * {@code LinkedHashMap<String, Object>}, arrays {@code ArrayList<Object>},
     * numbers Integer, Long or Double; repeated and circular values stay the
     * same Java object.
     *
     * @param text the devalue text
     * @return the value
     * @throws ParseException for text devalue would refuse
     */
    public static Object parse(String text) {
        return parse(text, Collections.emptyMap());
    }

    /**
     * Reads text written by {@code devalue.stringify}, with revivers that
     * rebuild custom types from their reducers' output.
     *
     * @param text the devalue text
     * @param revivers type name to reviver
     * @return the value
     * @throws ParseException for text devalue would refuse
     */
    public static Object parse(String text, Map<String, ? extends Function<Object, Object>> revivers) {
        return Unflattener.run(JsonText.parse(text), revivers);
    }

    /**
     * Rebuilds a value from devalue's already-parsed JSON, such as the
     * {@code data} of a node in a SvelteKit {@code __data.json} response, as
     * Jackson or Gson read it (maps and lists).
     *
     * @param parsed the parsed JSON
     * @return the value
     * @throws ParseException for data devalue would refuse
     */
    public static Object unflatten(Object parsed) {
        return unflatten(parsed, Collections.emptyMap());
    }

    /**
     * Rebuilds a value from devalue's already-parsed JSON, with revivers.
     *
     * @param parsed the parsed JSON
     * @param revivers type name to reviver
     * @return the value
     * @throws ParseException for data devalue would refuse
     */
    public static Object unflatten(Object parsed, Map<String, ? extends Function<Object, Object>> revivers) {
        return Unflattener.run(parsed, revivers);
    }
}
