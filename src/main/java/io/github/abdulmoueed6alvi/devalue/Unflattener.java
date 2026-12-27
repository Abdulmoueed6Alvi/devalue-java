package io.github.abdulmoueed6alvi.devalue;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** A port of devalue's unflatten. */
final class Unflattener {
    private static final long MAX_ARRAY_LEN = 4294967295L;

    private final List<Object> values;
    private final Map<String, ? extends Function<Object, Object>> revivers;
    private final Map<Long, Object> hydrated = new HashMap<>();
    private Set<Long> hydrating;
    private int levelsLeft = Deep.FIRST;

    private Unflattener(List<Object> values, Map<String, ? extends Function<Object, Object>> revivers) {
        this.values = new ArrayList<>(values);
        this.revivers = revivers;
    }

    static Object run(Object parsed, Map<String, ? extends Function<Object, Object>> revivers) {
        if (parsed instanceof Number && !(parsed instanceof java.math.BigInteger)) {
            Object s = sentinel((Number) parsed);
            if (s != null) {
                return s == NO_VALUE ? null : s;
            }
            throw invalid();
        }
        if (!(parsed instanceof List) || ((List<?>) parsed).isEmpty()) {
            throw invalid();
        }
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) parsed;
        return new Unflattener(list, revivers).hydrate(0L, false);
    }

    private static final Object NO_VALUE = new Object();

    private static ParseException invalid() {
        return new ParseException("Invalid input");
    }

    /** The value a sentinel stands for, or null when it is not one. */
    private static Object sentinel(Number n) {
        double d = n.doubleValue();
        if (d == -1) {
            return Js.UNDEFINED;
        }
        if (d == -3) {
            return Double.NaN;
        }
        if (d == -4) {
            return Double.POSITIVE_INFINITY;
        }
        if (d == -5) {
            return Double.NEGATIVE_INFINITY;
        }
        if (d == -6) {
            return -0.0;
        }
        return null;
    }

    /** A whole, non-negative number as a long; null for anything else. */
    private static Long idx(Object n) {
        if (n instanceof Integer || n instanceof Long) {
            long v = ((Number) n).longValue();
            return v >= 0 ? v : null;
        }
        if (n instanceof Double) {
            double d = (Double) n;
            if (d >= 0 && d == Math.rint(d) && d < 9.007199254740992E15) {
                return (long) d;
            }
        }
        return null;
    }

    private static boolean isNumber(Object n) {
        return n instanceof Number && !(n instanceof java.math.BigInteger);
    }

    private static boolean is(Object n, double v) {
        return isNumber(n) && ((Number) n).doubleValue() == v;
    }

    Object hydrate(Object index, boolean standalone) {
        if (levelsLeft > 0) {
            levelsLeft--;
            try {
                return hydrateHere(index, standalone);
            } finally {
                levelsLeft++;
            }
        }
        return Deep.onFreshStack(() -> {
            levelsLeft = Deep.NEXT;
            try {
                return hydrateHere(index, standalone);
            } finally {
                levelsLeft = 0;
            }
        });
    }

    private Object hydrateHere(Object index, boolean standalone) {
        if (isNumber(index)) {
            Object s = sentinel((Number) index);
            if (s != null) {
                return s;
            }
        }
        if (standalone || !isNumber(index)) {
            throw invalid();
        }
        Long i = idx(index);
        if (i != null && hydrated.containsKey(i)) {
            return hydrated.get(i);
        }
        if (((Number) index).doubleValue() >= values.size()) {
            throw invalid();
        }
        if (i == null) {
            return Js.UNDEFINED; // a negative or fractional index reads a missing element
        }
        Object raw = values.get((int) (long) i);
        if (raw == null || raw instanceof String || raw instanceof Boolean || raw instanceof Number || raw == Js.UNDEFINED) {
            hydrated.put(i, raw);
            return raw;
        }
        if (raw instanceof Map) {
            Map<String, Object> obj = new LinkedHashMap<>();
            hydrated.put(i, obj);
            Map<?, ?> props = (Map<?, ?>) raw;
            Map<String, Object> byName = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : props.entrySet()) {
                byName.put(String.valueOf(e.getKey()), e.getValue());
            }
            for (String key : JsonText.order(byName.keySet())) {
                if (key.equals("__proto__")) {
                    throw new ParseException("Cannot parse an object with a `__proto__` property");
                }
                obj.put(key, hydrate(byName.get(key), false));
            }
            return obj;
        }
        if (!(raw instanceof List)) {
            throw invalid();
        }
        List<?> arr = (List<?>) raw;
        Object first = arr.isEmpty() ? null : arr.get(0);
        if (first instanceof String) {
            return tagged(i, arr, (String) first);
        }
        if (is(first, -7)) {
            Long length = idx(arr.size() > 1 ? arr.get(1) : null);
            if (length == null || length > MAX_ARRAY_LEN) {
                throw invalid();
            }
            SparseArray sparse = new SparseArray(length);
            hydrated.put(i, sparse);
            for (int j = 2; j < arr.size(); j += 2) {
                Long at = idx(arr.get(j));
                if (at == null || at >= length) {
                    throw invalid();
                }
                sparse.items().put(at, hydrate(j + 1 < arr.size() ? arr.get(j + 1) : -1, false));
            }
            return sparse;
        }
        List<Object> out = new ArrayList<>(arr.size());
        for (int j = 0; j < arr.size(); j++) {
            out.add(Js.HOLE);
        }
        hydrated.put(i, out);
        for (int j = 0; j < arr.size(); j++) {
            Object n = arr.get(j);
            if (is(n, -2)) {
                continue;
            }
            out.set(j, hydrate(n, false));
        }
        return out;
    }

    private Object tagged(long i, List<?> arr, String type) {
        Object arg = arr.size() > 1 ? arr.get(1) : Js.UNDEFINED;
        Function<Object, Object> reviver = revivers.get(type);
        if (reviver != null) {
            return revive(i, reviver, arg);
        }
        switch (type) {
            case "Set": {
                JsSet set = new JsSet();
                hydrated.put(i, set);
                for (int j = 1; j < arr.size(); j++) {
                    set.add(hydrate(arr.get(j), false));
                }
                return set;
            }
            case "Map": {
                JsMap map = new JsMap();
                hydrated.put(i, map);
                for (int j = 1; j < arr.size(); j += 2) {
                    Object key = hydrate(arr.get(j), false);
                    map.set(key, hydrate(j + 1 < arr.size() ? arr.get(j + 1) : -1, false));
                }
                return map;
            }
            case "null": {
                NullObject obj = new NullObject();
                hydrated.put(i, obj);
                for (int j = 1; j < arr.size(); j += 2) {
                    Object key = arr.get(j);
                    if (!(key instanceof String)) {
                        throw new ParseException("Cannot parse an object with a non-string key");
                    }
                    if (key.equals("__proto__")) {
                        throw new ParseException("Cannot parse an object with a `__proto__` property");
                    }
                    obj.put((String) key, hydrate(j + 1 < arr.size() ? arr.get(j + 1) : -1, false));
                }
                return obj;
            }
            default:
                Object value = builtin(type, arr, arg);
                hydrated.put(i, value);
                return value;
        }
    }

    private Object revive(long index, Function<Object, Object> reviver, Object i) {
        if (!isNumber(i)) {
            // written by a built-in type: pass the payload itself to the reviver
            values.add(i);
            i = values.size() - 1;
        }
        Long at = idx(i);
        if (at != null && hydrated.containsKey(at)) {
            Object result = reviver.apply(hydrated.get(at));
            hydrated.put(index, result);
            return result;
        }
        if (hydrating == null) {
            hydrating = new HashSet<>();
        }
        long key = at == null ? -1 : at;
        if (!hydrating.add(key)) {
            throw new ParseException("Invalid circular reference");
        }
        Object result = reviver.apply(hydrate(i, false));
        hydrating.remove(key);
        hydrated.put(index, result);
        return result;
    }

    private Object getRaw(Object index) {
        Long i = idx(index);
        if (i == null || i > 4294967294L || i >= values.size()) {
            throw invalid();
        }
        return values.get((int) (long) i);
    }

    private Object builtin(String type, List<?> arr, Object arg) {
        switch (type) {
            case "Date":
                return Dates.fromJs(arg);
            case "RegExp": {
                Object flags = arr.size() > 2 ? arr.get(2) : Js.UNDEFINED;
                try {
                    return new JsRegExp(arg == Js.UNDEFINED ? "" : toJsString(arg), flags == Js.UNDEFINED ? "" : toJsString(flags));
                } catch (IllegalArgumentException e) {
                    throw new ParseException(e.getMessage(), e);
                }
            }
            case "Object": {
                boolean boxable = is(arg, -3) || is(arg, -4) || is(arg, -5) || is(arg, -6);
                if (!boxable) {
                    Object wrapped = getRaw(arg);
                    boolean isBigint = wrapped instanceof List && !((List<?>) wrapped).isEmpty() && "BigInt".equals(((List<?>) wrapped).get(0));
                    if ((wrapped == null || wrapped instanceof List || wrapped instanceof Map) && !isBigint) {
                        throw invalid();
                    }
                }
                Object value = hydrate(arg, false);
                if (!(value instanceof Number || value instanceof String || value instanceof Boolean)) {
                    throw invalid();
                }
                return new Boxed(value);
            }
            case "BigInt":
                return Num.bigint(arg);
            case "ArrayBuffer":
                if (!(arg instanceof String)) {
                    throw new ParseException("Invalid ArrayBuffer encoding");
                }
                return new ArrayBuffer(Base64.getMimeDecoder().decode((String) arg));
            case "URL": {
                String href = arg == Js.UNDEFINED ? "undefined" : toJsString(arg);
                if (!href.matches("(?s)[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
                    throw new ParseException("Invalid URL");
                }
                return new JsUrl(href);
            }
            case "URLSearchParams": {
                String q = arg == Js.UNDEFINED || arg == null ? "" : toJsString(arg);
                return new UrlSearchParams(q.startsWith("?") ? q.substring(1) : q);
            }
            default:
                break;
        }
        if (TypedArray.KINDS.containsKey(type)) {
            Object raw = getRaw(arg);
            if (!(raw instanceof List) || ((List<?>) raw).isEmpty() || !"ArrayBuffer".equals(((List<?>) raw).get(0))) {
                throw invalid();
            }
            Object buffer = hydrate(arg, false);
            if (!(buffer instanceof ArrayBuffer)) {
                throw invalid();
            }
            try {
                if (arr.size() <= 2) {
                    return new TypedArray(type, (ArrayBuffer) buffer);
                }
                int offset = toIndex(arr.get(2));
                Integer length = arr.size() > 3 ? toIndex(arr.get(3)) : null;
                return new TypedArray(type, (ArrayBuffer) buffer, offset, length);
            } catch (IllegalArgumentException e) {
                throw new ParseException(e.getMessage(), e);
            }
        }
        if (Temporal.KINDS.contains(type)) {
            return new Temporal(type, arg == Js.UNDEFINED ? "undefined" : toJsString(arg));
        }
        throw new ParseException("Unknown type " + type);
    }

    private static int toIndex(Object v) {
        if (v == null || Boolean.FALSE.equals(v)) {
            return 0;
        }
        if (Boolean.TRUE.equals(v)) {
            return 1;
        }
        if (isNumber(v)) {
            double d = ((Number) v).doubleValue();
            if (Double.isNaN(d)) {
                return 0;
            }
            double n = d < 0 ? Math.ceil(d) : Math.floor(d);
            if (n < 0 || n > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Invalid typed array length: " + Num.format(d));
            }
            return (int) n;
        }
        throw new IllegalArgumentException("Invalid typed array length");
    }

    private static String toJsString(Object v) {
        if (v instanceof String) {
            return (String) v;
        }
        if (v == null) {
            return "null";
        }
        if (v instanceof Boolean) {
            return v.toString();
        }
        if (isNumber(v)) {
            return Num.format((Number) v);
        }
        if (v instanceof List) {
            List<String> parts = new ArrayList<>();
            for (Object x : (List<?>) v) {
                parts.add(x == null ? "" : toJsString(x));
            }
            return String.join(",", parts);
        }
        return "[object Object]";
    }
}
