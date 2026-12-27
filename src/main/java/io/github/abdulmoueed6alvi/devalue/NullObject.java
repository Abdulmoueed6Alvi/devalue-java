package io.github.abdulmoueed6alvi.devalue;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An object made with {@code Object.create(null)}. Use it like any map with
 * string keys; devalue writes it with its own tag so JavaScript gets a
 * prototype-less object back.
 */
public class NullObject extends LinkedHashMap<String, Object> {
    private static final long serialVersionUID = 1L;

    /** An empty one. */
    public NullObject() {
    }

    /** @param entries the properties to copy */
    public NullObject(Map<String, ?> entries) {
        super(entries);
    }
}
