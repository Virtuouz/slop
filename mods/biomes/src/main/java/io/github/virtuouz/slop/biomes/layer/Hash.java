package io.github.virtuouz.slop.biomes.layer;

import java.nio.charset.StandardCharsets;

/** Numbers that look random and are always the same for the same input, without any state. */
final class Hash {
    private Hash() {}

    /** The last step of SplitMix64. */
    static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    static long of(long a, long b) {
        return mix(mix(a) ^ b);
    }

    static long of(long a, long b, long c) {
        return mix(of(a, b) ^ c);
    }

    /** FNV-1a. The same in every version of Java and long enough that no two ids are alike. */
    static long of(String text) {
        long hash = 0xCBF29CE484222325L;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (b & 0xFF)) * 0x100000001B3L;
        }
        return mix(hash);
    }

    /** From 0 to just under 1. */
    static double fraction(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }
}
