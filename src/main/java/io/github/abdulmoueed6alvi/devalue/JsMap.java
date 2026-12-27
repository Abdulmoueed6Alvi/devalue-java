package io.github.abdulmoueed6alvi.devalue;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An ordered map with JavaScript Map semantics: keys may be any value.
 * Strings, numbers, booleans, null, {@link Js#UNDEFINED} and bigints match by
 * value (NaN matches NaN, -0 matches 0, 1 matches 1.0); everything else,
 * lists and maps included, matches by identity, as in JavaScript.
 */
public final class JsMap implements Iterable<Map.Entry<Object, Object>> {
    private final LinkedHashMap<Key, Map.Entry<Object, Object>> entries = new LinkedHashMap<>();

    /** An empty map. */
    public JsMap() {
    }

    /** A map with the entries of a Java map, in its iteration order. */
    public static JsMap from(Map<?, ?> map) {
        JsMap out = new JsMap();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            out.set(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Sets a key, keeping its first place if it was there. */
    public JsMap set(Object key, Object value) {
        Object k = Key.normalize(key);
        Key id = Key.of(k);
        Map.Entry<Object, Object> old = entries.get(id);
        if (old != null) {
            old.setValue(value);
        } else {
            entries.put(id, new AbstractMap.SimpleEntry<>(k, value));
        }
        return this;
    }

    /** @return the value, or null when the key is missing */
    public Object get(Object key) {
        Map.Entry<Object, Object> e = entries.get(Key.of(key));
        return e == null ? null : e.getValue();
    }

    /** @return whether the key is there */
    public boolean has(Object key) {
        return entries.containsKey(Key.of(key));
    }

    /** @return whether the key was there */
    public boolean delete(Object key) {
        return entries.remove(Key.of(key)) != null;
    }

    /** Removes every entry. */
    public void clear() {
        entries.clear();
    }

    /** @return the number of entries */
    public int size() {
        return entries.size();
    }

    /** @return the keys, in order */
    public List<Object> keys() {
        List<Object> out = new ArrayList<>(entries.size());
        for (Map.Entry<Object, Object> e : entries.values()) {
            out.add(e.getKey());
        }
        return out;
    }

    /** @return the values, in order */
    public List<Object> values() {
        List<Object> out = new ArrayList<>(entries.size());
        for (Map.Entry<Object, Object> e : entries.values()) {
            out.add(e.getValue());
        }
        return out;
    }

    /** @return the entries as a Java LinkedHashMap (keys then compare with equals) */
    public Map<Object, Object> toMap() {
        Map<Object, Object> out = new LinkedHashMap<>();
        for (Map.Entry<Object, Object> e : entries.values()) {
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    @Override
    public Iterator<Map.Entry<Object, Object>> iterator() {
        return entries.values().iterator();
    }

    @Override
    public String toString() {
        return "JsMap" + entries.values();
    }
}
