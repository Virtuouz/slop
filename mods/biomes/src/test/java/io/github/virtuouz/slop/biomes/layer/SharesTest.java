package io.github.virtuouz.slop.biomes.layer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SharesTest {
    private static final int EACH = 60;

    @Test
    void everyoneGetsAsManyAsAskedFor() {
        short[] owners = deal(ids(50));
        for (int i = 0; i < 50; i++) {
            assertEquals(EACH, count(owners, i));
        }
    }

    @Test
    void itDoesNotMatterWhoAsksFirst() {
        String[] ids = ids(50);
        String[] turned = ids.clone();
        for (int i = 0; i < 50; i++) {
            turned[i] = ids[49 - i];
        }
        assertArrayEquals(names(ids, deal(ids)), names(turned, deal(turned)));
    }

    @Test
    void oneMoreMovesFewOthers() {
        String[] fewer = names(ids(15), deal(ids(15)));
        String[] more = names(ids(16), deal(ids(16)));
        long moved =
                IntStream.range(0, Shares.NUMBERS)
                        .filter(i -> !fewer[i].isEmpty() && !fewer[i].equals(more[i]))
                        .count();
        assertTrue(moved < 0.03 * 15 * EACH, moved + " moved");
    }

    @Test
    void allNumbersCanBeDealt() {
        String[] ids = ids(2);
        int[] counts = {4000, 96};
        short[] owners =
                Shares.deal(
                        ids, Arrays.stream(ids).map(Shares::liking).toArray(int[][]::new), counts);
        assertEquals(96, count(owners, 1));
        assertEquals(0, count(owners, Shares.NOBODY));
    }

    private static String[] ids(int count) {
        return IntStream.range(0, count).mapToObj(i -> "test:biome_" + i).toArray(String[]::new);
    }

    private static short[] deal(String[] ids) {
        int[] counts = new int[ids.length];
        Arrays.fill(counts, EACH);
        return Shares.deal(
                ids, Arrays.stream(ids).map(Shares::liking).toArray(int[][]::new), counts);
    }

    private static String[] names(String[] ids, short[] owners) {
        return IntStream.range(0, owners.length)
                .mapToObj(i -> owners[i] == Shares.NOBODY ? "" : ids[owners[i]])
                .toArray(String[]::new);
    }

    private static long count(short[] owners, int owner) {
        return IntStream.range(0, owners.length).filter(i -> owners[i] == owner).count();
    }
}
