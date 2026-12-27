import io.github.abdulmoueed6alvi.devalue.Devalue;
import io.github.abdulmoueed6alvi.devalue.JsSet;
import java.math.BigInteger;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the data a SvelteKit page loads, the way the browser does, and
 * writes page data for a SvelteKit front end from Java.
 *
 * SvelteKit serves a page's load data at {@code <page>/__data.json}; each
 * node's "data" is a devalue payload inside ordinary JSON. This runs on the
 * payload of a saved response, without a network call:
 *
 *     mvn -q compile && java -cp target/classes examples/SvelteKitData.java
 */
public class SvelteKitData {
    public static void main(String[] args) {
        // the "data" of one node of a saved __data.json response
        String data = "[{\"post\":1},{\"id\":2,\"title\":3,\"published\":4,\"tags\":5},[\"BigInt\",\"1\"],\"Hi\","
            + "[\"Date\",\"2026-12-02T10:00:00.000Z\"],[\"Set\",6,7],\"svelte\",\"java\"]";
        Map<?, ?> post = (Map<?, ?>) ((Map<?, ?>) Devalue.parse(data)).get("post");
        BigInteger id = (BigInteger) post.get("id");
        Instant published = (Instant) post.get("published");
        List<Object> tags = ((JsSet) post.get("tags")).toList();
        System.out.println(post.get("title") + " " + id + " " + published + " " + tags);

        // And the other way: data for a SvelteKit front end from a Java backend.
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("id", BigInteger.TWO);
        page.put("tags", JsSet.of("new"));
        System.out.println(Devalue.stringify(Map.of("post", page)));
    }
}
