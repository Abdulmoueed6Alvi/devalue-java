package io.github.abdulmoueed6alvi.devalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Compares this library with devalue 6.0.4, the JavaScript library it ports,
 * by running src/test/js/compat.mjs with Node. Skipped without node and
 * {@code npm ci} in src/test/js, unless DEVALUE_REQUIRE_JS=1.
 * DEVALUE_RANDOM_CASES and DEVALUE_RANDOM_START pick the random values.
 */
class CompatTest {
    /** The custom type the tests send both ways. */
    static final class Vector {
        final Object x;
        final Object y;

        Vector(Object x, Object y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Vector && Objects.equals(((Vector) o).x, x) && Objects.equals(((Vector) o).y, y);
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y);
        }
    }

    static final Map<String, Function<Object, Object>> REDUCERS =
        Map.of("Vector", v -> v instanceof Vector ? Arrays.asList(((Vector) v).x, ((Vector) v).y) : false);
    static final Map<String, Function<Object, Object>> REVIVERS =
        Map.of("Vector", xy -> new Vector(((List<?>) xy).get(0), ((List<?>) xy).get(1)));

    private static final String[] KEYS = {"a", "b", "x.y", "0", "7", "10", "01", "é", "", "$id", "<", "constructor"};
    private static final String[] STRINGS = {"", "hello", "<script>", "ü", "😀", "line\nbreak", "\"q\"", "\u2028\u2029", "\\", "\ud800"};

    private static int env(String name, int fallback) {
        String v = System.getenv(name);
        return v == null || v.isEmpty() ? fallback : Integer.parseInt(v);
    }

    private static String jsonList(List<String> texts) {
        List<String> quoted = new ArrayList<>();
        for (String t : texts) {
            quoted.add(JsonText.quoteJson(t));
        }
        return "[" + String.join(",", quoted) + "]";
    }

    private static String rewrite(String text) {
        try {
            return Devalue.stringify(Devalue.parse(text, REVIVERS), REDUCERS);
        } catch (ParseException e) {
            return null;
        }
    }

    @Test
    void javaRewritesJavaScriptOutputByteForByte() throws Exception {
        int cases = env("DEVALUE_RANDOM_CASES", 400);
        int start = env("DEVALUE_RANDOM_START", 0);
        List<?> fixtures = (List<?>) JsonText.parse(Node.compat("", "fixtures", Integer.toString(cases), Integer.toString(start)));
        List<String> texts = new ArrayList<>();
        for (Object f : fixtures) {
            texts.add((String) ((Map<?, ?>) f).get("text"));
        }
        List<?> expected = (List<?>) JsonText.parse(Node.compat(jsonList(texts), "roundtrip"));
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            String got = rewrite(texts.get(i));
            if (!Objects.equals(got, expected.get(i))) {
                failures.add(((Map<?, ?>) fixtures.get(i)).get("name") + "\n  text: " + texts.get(i) + "\n  js:   " + expected.get(i) + "\n  java: " + got);
            }
        }
        assertTrue(failures.isEmpty(), failures.size() + " of " + texts.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(3, failures.size()))));
    }

    @Test
    void handpickedValuesReadAsExpected() throws Exception {
        Map<String, String> byName = new LinkedHashMap<>();
        for (Object f : (List<?>) JsonText.parse(Node.compat("", "fixtures", "0"))) {
            byName.put((String) ((Map<?, ?>) f).get("name"), (String) ((Map<?, ?>) f).get("text"));
        }
        assertEquals(Instant.parse("2026-12-20T06:30:15.123Z"), Devalue.parse(byName.get("date")));
        assertEquals(JsDate.invalid(), Devalue.parse(byName.get("invalid-date")));
        Map<?, ?> cycle = (Map<?, ?>) Devalue.parse(byName.get("cycle"));
        assertSame(cycle, cycle.get("self"));
        List<?> root = (List<?>) Devalue.parse(byName.get("root-cycle"));
        assertSame(root, root.get(0));
        assertEquals(Arrays.asList(1, Js.HOLE, 3, Js.HOLE), Devalue.parse(byName.get("holes")));
        SparseArray sparse = (SparseArray) Devalue.parse(byName.get("sparse"));
        assertEquals(1000001, sparse.length());
        assertEquals("far", sparse.get(1000000));
        List<?> typed = (List<?>) Devalue.parse(byName.get("typed"));
        assertSame(((TypedArray) typed.get(0)).buffer(), ((TypedArray) typed.get(1)).buffer());
        assertEquals(new Vector(1, 2), ((List<?>) Devalue.parse(byName.get("vector"), REVIVERS)).get(0));
        assertSame(Js.UNDEFINED, Devalue.parse(byName.get("undefined-root")));
        assertEquals(-0.0, Devalue.parse(byName.get("negative-zero-root")));
        assertEquals(Arrays.asList(BigInteger.ONE, new BigInteger("-123456789012345678901234567890")), Devalue.parse(byName.get("bigints")));
        List<?> shared = (List<?>) Devalue.parse(byName.get("shared"));
        assertSame(shared.get(0), ((Map<?, ?>) shared.get(1)).get("y"));
    }

    private static Object pick(Random r, Object[] list) {
        return list[r.nextInt(list.length)];
    }

    private static Object randomValue(Random r, int depth, List<Object> pool) {
        if (!pool.isEmpty() && r.nextDouble() < 0.08) {
            return pool.get(r.nextInt(pool.size()));
        }
        if (depth <= 0 || r.nextDouble() < 0.45) {
            switch (r.nextInt(15)) {
                case 0:
                    return r.nextInt(2000) - 1000;
                case 1:
                    return (r.nextDouble() - 0.5) * Math.pow(10, r.nextInt(40) - 20);
                case 2:
                    return pick(r, new Object[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -0.0, 0.0,
                        9007199254740991L, 1e21, 5e-324, Long.MAX_VALUE, 3.5f});
                case 3:
                    return pick(r, STRINGS);
                case 4:
                    return Js.UNDEFINED;
                case 5:
                    return null;
                case 6:
                    return r.nextBoolean();
                case 7:
                    return pick(r, new Object[] {BigInteger.valueOf(r.nextInt(1000000)), new BigInteger("18446744073709551716"),
                        new BigInteger("-1180591620717411303424")});
                case 8:
                    return Instant.ofEpochMilli((long) (r.nextDouble() * 3e14) - 30000000000000L);
                case 9:
                    return pick(r, new Object[] {new JsRegExp("a.b", "g"), new JsRegExp("x/y", "i"), new JsRegExp(""),
                        new JsRegExp("[/]", "msu"), java.util.regex.Pattern.compile("^h.llo$", java.util.regex.Pattern.CASE_INSENSITIVE)});
                case 10:
                    return pick(r, new Object[] {new JsUrl("https://example.com/a%20b?x=1#f"), new UrlSearchParams("a=1&b=2"),
                        JsDate.invalid(), java.net.URI.create("https://example.com/x")});
                case 11: {
                    byte[] bytes = new byte[16];
                    for (int i = 0; i < 16; i++) {
                        bytes[i] = (byte) i;
                    }
                    ArrayBuffer buffer = new ArrayBuffer(bytes);
                    return pick(r, new Object[] {TypedArray.of("Float64Array", 0.1, Double.NaN),
                        TypedArray.of("BigInt64Array", BigInteger.valueOf(-5), BigInteger.valueOf(Long.MAX_VALUE)),
                        TypedArray.of("Int16Array", -2, 300), new TypedArray("Uint8Array", buffer, 4, 4),
                        new TypedArray("DataView", buffer, 2, 6), buffer});
                }
                case 12:
                    return new Boxed(pick(r, new Object[] {5, "s", true, BigInteger.valueOf(7), Double.NaN, -0.0}));
                case 13:
                    return new Vector(r.nextInt(10), pick(r, STRINGS));
                default:
                    return pick(r, KEYS);
            }
        }
        switch (r.nextInt(7)) {
            case 0: {
                List<Object> list = new ArrayList<>();
                pool.add(list);
                int n = r.nextInt(5);
                for (int i = 0; i < n; i++) {
                    list.add(r.nextDouble() < 0.8 ? randomValue(r, depth - 1, pool) : Js.HOLE);
                }
                return list;
            }
            case 1: {
                SparseArray sparse = new SparseArray(1 + r.nextInt(59));
                pool.add(sparse);
                sparse.set(r.nextInt((int) sparse.length()), randomValue(r, depth - 1, pool));
                return sparse;
            }
            case 2:
            case 3: {
                Map<String, Object> obj = r.nextDouble() < 0.15 ? new NullObject() : new LinkedHashMap<>();
                pool.add(obj);
                int n = r.nextInt(4);
                for (int i = 0; i < n; i++) {
                    obj.put((String) pick(r, KEYS), randomValue(r, depth - 1, pool));
                }
                return obj;
            }
            case 4: {
                JsSet set = new JsSet();
                pool.add(set);
                int n = r.nextInt(4);
                for (int i = 0; i < n; i++) {
                    set.add(randomValue(r, depth - 1, pool));
                }
                return set;
            }
            case 5: {
                JsMap map = new JsMap();
                pool.add(map);
                int n = r.nextInt(3);
                for (int i = 0; i < n; i++) {
                    map.set(randomValue(r, depth - 1, pool), randomValue(r, depth - 1, pool));
                }
                return map;
            }
            default:
                return new Vector(randomValue(r, depth - 1, pool), randomValue(r, depth - 1, pool));
        }
    }

    @Test
    void javaScriptReadsJavaOutput() throws Exception {
        int cases = env("DEVALUE_RANDOM_CASES", 400);
        int start = env("DEVALUE_RANDOM_START", 0);
        List<String> texts = new ArrayList<>();
        for (int i = start; i < start + cases; i++) {
            texts.add(Devalue.stringify(randomValue(new Random(i), 4, new ArrayList<>()), REDUCERS));
        }
        List<?> js = (List<?>) JsonText.parse(Node.compat(jsonList(texts), "roundtrip"));
        int unchanged = 0;
        List<String> failures = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            String ours = rewrite(texts.get(i));
            if (texts.get(i).equals(js.get(i))) {
                unchanged++;
            }
            if (js.get(i) == null || !js.get(i).equals(ours)) {
                failures.add("text: " + texts.get(i) + "\n  js:   " + js.get(i) + "\n  java: " + ours);
            }
        }
        assertTrue(failures.isEmpty(), failures.size() + " of " + texts.size() + " differ:\n" + String.join("\n", failures.subList(0, Math.min(3, failures.size()))));
        assertTrue(unchanged >= texts.size() * 0.95, "only " + unchanged + " unchanged");
    }
}
