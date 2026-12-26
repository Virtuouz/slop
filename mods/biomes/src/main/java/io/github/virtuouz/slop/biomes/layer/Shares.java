package io.github.virtuouz.slop.biomes.layer;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Deals numbers out to biomes. An area of land draws a number, and whoever has it gets the area.
 *
 * <p>Every biome likes the numbers in an order of its own, which comes from its id alone, and takes
 * the first it can get. Of two that want the same number, that number likes one more. The result
 * doesn't depend on who asks first, each biome has exactly as many numbers as it wants, and a new
 * one mostly takes numbers that nobody had. So a world's map stays nearly the same when a biome
 * comes or goes.
 */
public final class Shares {
    /** How many numbers there are, a power of two. */
    public static final int NUMBERS = 4096;

    public static final short NOBODY = -1;

    private Shares() {}

    /** All numbers, the ones that this id likes most in front. */
    public static int[] liking(String id) {
        long own = Hash.of(id);
        return IntStream.range(0, NUMBERS)
                .boxed()
                .sorted(Comparator.comparingLong(number -> Hash.of(own, number)))
                .mapToInt(Integer::intValue)
                .toArray();
    }

    /**
     * @param ids of the biomes that take part
     * @param likings of each, from {@link #liking}
     * @param counts how many numbers each gets, together at most {@link #NUMBERS}
     * @return for each number the index of its biome, or {@link #NOBODY}
     */
    public static short[] deal(String[] ids, int[][] likings, int[] counts) {
        long[] own = Arrays.stream(ids).mapToLong(Hash::of).toArray();
        short[] owners = new short[NUMBERS];
        Arrays.fill(owners, NOBODY);
        int[] next = new int[ids.length];
        for (int i = 0; i < ids.length; i++) {
            for (int j = 0; j < counts[i]; j++) {
                int asking = i;
                // Whoever loses a number asks for the next one it likes.
                while (asking != NOBODY) {
                    int number = likings[asking][next[asking]++];
                    int owner = owners[number];
                    if (owner == NOBODY
                            || Hash.of(own[asking], ~number) < Hash.of(own[owner], ~number)) {
                        owners[number] = (short) asking;
                        asking = owner;
                    }
                }
            }
        }
        return owners;
    }
}
