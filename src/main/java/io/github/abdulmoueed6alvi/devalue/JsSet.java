package io.github.abdulmoueed6alvi.devalue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;

/** An ordered set with JavaScript Set semantics (values match as {@link JsMap} keys do). */
public final class JsSet implements Iterable<Object> {
    private final LinkedHashMap<Key, Object> items = new LinkedHashMap<>();

    /** An empty set. */
    public JsSet() {
    }

    /** A set of these values, in order. */
    public static JsSet of(Object... values) {
        JsSet out = new JsSet();
        for (Object v : values) {
            out.add(v);
        }
        return out;
    }

    /** A set of a collection's values, in its iteration order. */
    public static JsSet from(Collection<?> values) {
        JsSet out = new JsSet();
        for (Object v : values) {
            out.add(v);
        }
        return out;
    }

    /** Adds a value unless it is there. */
    public JsSet add(Object value) {
        Object v = Key.normalize(value);
        items.putIfAbsent(Key.of(v), v);
        return this;
    }

    /** @return whether the value is there */
    public boolean has(Object value) {
        return items.containsKey(Key.of(value));
    }

    /** @return whether the value was there */
    public boolean delete(Object value) {
        return items.remove(Key.of(value)) != null;
    }

    /** Removes every value. */
    public void clear() {
        items.clear();
    }

    /** @return the number of values */
    public int size() {
        return items.size();
    }

    /** @return the values, in order */
    public List<Object> toList() {
        return new ArrayList<>(items.values());
    }

    @Override
    public Iterator<Object> iterator() {
        return items.values().iterator();
    }

    @Override
    public String toString() {
        return "JsSet" + items.values();
    }
}
