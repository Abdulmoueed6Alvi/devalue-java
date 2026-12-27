package io.github.abdulmoueed6alvi.devalue;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A JavaScript URLSearchParams object, kept as its query string ({@code a=1&b=2}). */
public final class UrlSearchParams {
    private final String query;

    /** @param query the query string, without a leading {@code ?} */
    public UrlSearchParams(String query) {
        this.query = Objects.requireNonNull(query);
    }

    /** @return the query string */
    public String query() {
        return query;
    }

    /** @return the parameters as name/value pairs, in order (a name can repeat) */
    public List<Map.Entry<String, String>> pairs() {
        List<Map.Entry<String, String>> out = new ArrayList<>();
        for (String part : query.split("&")) {
            if (part.isEmpty()) {
                continue;
            }
            int eq = part.indexOf('=');
            String name = eq < 0 ? part : part.substring(0, eq);
            String value = eq < 0 ? "" : part.substring(eq + 1);
            out.add(Map.entry(URLDecoder.decode(name, StandardCharsets.UTF_8), URLDecoder.decode(value, StandardCharsets.UTF_8)));
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof UrlSearchParams && ((UrlSearchParams) o).query.equals(query);
    }

    @Override
    public int hashCode() {
        return query.hashCode();
    }

    @Override
    public String toString() {
        return query;
    }
}
