package io.github.abdulmoueed6alvi.devalue;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A typed array ({@code Uint8Array}, {@code Float64Array}, ...) or
 * {@code DataView}: a view of {@link #length()} elements of an
 * {@link ArrayBuffer}, starting at {@link #byteOffset()}. Two views of one
 * buffer still share it after a round trip.
 *
 * <p>{@code TypedArray.of("Float32Array", 1.5, 2)} makes one with its own
 * buffer; {@link #toList()} reads the numbers (little-endian, as JavaScript
 * does on every common machine).
 */
public final class TypedArray {
    /** Bytes per element for each kind. */
    public static final Map<String, Integer> KINDS;

    static {
        Map<String, Integer> k = new LinkedHashMap<>();
        for (String n : Arrays.asList("Int8Array", "Uint8Array", "Uint8ClampedArray", "DataView")) {
            k.put(n, 1);
        }
        for (String n : Arrays.asList("Int16Array", "Uint16Array", "Float16Array")) {
            k.put(n, 2);
        }
        for (String n : Arrays.asList("Int32Array", "Uint32Array", "Float32Array")) {
            k.put(n, 4);
        }
        for (String n : Arrays.asList("Float64Array", "BigInt64Array", "BigUint64Array")) {
            k.put(n, 8);
        }
        KINDS = java.util.Collections.unmodifiableMap(k);
    }

    private final String kind;
    private final ArrayBuffer buffer;
    private final int byteOffset;
    private final int length;

    /**
     * Like {@code new Float64Array(buffer, byteOffset, length)}; for a
     * DataView the length is in bytes.
     *
     * @param length the number of elements, or {@code null} for the rest of the buffer
     * @throws IllegalArgumentException as JavaScript throws a RangeError
     */
    public TypedArray(String kind, ArrayBuffer buffer, int byteOffset, Integer length) {
        Integer size = KINDS.get(kind);
        if (size == null) {
            throw new IllegalArgumentException("unknown typed array kind: " + kind);
        }
        if (byteOffset < 0 || byteOffset % size != 0) {
            throw new IllegalArgumentException("start offset of " + kind + " should be a multiple of " + size);
        }
        int total = buffer.byteLength();
        int n;
        if (length == null) {
            int rest = total - byteOffset;
            if (rest < 0 || rest % size != 0) {
                throw new IllegalArgumentException("byte length of " + kind + " should be a multiple of " + size);
            }
            n = rest / size;
        } else {
            n = length;
        }
        if (n < 0 || (long) byteOffset + (long) n * size > total) {
            throw new IllegalArgumentException("Invalid typed array length: " + n);
        }
        this.kind = kind;
        this.buffer = buffer;
        this.byteOffset = byteOffset;
        this.length = n;
    }

    /** A view of the whole buffer. */
    public TypedArray(String kind, ArrayBuffer buffer) {
        this(kind, buffer, 0, null);
    }

    /** A typed array with its own buffer holding these numbers (BigIntegers or longs for the 64-bit kinds). */
    public static TypedArray of(String kind, Object... values) {
        Integer size = KINDS.get(kind);
        if (size == null) {
            throw new IllegalArgumentException("unknown typed array kind: " + kind);
        }
        ByteBuffer b = ByteBuffer.allocate(values.length * size).order(ByteOrder.LITTLE_ENDIAN);
        for (Object v : values) {
            Number n = (Number) v;
            switch (kind) {
                case "Float32Array":
                    b.putFloat(n.floatValue());
                    break;
                case "Float64Array":
                    b.putDouble(n.doubleValue());
                    break;
                case "Float16Array":
                    b.putShort((short) Half.fromDouble(n.doubleValue()));
                    break;
                case "BigInt64Array":
                case "BigUint64Array":
                    b.putLong(n instanceof BigInteger ? ((BigInteger) n).longValue() : n.longValue());
                    break;
                case "Uint8ClampedArray":
                    b.put((byte) Math.max(0, Math.min(255, Math.round(n.doubleValue()))));
                    break;
                default:
                    long x = n.longValue();
                    if (size == 1) {
                        b.put((byte) x);
                    } else if (size == 2) {
                        b.putShort((short) x);
                    } else {
                        b.putInt((int) x);
                    }
            }
        }
        return new TypedArray(kind, new ArrayBuffer(b.array()));
    }

    /** @return the kind, such as {@code Float64Array} */
    public String kind() {
        return kind;
    }

    /** @return the buffer this views */
    public ArrayBuffer buffer() {
        return buffer;
    }

    /** @return where the view starts, in bytes */
    public int byteOffset() {
        return byteOffset;
    }

    /** @return the number of elements (bytes for a DataView) */
    public int length() {
        return length;
    }

    /** @return the length in bytes */
    public int byteLength() {
        return length * KINDS.get(kind);
    }

    /** @return a copy of the bytes the view covers */
    public byte[] bytes() {
        return Arrays.copyOfRange(buffer.bytes(), byteOffset, byteOffset + byteLength());
    }

    /**
     * @return the elements: Integer for 8-, 16- and 32-bit kinds (Long for
     *     Uint32Array), Double for float kinds, BigInteger for the 64-bit
     *     integer kinds; bytes (0-255) for a DataView
     */
    public List<Object> toList() {
        ByteBuffer b = ByteBuffer.wrap(buffer.bytes(), byteOffset, byteLength()).order(ByteOrder.LITTLE_ENDIAN);
        List<Object> out = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            switch (kind) {
                case "Int8Array":
                    out.add((int) b.get());
                    break;
                case "Uint8Array":
                case "Uint8ClampedArray":
                case "DataView":
                    out.add(b.get() & 0xFF);
                    break;
                case "Int16Array":
                    out.add((int) b.getShort());
                    break;
                case "Uint16Array":
                    out.add(b.getShort() & 0xFFFF);
                    break;
                case "Float16Array":
                    out.add(Half.toDouble(b.getShort() & 0xFFFF));
                    break;
                case "Int32Array":
                    out.add(b.getInt());
                    break;
                case "Uint32Array":
                    out.add(b.getInt() & 0xFFFFFFFFL);
                    break;
                case "Float32Array":
                    out.add((double) b.getFloat());
                    break;
                case "Float64Array":
                    out.add(b.getDouble());
                    break;
                case "BigInt64Array":
                    out.add(BigInteger.valueOf(b.getLong()));
                    break;
                default:
                    long v = b.getLong();
                    BigInteger big = BigInteger.valueOf(v);
                    out.add(v < 0 ? big.add(BigInteger.ONE.shiftLeft(64)) : big);
            }
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TypedArray && ((TypedArray) o).kind.equals(kind) && Arrays.equals(((TypedArray) o).bytes(), bytes());
    }

    @Override
    public int hashCode() {
        return kind.hashCode() * 31 + Arrays.hashCode(bytes());
    }

    @Override
    public String toString() {
        return kind + toList();
    }

    /** IEEE 754 half precision, which Java 11 has no built-in conversion for. */
    static final class Half {
        private Half() {
        }

        static double toDouble(int bits) {
            double sign = (bits & 0x8000) != 0 ? -1 : 1;
            int exp = (bits >> 10) & 0x1F;
            int frac = bits & 0x3FF;
            if (exp == 0) {
                return sign * frac * Math.pow(2, -24);
            }
            if (exp == 31) {
                return frac == 0 ? sign * Double.POSITIVE_INFINITY : Double.NaN;
            }
            return sign * (1 + frac / 1024.0) * Math.pow(2, exp - 15);
        }

        static int fromDouble(double value) {
            if (Double.isNaN(value)) {
                return 0x7E00;
            }
            int sign = (value < 0 || (value == 0 && 1 / value < 0)) ? 0x8000 : 0;
            double abs = Math.abs(value);
            if (abs >= 65520.0) {
                return sign | 0x7C00;
            }
            if (abs < Math.pow(2, -14)) {
                return sign | (int) Math.rint(abs / Math.pow(2, -24));
            }
            int exp = Math.getExponent(abs);
            int mant = (int) Math.rint((abs / Math.pow(2, exp) - 1) * 1024);
            if (mant == 1024) {
                mant = 0;
                exp++;
            }
            return sign | ((exp + 15) << 10) | mant;
        }
    }
}
