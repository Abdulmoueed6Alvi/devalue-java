package io.github.abdulmoueed6alvi.devalue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * A JavaScript array with a length and only some slots filled, such as
 * {@code a = []; a[1000000] = "far"}. devalue sends very sparse arrays this
 * way; the declared length never allocates memory.
 */
public final class SparseArray {
    /** The largest JavaScript array length. */
    public static final long MAX_LENGTH = 4294967295L;

    private long length;
    private final TreeMap<Long, Object> items = new TreeMap<>();

    /** @param length the array's length */
    public SparseArray(long length) {
        if (length < 0 || length > MAX_LENGTH) {
            throw new IllegalArgumentException("invalid array length " + length);
        }
        this.length = length;
    }

    /** @return the array's length */
    public long length() {
        return length;
    }

    /** @return the filled slots, index to value, in index order (a live view) */
    public Map<Long, Object> items() {
        return items;
    }

    /** @return the value at an index, or {@link Js#HOLE} */
    public Object get(long index) {
        return items.containsKey(index) ? items.get(index) : Js.HOLE;
    }

    /** Fills a slot (growing the length if needed). */
    public SparseArray set(long index, Object value) {
        if (index < 0 || index > MAX_LENGTH - 1) {
            throw new IllegalArgumentException("invalid array index " + index);
        }
        items.put(index, value);
        if (index >= length) {
            length = index + 1;
        }
        return this;
    }

    /** @return the whole array with {@link Js#HOLE} in empty slots (mind the memory for long arrays) */
    public List<Object> toList() {
        if (length > Integer.MAX_VALUE - 8) {
            throw new IllegalStateException("too long for a list: " + length);
        }
        List<Object> out = new ArrayList<>((int) length);
        for (long i = 0; i < length; i++) {
            out.add(get(i));
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SparseArray && ((SparseArray) o).length == length && ((SparseArray) o).items.equals(items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(length, items);
    }

    @Override
    public String toString() {
        return "SparseArray(length=" + length + ", " + items + ")";
    }
}
