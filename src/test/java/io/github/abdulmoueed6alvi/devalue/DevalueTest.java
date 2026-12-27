package io.github.abdulmoueed6alvi.devalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class DevalueTest {
    enum Status { DRAFT }

    private static Map<String, Object> obj(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    @Test
    void readmeExample() {
        String text = Devalue.stringify(obj(
            "when", Instant.parse("2026-01-02T00:00:00Z"),
            "tags", JsSet.of("a", "b"),
            "views", new BigInteger("1180591620717411303424")));
        assertEquals("[{\"when\":1,\"tags\":2,\"views\":5},[\"Date\",\"2026-01-02T00:00:00.000Z\"],[\"Set\",3,4],\"a\",\"b\","
            + "[\"BigInt\",\"1180591620717411303424\"]]", text);
        Map<?, ?> value = (Map<?, ?>) Devalue.parse(text);
        assertEquals(Instant.parse("2026-01-02T00:00:00Z"), value.get("when"));
        assertTrue(((JsSet) value.get("tags")).has("a"));
        assertEquals(new BigInteger("1180591620717411303424"), value.get("views"));
    }

    @Test
    void primitives() {
        assertEquals("[null]", Devalue.stringify(null));
        assertEquals("[true]", Devalue.stringify(true));
        assertEquals("[42]", Devalue.stringify(42));
        assertEquals("[0.1]", Devalue.stringify(0.1));
        assertEquals("[1e+21]", Devalue.stringify(1e21));
        assertEquals("[5e-324]", Devalue.stringify(5e-324));
        assertEquals("[2]", Devalue.stringify(2.0));
        assertEquals("[3.5]", Devalue.stringify(3.5f));
        assertEquals("[0.1]", Devalue.stringify(0.1f), "a float is written as the shortest number that reads back as it");
        assertEquals("-1", Devalue.stringify(Js.UNDEFINED));
        assertEquals("-3", Devalue.stringify(Double.NaN));
        assertEquals("-4", Devalue.stringify(Double.POSITIVE_INFINITY));
        assertEquals("-5", Devalue.stringify(Double.NEGATIVE_INFINITY));
        assertEquals("-6", Devalue.stringify(-0.0));
        assertEquals("[[\"BigInt\",\"9007199254740993\"]]", Devalue.stringify(9007199254740993L));
        assertEquals("[9007199254740991]", Devalue.stringify(9007199254740991L));
        assertEquals("[\"\\u003C/script>\"]", Devalue.stringify("</script>"));
        assertEquals("[\"\\u2028\\u2029\"]", Devalue.stringify("\u2028\u2029"));
        assertEquals("[\"\\ud800\"]", Devalue.stringify("\ud800"));
        assertEquals("[\"😀\"]", Devalue.stringify("😀"));
        assertEquals("[\"c\"]", Devalue.stringify('c'));
    }

    @Test
    void numbersComeBackAsThePlainestType() {
        List<?> v = (List<?>) Devalue.parse("[[1,2,3,4],5,9007199254740991,1.5,9007199254740993]");
        assertEquals(5, v.get(0));
        assertEquals(9007199254740991L, v.get(1));
        assertEquals(1.5, v.get(2));
        assertEquals(9007199254740992.0, v.get(3));
    }

    @Test
    void collections() {
        assertEquals("[[1,2],10,20]", Devalue.stringify(Arrays.asList(10, 20)));
        assertEquals("[[1,2],10,20]", Devalue.stringify(new int[] {10, 20}));
        assertEquals("[[1,2],\"a\",\"b\"]", Devalue.stringify(new String[] {"a", "b"}));
        assertEquals("[[]]", Devalue.stringify(new ArrayList<>()));
        assertEquals("[{}]", Devalue.stringify(new LinkedHashMap<>()));
        assertEquals("[{\"2\":1,\"10\":2,\"b\":3},\"y\",\"x\",\"z\"]", Devalue.stringify(obj("b", "z", "10", "x", "2", "y")));
        assertEquals("[[1,-2,2],1,3]", Devalue.stringify(Arrays.asList(1, Js.HOLE, 3)));
        assertEquals("[[-7,4,3,1],\"x\"]", Devalue.stringify(Arrays.asList(Js.HOLE, Js.HOLE, Js.HOLE, "x")));
        Map<Object, Object> numberKeys = new LinkedHashMap<>();
        numberKeys.put(1, "one");
        assertEquals("[[\"Map\",1,2],1,\"one\"]", Devalue.stringify(numberKeys), "a map with other keys becomes a Map");
        assertEquals("[[\"Set\",1],\"a\"]", Devalue.stringify(new LinkedHashSet<>(List.of("a"))));
        assertEquals("[\"DRAFT\"]", Devalue.stringify(Status.DRAFT));
    }

    @Test
    void repeatedValuesAreWrittenOnce() {
        List<String> tags = Arrays.asList("x");
        assertEquals("[[1,1],[2],\"x\"]", Devalue.stringify(Arrays.asList(tags, tags)));
        assertEquals("[[1,1],2]", Devalue.stringify(Arrays.asList(2, 2.0)));
        Map<String, Object> cyclic = obj("name", "c");
        cyclic.put("self", cyclic);
        String text = Devalue.stringify(cyclic);
        assertEquals("[{\"name\":1,\"self\":0},\"c\"]", text);
        Map<?, ?> back = (Map<?, ?>) Devalue.parse(text);
        assertSame(back, back.get("self"));
    }

    @Test
    void dates() {
        assertEquals("[[\"Date\",\"2026-12-20T06:30:15.123Z\"]]",
            Devalue.stringify(OffsetDateTime.of(2026, 12, 20, 11, 30, 15, 123456789, ZoneOffset.ofHours(5))));
        assertEquals("[[\"Date\",\"1970-01-01T00:00:01.000Z\"]]", Devalue.stringify(new Date(1000)));
        assertEquals("[[\"Date\",\"+010000-01-01T00:00:00.000Z\"]]", Devalue.stringify(Instant.parse("+10000-01-01T00:00:00Z")));
        assertEquals("[[\"Date\",\"-000001-06-01T00:00:00.000Z\"]]", Devalue.stringify(Devalue.parse("[[\"Date\",\"-000001-06-01T00:00:00.000Z\"]]")));
        assertEquals(JsDate.invalid(), Devalue.parse("[[\"Date\",\"\"]]"));
        assertEquals(JsDate.invalid(), Devalue.parse("[[\"Date\",\"2026-02-30T00:00:00.000Z\"]]"));
        assertEquals(Instant.parse("2026-01-01T05:00:00Z"), Devalue.parse("[[\"Date\",\"2026-01-01T10:00:00+05:00\"]]"));
        assertEquals(Instant.parse("1969-12-31T23:59:59.999Z"), Devalue.parse("[[\"Date\",\"1969-12-31T23:59:59.999Z\"]]"));
    }

    @Test
    void mapsAndSets() {
        Object key = new Object();
        JsMap map = new JsMap().set(key, "object").set("1", "string").set(1, "number").set(-0.0, "zero").set(Double.NaN, "nan");
        assertEquals("number", map.get(1.0));
        assertEquals("number", map.get(1L));
        assertEquals("zero", map.get(0));
        assertEquals("nan", map.get(Double.NaN));
        assertEquals("object", map.get(key));
        assertNull(map.get(new Object()));
        assertEquals(5, map.size());
        JsSet set = JsSet.of(1, 1.0, "a", new ArrayList<>(), new ArrayList<>());
        assertEquals(4, set.size(), "lists match by identity, as arrays do in JavaScript");
        assertTrue(map.delete("1"));
        assertFalse(map.has("1"));
        JsMap back = (JsMap) Devalue.parse("[[\"Map\",1,2,3,4],{},\"o\",[],\"a\"]");
        assertInstanceOf(Map.class, back.keys().get(0));
    }

    @Test
    void specialTypes() {
        Object[][] cases = {
            {"[[\"RegExp\",\"a\\\\/b\",\"gi\"]]", new JsRegExp("a/b", "ig")},
            {"[[\"RegExp\",\"(?:)\"]]", new JsRegExp("")},
            {"[[\"URL\",\"https://example.com/a%20b\"]]", new JsUrl("https://example.com/a%20b")},
            {"[[\"URLSearchParams\",\"a=1&b=2\"]]", new UrlSearchParams("a=1&b=2")},
            {"[[\"Object\",1],5]", new Boxed(5)},
            {"[[\"Object\",1],[\"BigInt\",\"7\"]]", new Boxed(BigInteger.valueOf(7))},
            {"[[\"Temporal.PlainDate\",\"2026-12-27\"]]", new Temporal("Temporal.PlainDate", "2026-12-27")},
            {"[[\"ArrayBuffer\",\"AQID\"]]", new ArrayBuffer(new byte[] {1, 2, 3})},
            {"[[\"null\",\"a\",1],2]", new NullObject(Map.of("a", 2))},
        };
        for (Object[] c : cases) {
            assertEquals(c[0], Devalue.stringify(c[1]));
            assertEquals(c[1], Devalue.parse((String) c[0]), (String) c[0]);
        }
        assertEquals("[[\"URL\",\"https://example.com/x\"]]", Devalue.stringify(java.net.URI.create("https://example.com/x")));
        assertEquals("[[\"RegExp\",\"^h.llo$\",\"i\"]]", Devalue.stringify(Pattern.compile("^h.llo$", Pattern.CASE_INSENSITIVE)));
        assertTrue(((JsRegExp) Devalue.parse("[[\"RegExp\",\"^h.llo$\",\"i\"]]")).toPattern().matcher("HELLO").matches());
        assertEquals(List.of(Map.entry("a", "1"), Map.entry("q", "hello world")), new UrlSearchParams("a=1&q=hello+world").pairs());
    }

    @Test
    void typedArrays() {
        TypedArray floats = TypedArray.of("Float32Array", 1.5, -2);
        assertEquals("[[\"Float32Array\",1],[\"ArrayBuffer\",\"AADAPwAAAMA=\"]]", Devalue.stringify(floats));
        assertEquals(List.of(1.5, -2.0), ((TypedArray) Devalue.parse(Devalue.stringify(floats))).toList());
        ArrayBuffer buffer = new ArrayBuffer(8);
        String text = Devalue.stringify(List.of(new TypedArray("Uint8Array", buffer, 2, 4), new TypedArray("Float64Array", buffer)));
        assertEquals("[[1,3],[\"Uint8Array\",2,2,4],[\"ArrayBuffer\",\"AAAAAAAAAAA=\"],[\"Float64Array\",2]]", text);
        List<?> back = (List<?>) Devalue.parse(text);
        assertSame(((TypedArray) back.get(0)).buffer(), ((TypedArray) back.get(1)).buffer());
        assertEquals(List.of(BigInteger.valueOf(-1), BigInteger.valueOf(Long.MAX_VALUE)),
            TypedArray.of("BigInt64Array", -1L, Long.MAX_VALUE).toList());
        assertEquals(List.of(new BigInteger("18446744073709551615")),
            TypedArray.of("BigUint64Array", new BigInteger("18446744073709551615")).toList());
        assertEquals(List.of(-2, 300), TypedArray.of("Int16Array", -2, 300).toList());
        assertEquals(List.of(4294967295L), TypedArray.of("Uint32Array", 4294967295L).toList());
        assertEquals(List.of(1.5, -0.0, Double.POSITIVE_INFINITY), TypedArray.of("Float16Array", 1.5, -0.0, Double.POSITIVE_INFINITY).toList());
        assertEquals(List.of(0, 255), TypedArray.of("Uint8ClampedArray", -5, 300).toList());
        assertThrows(IllegalArgumentException.class, () -> new TypedArray("Float64Array", new ArrayBuffer(3)));
    }

    @Test
    void sparseArrays() {
        SparseArray sparse = new SparseArray(1000000).set(999999, "far");
        assertEquals("[[-7,1000000,999999,1],\"far\"]", Devalue.stringify(sparse));
        SparseArray back = (SparseArray) Devalue.parse("[[-7,4294967295,7,1],\"x\"]");
        assertEquals(4294967295L, back.length());
        assertEquals("x", back.get(7));
        assertSame(Js.HOLE, back.get(8));
    }

    @ParameterizedTest
    @CsvSource({"0xff,255", "' -012 ',-12", "'',0", "0b101,5", "0o17,15"})
    void bigintText(String text, String expected) {
        assertEquals(new BigInteger(expected), Num.bigint(text));
    }

    @Test
    void customTypes() {
        String text = Devalue.stringify(new CompatTest.Vector(1, 2), CompatTest.REDUCERS);
        assertEquals("[[\"Vector\",1],[2,3],1,2]", text);
        assertEquals(new CompatTest.Vector(1, 2), Devalue.parse(text, CompatTest.REVIVERS));
        Map<String, Function<Object, Object>> revivers = Map.of("Date", iso -> "date:" + iso);
        assertEquals("date:2026-01-01T00:00:00.000Z", Devalue.parse("[[\"Date\",\"2026-01-01T00:00:00.000Z\"]]", revivers));
    }

    @Test
    void errorsSayWhere() {
        DevalueException e = assertThrows(DevalueException.class,
            () -> Devalue.stringify(obj("users", List.of(obj("name", "a", "avatar", new java.util.Random())))));
        assertEquals("Cannot stringify arbitrary non-POJOs", e.getMessage());
        assertEquals(".users[0].avatar", e.path());
        assertInstanceOf(java.util.Random.class, e.value());
        Function<Object, Object> fn = x -> x;
        e = assertThrows(DevalueException.class, () -> Devalue.stringify(new JsMap().set("k", obj("x-y", fn))));
        assertEquals("Cannot stringify a function", e.getMessage());
        assertEquals(".get(\"k\")[\"x-y\"]", e.path());
        assertThrows(DevalueException.class, () -> Devalue.stringify(obj("__proto__", 1)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "[]|Invalid input",
        "5|Invalid input",
        "{}|Invalid input",
        "[[1]]|Invalid input",
        "[{\"__proto__\":1},2]|Cannot parse an object with a `__proto__` property",
        "[[\"null\",\"__proto__\",0]]|Cannot parse an object with a `__proto__` property",
        "[[\"null\",1,0]]|Cannot parse an object with a non-string key",
        "[[\"Nope\",1]]|Unknown type Nope",
        "[[\"ArrayBuffer\",1]]|Invalid ArrayBuffer encoding",
        "[[\"Uint8Array\",1],\"x\"]|Invalid input",
        "[[\"Object\",1],{}]|Invalid input",
        "[[\"Vector\",0]]|Invalid circular reference",
        "[[-7,-1]]|Invalid input",
        "[[-7,2,5,0]]|Invalid input",
        "[1,|invalid JSON at offset 3: unexpected end",
        "[[\"RegExp\",\"a\",\"gg\"]]|Invalid flags supplied to RegExp constructor 'gg'",
        "[[\"BigInt\",\"1.5\"]]|Cannot convert 1.5 to a BigInt",
    })
    void refusesBadInput(String text, String message) {
        ParseException e = assertThrows(ParseException.class, () -> Devalue.parse(text, CompatTest.REVIVERS));
        assertEquals(message, e.getMessage());
    }

    @Test
    void sentinelsAndOddIndexes() {
        assertEquals(Arrays.asList(Js.UNDEFINED, Js.UNDEFINED), Devalue.parse("[[-1,-8]]"));
        assertEquals(-0.0, ((Boxed) Devalue.parse("[[\"Object\",-6]]")).value());
        assertEquals(List.of("x"), Devalue.parse("[[1.0],\"x\"]"));
    }

    @Test
    void unflattenTakesParsedJson() {
        Object data = JsonText.parse("[{\"post\":1},{\"title\":2},\"Hi\"]");
        assertEquals("Hi", ((Map<?, ?>) ((Map<?, ?>) Devalue.unflatten(data)).get("post")).get("title"));
    }

    @Test
    void deepNesting() {
        for (int depth : new int[] {1_000, 50_000}) {
            Object value = new ArrayList<>();
            for (int i = 0; i < depth; i++) {
                value = List.of(value);
            }
            String text = Devalue.stringify(value);
            assertEquals(text, Devalue.stringify(Devalue.parse(text)));
        }
    }

    @Test
    void deepNestingPassesOnErrors() {
        Object value = Map.of("bad", new Object());
        for (int i = 0; i < 2_000; i++) {
            value = List.of(value);
        }
        Object deep = value;
        assertThrows(DevalueException.class, () -> Devalue.stringify(deep));
    }
}
