package io.github.abdulmoueed6alvi.devalue;

/**
 * JavaScript values Java has no word for.
 *
 * <ul>
 *   <li>{@link #UNDEFINED} is JavaScript's {@code undefined} ({@code null} stands for {@code null}).</li>
 *   <li>{@link #HOLE} is an empty slot in an array, as in {@code [1, , 3]}.</li>
 * </ul>
 */
public enum Js {
    /** JavaScript's {@code undefined}. */
    UNDEFINED,
    /** An empty array slot. */
    HOLE
}
