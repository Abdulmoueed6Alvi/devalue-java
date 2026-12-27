package io.github.abdulmoueed6alvi.devalue;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/** A port of devalue's stringify. */
final class Stringifier {
    private static final int UNDEFINED = -1;
    private static final int HOLE = -2;
    private static final int NAN = -3;
    private static final int POSITIVE_INFINITY = -4;
    private static final int NEGATIVE_INFINITY = -5;
    private static final int NEGATIVE_ZERO = -6;
    private static final int SPARSE = -7;
    private static final Object MAP_KEY = new Object();
    private static final Pattern IDENTIFIER = Pattern.compile("[a-zA-Z_$][a-zA-Z_$0-9]*");

    private final Object root;
    private final Map<String, Function<Object, Object>> reducers;
    private final List<String> stringified = new ArrayList<>();
    private final Map<String, Integer> byValue = new HashMap<>();
    private final Map<Object, Integer> byIdentity = new IdentityHashMap<>();
    private final List<Object> keys = new ArrayList<>();
    private int levelsLeft = Deep.FIRST;

    private Stringifier(Object root, Map<String, ? extends Function<Object, Object>> reducers) {
        this.root = root;
        this.reducers = new LinkedHashMap<>(reducers);
    }

    static String run(Object value, Map<String, ? extends Function<Object, Object>> reducers) {
        Stringifier s = new Stringifier(value, reducers);
        int index = s.flatten(value);
        if (index < 0) {
            return Integer.toString(index);
        }
        return "[" + String.join(",", s.stringified) + "]";
    }

    private DevalueException error(String message, Object thing) {
        StringBuilder path = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            Object segment = keys.get(i);
            if (segment == MAP_KEY) {
                Object key = keys.get(++i);
                boolean primitive = key == null || key instanceof String || key instanceof Number || key instanceof Boolean
                    || key instanceof Character || key == Js.UNDEFINED;
                path.append(".get(").append(primitive ? primitive(key) : "...").append(')');
            } else if (segment instanceof Long || segment instanceof Integer) {
                path.append('[').append(segment).append(']');
            } else if (IDENTIFIER.matcher((String) segment).matches()) {
                path.append('.').append(segment);
            } else {
                path.append('[').append(JsonText.quoteJson((String) segment)).append(']');
            }
        }
        return new DevalueException(message, path.toString(), thing, root);
    }

    /** A value key for things JavaScript compares by value; null for things it compares by identity. */
    private static String valueKey(Object thing) {
        if (thing == null) {
            return "null";
        }
        if (thing instanceof Boolean) {
            return thing.toString();
        }
        if (thing instanceof String || thing instanceof Character) {
            return "s" + thing;
        }
        BigInteger big = Num.asBigint(thing);
        if (big != null) {
            return "g" + big;
        }
        if (thing instanceof Number) {
            return "n" + Num.format((Number) thing);
        }
        return null;
    }

    static boolean truthy(Object v) {
        if (v == null || v == Boolean.FALSE || v == Js.UNDEFINED || v == Js.HOLE) {
            return false;
        }
        if (v instanceof BigInteger) {
            return ((BigInteger) v).signum() != 0;
        }
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return d != 0 && !Double.isNaN(d);
        }
        if (v instanceof CharSequence) {
            return ((CharSequence) v).length() > 0;
        }
        return true;
    }

    private int flatten(Object thing) {
        if (levelsLeft > 0) {
            levelsLeft--;
            try {
                return flattenHere(thing);
            } finally {
                levelsLeft++;
            }
        }
        return Deep.onFreshStack(() -> {
            levelsLeft = Deep.NEXT;
            try {
                return flattenHere(thing);
            } finally {
                levelsLeft = 0;
            }
        });
    }

    private int flattenHere(Object thing) {
        if (thing == Js.UNDEFINED || thing == Js.HOLE) {
            return UNDEFINED;
        }
        if ((thing instanceof Double || thing instanceof Float || thing instanceof java.math.BigDecimal)) {
            double d = ((Number) thing).doubleValue();
            if (Double.isNaN(d)) {
                return NAN;
            }
            if (d == Double.POSITIVE_INFINITY) {
                return POSITIVE_INFINITY;
            }
            if (d == Double.NEGATIVE_INFINITY) {
                return NEGATIVE_INFINITY;
            }
            if (d == 0 && 1 / d < 0) {
                return NEGATIVE_ZERO;
            }
        }
        String vk = valueKey(thing);
        Integer seen = vk != null ? byValue.get(vk) : byIdentity.get(thing);
        if (seen != null) {
            return seen;
        }
        int index = stringified.size();
        stringified.add("");
        if (vk != null) {
            byValue.put(vk, index);
        } else {
            byIdentity.put(thing, index);
        }

        for (Map.Entry<String, Function<Object, Object>> r : reducers.entrySet()) {
            Object reduced = r.getValue().apply(thing);
            if (truthy(reduced)) {
                stringified.set(index, "[" + JsonText.quote(r.getKey()) + "," + flatten(reduced) + "]");
                return index;
            }
        }

        stringified.set(index, write(thing));
        return index;
    }

    private static String primitive(Object thing) {
        if (thing == null) {
            return "null";
        }
        if (thing == Js.UNDEFINED) {
            return Integer.toString(UNDEFINED);
        }
        if (thing instanceof Boolean) {
            return thing.toString();
        }
        if (thing instanceof String || thing instanceof Character) {
            return JsonText.quote(thing.toString());
        }
        BigInteger big = Num.asBigint(thing);
        if (big != null) {
            return "[\"BigInt\",\"" + big + "\"]";
        }
        if (thing instanceof Number) {
            double d = ((Number) thing).doubleValue();
            if (d == 0 && 1 / d < 0) {
                return Integer.toString(NEGATIVE_ZERO);
            }
            return Num.format((Number) thing);
        }
        return "";
    }

    private String write(Object thing) {
        if (thing == null || thing instanceof Boolean || thing instanceof String || thing instanceof Character
            || thing instanceof Number) {
            return primitive(thing);
        }
        if (thing instanceof Boxed) {
            return "[\"Object\"," + flatten(((Boxed) thing).value()) + "]";
        }
        if (thing instanceof Instant) {
            return "[\"Date\",\"" + Dates.toIso(Dates.toMs((Instant) thing)) + "\"]";
        }
        if (thing instanceof Date) {
            return "[\"Date\",\"" + Dates.toIso(((Date) thing).getTime()) + "\"]";
        }
        if (thing instanceof OffsetDateTime) {
            return "[\"Date\",\"" + Dates.toIso(Dates.toMs(((OffsetDateTime) thing).toInstant())) + "\"]";
        }
        if (thing instanceof ZonedDateTime) {
            return "[\"Date\",\"" + Dates.toIso(Dates.toMs(((ZonedDateTime) thing).toInstant())) + "\"]";
        }
        if (thing instanceof JsDate) {
            return "[\"Date\"," + JsonText.quote(((JsDate) thing).text()) + "]";
        }
        if (thing instanceof JsUrl || thing instanceof java.net.URI || thing instanceof java.net.URL) {
            return "[\"URL\"," + JsonText.quote(thing.toString()) + "]";
        }
        if (thing instanceof UrlSearchParams) {
            return "[\"URLSearchParams\"," + JsonText.quote(((UrlSearchParams) thing).query()) + "]";
        }
        if (thing instanceof JsRegExp || thing instanceof Pattern) {
            JsRegExp r = thing instanceof Pattern ? JsRegExp.from((Pattern) thing) : (JsRegExp) thing;
            return r.flags().isEmpty()
                ? "[\"RegExp\"," + JsonText.quote(r.source()) + "]"
                : "[\"RegExp\"," + JsonText.quote(r.source()) + ",\"" + r.flags() + "\"]";
        }
        if (thing instanceof Temporal) {
            return "[\"" + ((Temporal) thing).kind() + "\"," + JsonText.quote(((Temporal) thing).text()) + "]";
        }
        if (thing instanceof JsSet || thing instanceof Set) {
            StringBuilder out = new StringBuilder("[\"Set\"");
            for (Object item : (Iterable<?>) thing) {
                out.append(',').append(flatten(item));
            }
            return out.append(']').toString();
        }
        if (thing instanceof JsMap) {
            List<Map.Entry<Object, Object>> entries = new ArrayList<>();
            for (Map.Entry<Object, Object> e : (JsMap) thing) {
                entries.add(e);
            }
            return writeMap(entries);
        }
        if (thing instanceof ArrayBuffer) {
            return "[\"ArrayBuffer\",\"" + Base64.getEncoder().encodeToString(((ArrayBuffer) thing).bytes()) + "\"]";
        }
        if (thing instanceof TypedArray) {
            TypedArray view = (TypedArray) thing;
            StringBuilder out = new StringBuilder("[\"").append(view.kind()).append("\",").append(flatten(view.buffer()));
            if (view.byteLength() != view.buffer().byteLength()) {
                out.append(',').append(view.byteOffset()).append(',').append(view.length());
            }
            return out.append(']').toString();
        }
        if (thing instanceof SparseArray) {
            SparseArray s = (SparseArray) thing;
            return writeArray(s.length(), s.items()::containsKey, i -> s.items().get(i), () -> new ArrayList<>(s.items().keySet()));
        }
        if (thing instanceof NullObject) {
            return writeObject((NullObject) thing, true);
        }
        if (thing instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) thing;
            boolean stringKeys = true;
            for (Object k : map.keySet()) {
                if (!(k instanceof CharSequence)) {
                    stringKeys = false;
                    break;
                }
            }
            if (stringKeys) {
                return writeObject(map, false);
            }
            List<Map.Entry<Object, Object>> entries = new ArrayList<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                entries.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), e.getValue()));
            }
            return writeMap(entries);
        }
        if (thing instanceof List) {
            List<?> list = (List<?>) thing;
            return writeArray(list.size(), i -> list.get((int) i) != Js.HOLE, i -> list.get((int) i), () -> {
                List<Long> filled = new ArrayList<>();
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i) != Js.HOLE) {
                        filled.add((long) i);
                    }
                }
                return filled;
            });
        }
        if (thing instanceof Collection) {
            return write(new ArrayList<>((Collection<?>) thing));
        }
        if (thing.getClass().isArray()) {
            int n = Array.getLength(thing);
            List<Object> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                list.add(Array.get(thing, i));
            }
            return write(list);
        }
        if (thing instanceof Enum) {
            return primitive(((Enum<?>) thing).name());
        }
        if (thing instanceof Function || thing instanceof java.util.function.Supplier || thing instanceof Runnable
            || thing instanceof java.util.function.Consumer || thing instanceof java.util.concurrent.Callable
            || thing instanceof java.util.function.Predicate || thing instanceof java.util.function.BiFunction) {
            throw error("Cannot stringify a function", thing);
        }
        Map<String, Object> record = recordComponents(thing);
        if (record != null) {
            return writeObject(record, false);
        }
        throw error("Cannot stringify arbitrary non-POJOs", thing);
    }

    /** A Java record's components (Java 16+, read reflectively so the library runs on Java 11). */
    private static Map<String, Object> recordComponents(Object thing) {
        try {
            Method isRecord = Class.class.getMethod("isRecord");
            if (!(Boolean) isRecord.invoke(thing.getClass())) {
                return null;
            }
            Object[] components = (Object[]) Class.class.getMethod("getRecordComponents").invoke(thing.getClass());
            Map<String, Object> out = new LinkedHashMap<>();
            for (Object c : components) {
                String name = (String) c.getClass().getMethod("getName").invoke(c);
                Method accessor = (Method) c.getClass().getMethod("getAccessor").invoke(c);
                accessor.setAccessible(true);
                out.put(name, accessor.invoke(thing));
            }
            return out;
        } catch (NoSuchMethodException e) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private String writeMap(List<Map.Entry<Object, Object>> entries) {
        StringBuilder out = new StringBuilder("[\"Map\"");
        for (Map.Entry<Object, Object> e : entries) {
            keys.add(MAP_KEY);
            keys.add(e.getKey());
            out.append(',').append(flatten(e.getKey())).append(',').append(flatten(e.getValue()));
            keys.remove(keys.size() - 1);
            keys.remove(keys.size() - 1);
        }
        return out.append(']').toString();
    }

    private String writeObject(Map<?, ?> map, boolean nullProto) {
        Map<String, Object> props = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            props.put(e.getKey().toString(), e.getValue());
        }
        List<String> parts = new ArrayList<>();
        for (String key : JsonText.order(props.keySet())) {
            if (key.equals("__proto__")) {
                throw error("Cannot stringify objects with __proto__ keys", map);
            }
            keys.add(key);
            int index = flatten(props.get(key));
            keys.remove(keys.size() - 1);
            parts.add(JsonText.quote(key) + (nullProto ? "," : ":") + index);
        }
        if (nullProto) {
            return "[\"null\"" + (parts.isEmpty() ? "" : "," + String.join(",", parts)) + "]";
        }
        return "{" + String.join(",", parts) + "}";
    }

    private interface Has {
        boolean test(long i);
    }

    private interface Get {
        Object get(long i);
    }

    private interface Filled {
        List<Long> get();
    }

    private String writeArray(long length, Has has, Get get, Filled filledKeys) {
        List<String> parts = new ArrayList<>();
        boolean mostlyDense = false;
        for (long i = 0; i < length; i++) {
            if (has.test(i)) {
                keys.add(i);
                parts.add(Integer.toString(flatten(get.get(i))));
                keys.remove(keys.size() - 1);
            } else if (mostlyDense) {
                parts.add(Integer.toString(HOLE));
            } else {
                List<Long> filled = filledKeys.get();
                int digits = Long.toString(length).length();
                long holeCost = (length - filled.size()) * 3;
                long sparseCost = 4 + digits + (long) filled.size() * (digits + 1);
                if (holeCost > sparseCost) {
                    StringBuilder out = new StringBuilder("[").append(SPARSE).append(',').append(length);
                    for (long k : filled) {
                        keys.add(k);
                        out.append(',').append(k).append(',').append(flatten(get.get(k)));
                        keys.remove(keys.size() - 1);
                    }
                    return out.append(']').toString();
                }
                mostlyDense = true;
                parts.add(Integer.toString(HOLE));
            }
        }
        return "[" + String.join(",", parts) + "]";
    }
}
