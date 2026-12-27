package io.github.abdulmoueed6alvi.devalue;

import java.util.Arrays;

/** A JavaScript ArrayBuffer: raw bytes that typed arrays can share. */
public final class ArrayBuffer {
    private byte[] bytes;

    /** @param bytes the bytes (not copied) */
    public ArrayBuffer(byte[] bytes) {
        this.bytes = bytes;
    }

    /** @param length the number of zero bytes */
    public ArrayBuffer(int length) {
        this(new byte[length]);
    }

    /** @return the bytes themselves (not a copy), so views see changes */
    public byte[] bytes() {
        return bytes;
    }

    /** @return the length in bytes */
    public int byteLength() {
        return bytes.length;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ArrayBuffer && Arrays.equals(((ArrayBuffer) o).bytes, bytes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(bytes);
    }

    @Override
    public String toString() {
        return "ArrayBuffer(" + bytes.length + " bytes)";
    }
}
