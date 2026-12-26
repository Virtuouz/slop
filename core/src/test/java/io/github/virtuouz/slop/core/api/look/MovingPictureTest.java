package io.github.virtuouz.slop.core.api.look;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MovingPictureTest {
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;
    private static final int SHINING = 0xFAFFAA00;

    /** Two by two pixels of these colors and thicknesses; 0 is empty. */
    private static Picture picture(int[] colors, int... depths) {
        return new Picture(2, colors, depths, new boolean[4]);
    }

    private static Loop loop(int millis, Picture... frames) {
        return new Loop(List.of(frames), millis);
    }

    @Test
    void loopStartsAgain() {
        Picture one = picture(new int[4], 0, 0, 0, 0);
        Loop loop = loop(100, one, one, one);
        assertEquals(0, loop.at(0));
        assertEquals(0, loop.at(99.9));
        assertEquals(1, loop.at(100));
        assertEquals(2, loop.at(299));
        assertEquals(0, loop.at(300));
        // After many hours of play, too.
        assertEquals(1, loop.at(300.0 * 1_000_000_000 + 150));
    }

    @Test
    void thickestPixelCounts() {
        Picture basket = picture(new int[] {BLUE, BLUE, BLUE, 0}, 6, 2, 2, 0);
        Picture fire = picture(new int[] {RED, RED, 0, RED}, 3, 3, 0, 1);
        MovingPicture moving = new MovingPicture(basket, List.of(loop(50, fire)));
        MovingPicture.Moment moment = moving.moment(0);
        assertArrayEquals(new int[] {BLUE, RED, BLUE, RED}, moment.picture().colors());
        assertArrayEquals(new int[] {6, 3, 2, 1}, moment.picture().depths());
        assertArrayEquals(new int[] {0, 1, 0, 1}, moment.from());
        // The rest of the model must know that the basket stands before the fire.
        assertArrayEquals(new boolean[] {true, false, true, false}, moving.alwaysStill());
        assertArrayEquals(new int[] {BLUE, BLUE, BLUE, 0}, basket.colors());
    }

    @Test
    void numberStandsForTheFramesOfAllLoops() {
        Picture p = picture(new int[4], 0, 0, 0, 0);
        MovingPicture moving =
                new MovingPicture(p, List.of(loop(70, p, p, p), loop(90, p, p, p, p, p)));
        Set<Integer> numbers = new HashSet<>();
        for (int now = 0; now < 70 * 3 * 90 * 5; now += 10) {
            int number = moving.number(now);
            numbers.add(number);
            assertArrayEquals(
                    new int[] {now / 70 % 3, now / 90 % 5}, moving.frames(number), "at " + now);
        }
        assertEquals(15, numbers.size());
    }

    @Test
    void framesOfAnotherSizeAreRefused() {
        Picture large = new Picture(3, new int[9], new int[9], new boolean[9]);
        Picture small = picture(new int[4], 0, 0, 0, 0);
        assertThrows(
                IllegalArgumentException.class,
                () -> new MovingPicture(small, List.of(loop(50, large))));
    }

    @Test
    void stripReadsFramesMarksAndThickness() {
        int[] strip = {RED, 0, SHINING, 0x40FFFFFF, 0, BLUE, 0, 0};
        List<Picture> flat = Strip.read(2, strip, null);
        assertEquals(2, flat.size());
        assertArrayEquals(new int[] {RED, 0, 0xFFFFAA00, 0}, flat.get(0).colors());
        assertArrayEquals(new int[] {2, 0, 2, 0}, flat.get(0).depths());
        assertArrayEquals(new boolean[] {false, false, true, false}, flat.get(0).glow());
        assertArrayEquals(new int[] {0, BLUE, 0, 0}, flat.get(1).colors());
        int[] thick = {0xFFC0C0C0, 0, 0xFF000000, 0, 0, 0xFF404040, 0, 0};
        List<Picture> deep = Strip.read(2, strip, thick);
        assertArrayEquals(new int[] {6, 0, 1, 0}, deep.get(0).depths());
        assertArrayEquals(new int[] {0, 2, 0, 0}, deep.get(1).depths());
        assertThrows(IllegalArgumentException.class, () -> Strip.read(2, new int[6], null));
        assertThrows(IllegalArgumentException.class, () -> Strip.read(2, strip, new int[4]));
    }

    @Test
    void breathNeverBlinks() {
        float least = 1;
        float most = 0;
        float before = Breath.at(0, 0.3);
        for (int now = 50; now < 400_000; now += 50) {
            float hot = Breath.at(now, 0.3);
            assertTrue(hot >= 0 && hot <= 1);
            assertTrue(Math.abs(hot - before) < 0.09, "a jump at " + now);
            least = Math.min(least, hot);
            most = Math.max(most, hot);
            before = hot;
        }
        assertTrue(least < 0.1 && most > 0.9);
    }

    @Test
    void readsItsFile() {
        MovingLook look = parse("{'still':'a:item/b','loops':[{'frames':'a:item/c','millis':70}]}");
        assertEquals("a:item/b", look.still().orElseThrow().toString());
        assertEquals(70, look.loops().getFirst().millis());
        assertEquals(1, parse("{'shines':['a:block/b']}").shines().size());
        assertFalse(
                MovingLook.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        "{'loops':[{'frames':'a:item/c','millis':0}]}"))
                        .isSuccess());
    }

    private static MovingLook parse(String json) {
        return MovingLook.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}
