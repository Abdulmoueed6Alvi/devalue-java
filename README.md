# devalue for Java

Read and write [devalue](https://github.com/sveltejs/devalue) payloads on the JVM.

devalue is the serializer SvelteKit uses for page data (`__data.json`), form
actions and server-rendered pages. It keeps what JSON loses: dates, `Map`,
`Set`, `bigint`, `undefined`, `NaN`, typed arrays, and repeated or circular
references. Its output looks like this:

```json
[{"post":1},{"id":2,"title":3,"published":4,"tags":5},["BigInt","1"],"Hi",
 ["Date","2026-12-02T10:00:00.000Z"],["Set",6,7],"svelte","java"]
```

This library reads that into Java values and writes it from them, and its
output is **the same text devalue writes**, byte for byte. Use it to send data
from a Spring, Quarkus or plain Java backend to a SvelteKit front end, or to
read a SvelteKit app's data from Java.

- devalue 6 format: `stringify`, `parse` and `unflatten`
- Repeated and circular values stay one Java object, both ways
- Custom types through reducers and revivers, as in devalue
- No dependencies, Java 11 or newer

## Install

From [JitPack](https://jitpack.io/#Abdulmoueed6Alvi/devalue-java) (no account needed). Maven:

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependency>
  <groupId>com.github.Abdulmoueed6Alvi</groupId>
  <artifactId>devalue-java</artifactId>
  <version>v0.1.0</version>
</dependency>
```

Gradle: add `maven { url = uri("https://jitpack.io") }` to `repositories`, then
`implementation("com.github.Abdulmoueed6Alvi:devalue-java:v0.1.0")`.

Maven Central (`io.github.abdulmoueed6alvi:devalue`) is planned.

## Use

```java
Map<String, Object> data = new LinkedHashMap<>();
data.put("when", Instant.parse("2026-01-02T00:00:00Z"));
data.put("tags", JsSet.of("a", "b"));
data.put("views", new BigInteger("1180591620717411303424"));

String text = Devalue.stringify(data);
// [{"when":1,"tags":2,"views":5},["Date","2026-01-02T00:00:00.000Z"],["Set",3,4],"a","b",
//  ["BigInt","1180591620717411303424"]]

Map<?, ?> value = (Map<?, ?>) Devalue.parse(text);
Instant when = (Instant) value.get("when");
boolean hasA = ((JsSet) value.get("tags")).has("a");   // true
```

`Devalue.unflatten` takes JSON that is already parsed into maps and lists,
such as a node's `data` in a SvelteKit `__data.json` response read with
Jackson or Gson. `examples/SvelteKitData.java` reads a saved payload and
writes one.

## Types

| JavaScript               | Java, writing                                          | Java, reading                    |
|--------------------------|--------------------------------------------------------|----------------------------------|
| plain object             | `Map` with string keys, a record                       | `LinkedHashMap<String, Object>`  |
| array                    | `List`, other `Collection`, Java arrays                | `ArrayList<Object>`              |
| number                   | any `Number`                                           | `Integer`, `Long` or `Double`    |
| `undefined`              | `Js.UNDEFINED`                                         | `Js.UNDEFINED`                   |
| array holes              | `Js.HOLE` in a list                                    | `Js.HOLE`                        |
| very sparse array        | `SparseArray`                                          | `SparseArray`                    |
| `NaN`, `±Infinity`, `-0` | `Double`                                               | `Double`                         |
| `bigint`                 | `BigInteger`, a `Long` beyond ±(2⁵³−1)                 | `BigInteger`                     |
| `Date`                   | `Instant`, `Date`, `OffsetDateTime`, `ZonedDateTime`   | `Instant`                        |
| invalid `Date`           | `JsDate.invalid()`                                     | `JsDate`                         |
| `Map`                    | `JsMap`, a `Map` with other keys                       | `JsMap`                          |
| `Set`                    | `JsSet`, any `java.util.Set`                           | `JsSet`                          |
| `RegExp`                 | `JsRegExp`, `java.util.regex.Pattern`                  | `JsRegExp`                       |
| `URL`, `URLSearchParams` | `JsUrl`, `URI`, `URL`, `UrlSearchParams`               | `JsUrl`, `UrlSearchParams`       |
| boxed `Object(5)`        | `Boxed`                                                | `Boxed`                          |
| `Object.create(null)`    | `NullObject` (a `LinkedHashMap`)                       | `NullObject`                     |
| typed arrays, `DataView` | `TypedArray`                                           | `TypedArray`                     |
| `ArrayBuffer`            | `ArrayBuffer`                                          | `ArrayBuffer`                    |
| `Temporal.*`             | `Temporal`                                             | `Temporal`                       |

All classes are in `io.github.abdulmoueed6alvi.devalue`. An enum is written as
its name and a `Character` as a string. Records (Java 16+) are written as
objects of their components. Any other object needs a reducer (below), or
`stringify` throws a `DevalueException` whose `path()` says where it was
(`.users[0].avatar`). A lambda or other function gives "Cannot stringify a
function", as in devalue.

- Whole numbers come back as `Integer` when they fit, `Long` up to 2⁵³−1 and
  `Double` otherwise. A `Float` is written as its shortest decimal (`0.1f`
  becomes `0.1`).
- `JsMap` and `JsSet` keep insertion order and match keys as JavaScript does:
  strings, numbers (`1` matches `1.0`), booleans, `null`, `Js.UNDEFINED` and
  bigints by value (`NaN` matches `NaN`, `-0` matches `0`), everything else,
  lists and maps included, by identity.
- `TypedArray.of("Float32Array", 1.5, 2)` makes one; `toList()` reads the
  numbers and `bytes()` the bytes. Two views of one `ArrayBuffer` still share
  it after a round trip.
- `JsRegExp` keeps JavaScript's source and flags; `toPattern()` compiles it as
  a `java.util.regex.Pattern` (best effort: the flags `i`, `m`, `s` and `u`
  carry over, the syntax is not translated).

## Custom types

Reducers and revivers work as in devalue. Use a `LinkedHashMap` when you have
several, since they are tried in the map's order.

```java
record Vector(double x, double y) {}

String text = Devalue.stringify(new Vector(1, 2),
    Map.of("Vector", v -> v instanceof Vector ? List.of(((Vector) v).x(), ((Vector) v).y()) : false));
// [["Vector",1],[2,3],1,2]

Vector back = (Vector) Devalue.parse(text,
    Map.of("Vector", xy -> new Vector(((Number) ((List<?>) xy).get(0)).doubleValue(),
                                      ((Number) ((List<?>) xy).get(1)).doubleValue())));
```

A reducer returns something truthy (as JavaScript sees it) for values of its
type and something falsy otherwise.

## Safety

- The output is safe inside a `<script>` tag: `<`, U+2028 and U+2029 are
  escaped, as devalue does.
- `parse` refuses `__proto__` keys and invalid structure with devalue's
  messages ("Invalid input"), and a sparse array's declared length never
  allocates memory.
- Deeply nested values don't overflow the stack: past 128 levels the work
  goes on in helper threads with their own stacks, so depth is limited by
  memory only.

## Compatibility

- Format: devalue 6. `uneval`, which writes JavaScript source, and the async
  and custom-operation options are not included.
- Tested against devalue 6.0.4 on Node 22: 40,000 random values written by
  JavaScript (holes, sparse arrays, typed array views, boxed values,
  null-prototype objects, odd keys, lone surrogates, shared and circular
  references, custom types) are read and rewritten by Java byte for byte, and
  40,000 random values written by Java are read by JavaScript and rewritten
  the same way.
- Dates in local time (no `Z` or offset) and other date texts JavaScript
  would guess at come back as `JsDate`, unchanged; devalue itself always
  writes UTC.
- `Temporal` values are kept as text (Node 22 has no `Temporal` to check them).

## Development

```sh
cd src/test/js && npm ci && cd ../../..   # devalue 6.0.4, for the comparison tests
mvn test
```

The comparison tests are skipped when Node.js or devalue are missing;
`DEVALUE_REQUIRE_JS=1` makes that an error, `DEVALUE_RANDOM_CASES=4000` runs
more random values and `DEVALUE_RANDOM_START` picks the first one.

## License

MIT. This is a port of devalue, also MIT licensed; see `LICENSE`.
