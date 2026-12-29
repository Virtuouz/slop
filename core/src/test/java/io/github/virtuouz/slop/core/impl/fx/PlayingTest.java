package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.Inputs;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlayingTest {
    private static final Inputs NONE = name -> name.equals("time") ? 77 : 0;

    private static FxFile file(String life) {
        try {
            return FxFile.read(
                    "test:effect",
                    JsonParser.parseString(
                            "{\"life\":"
                                    + life
                                    + ",\"values\":{\"open\":{\"from\":0.25,\"rise\":2,\"fall\":10}},"
                                    + "\"layers\":[{\"kind\":\"slop_core:ring\",\"texture\":\"a:b\",\"inner\":1,"
                                    + "\"outer\":2}]}"));
        } catch (FxMistake mistake) {
            throw new AssertionError(mistake);
        }
    }

    private static final FxFile HELD = file("{\"start\":10,\"hold\":-1,\"end\":20}");
    private static final FxFile SHORT = file("{\"start\":10,\"hold\":20,\"end\":20}");

    private static void ticks(Playing playing, int count) {
        for (int i = 0; i < count; i++) {
            playing.tick(false);
        }
    }

    @Test
    void comesInAndIsSmoothBetweenTicks() {
        Playing playing = new Playing(HELD, 0, 1, Map.of());
        assertEquals(0, playing.level(1));
        ticks(playing, 5);
        assertEquals(0.5F, playing.level(1), 1e-6);
        assertEquals(0.45F, playing.level(0.5F), 1e-6);
        assertEquals(4.5F, playing.inputs(0.5F, NONE).get("age"), 1e-6);
        assertEquals(0.5F, playing.inputs(1, NONE).get("start"), 1e-6);
        assertEquals(77, playing.inputs(1, NONE).get("time"));
        ticks(playing, 500);
        assertEquals(1, playing.level(1));
        assertFalse(playing.over());
    }

    @Test
    void endsSoftlyOrAtOnce() {
        Playing soft = new Playing(HELD, 0, 1, Map.of());
        ticks(soft, 30);
        soft.end();
        ticks(soft, 10);
        assertEquals(0.5F, soft.level(1), 1e-6);
        assertEquals(0.5F, soft.inputs(1, NONE).get("end"), 1e-6);
        assertFalse(soft.over());
        // A second end doesn't begin it anew.
        soft.end();
        ticks(soft, 10);
        assertTrue(soft.over());

        Playing hard = new Playing(HELD, 0, 1, Map.of());
        ticks(hard, 30);
        hard.stop();
        assertTrue(hard.over());
    }

    @Test
    void anEffectWithAnEndOfItsOwnGoesByItself() {
        Playing playing = new Playing(SHORT, 0, 1, Map.of());
        ticks(playing, 49);
        assertFalse(playing.over());
        ticks(playing, 1);
        assertTrue(playing.over());
    }

    @Test
    void valuesRiseAndFallAsTheFileSays() {
        Playing playing = new Playing(HELD, 0, 1, Map.of());
        assertEquals(0.25F, playing.value("open", 1));
        playing.change(1, Map.of("open", 1.25F, "unknown", 5F));
        playing.tick(false);
        assertEquals(0.75F, playing.value("open", 1), 1e-6);
        assertEquals(0.5F, playing.value("open", 0.5F), 1e-6);
        playing.tick(false);
        assertEquals(1.25F, playing.value("open", 1), 1e-6);
        assertEquals(1.25F, playing.inputs(1, NONE).get("open"), 1e-6);
        playing.change(1, Map.of("open", 0.25F));
        ticks(playing, 5);
        assertEquals(0.75F, playing.value("open", 1), 1e-5);
        // What the file doesn't know is nothing.
        assertEquals(0, playing.value("unknown", 1));
    }

    @Test
    void strengthIsPartOfHowMuchIsThere() {
        Playing playing = new Playing(HELD, 100, 1, Map.of());
        playing.change(0.5F, Map.of());
        ticks(playing, 1);
        assertEquals(0.5F, playing.level(1), 1e-6);
        assertEquals(0.5F, playing.inputs(1, NONE).get("strength"), 1e-6);
        assertEquals(1, playing.inputs(1, NONE).get("life"), 1e-6);
    }

    @Test
    void withFlashesTurnedDownNothingBrightensFast() {
        Playing playing = new Playing(HELD, 100, 0, Map.of());
        playing.change(1, Map.of("open", 1.25F));
        playing.tick(true);
        assertEquals(1 / Playing.SOFT_RISE, playing.level(1), 1e-6);
        assertEquals(0.25F + 1 / Playing.SOFT_RISE, playing.value("open", 1), 1e-6);
        // Getting darker is as fast as ever.
        Playing down = new Playing(HELD, 100, 1, Map.of());
        down.change(0, Map.of());
        down.tick(true);
        assertEquals(0.5F, down.level(1), 1e-6);
    }

    @Test
    void whoComesLateSeesItAsItIs() {
        // A halo that has stood for a minute stands at once, with what was set.
        Playing late = new Playing(HELD, 1200, 0.8F, Map.of("open", 1F));
        assertEquals(0.8F, late.level(0), 1e-6);
        assertEquals(1, late.value("open", 0));
        assertEquals(1200, late.inputs(0, NONE).get("age"));
        // Halfway into coming, it is half there.
        assertEquals(0.5F, new Playing(HELD, 5, 1, Map.of()).level(0), 1e-6);
        // In the middle of going by itself, it goes on from there.
        Playing going = new Playing(SHORT, 40, 1, Map.of());
        assertEquals(0.5F, going.level(0), 1e-6);
        assertFalse(going.over());
        // What is over is not shown at all.
        assertTrue(new Playing(SHORT, 50, 1, Map.of()).over());
    }

    @Test
    void aHolderThatDiedLetsItGoSoftlyWhereItWas() {
        Playing playing = new Playing(HELD, 100, 1, Map.of());
        playing.holderGone(true);
        assertTrue(playing.frozen());
        assertFalse(playing.over());
        ticks(playing, 10);
        assertEquals(0.5F, playing.level(1), 1e-6);
        ticks(playing, 10);
        assertTrue(playing.over());
    }

    @Test
    void aHolderThatUnloadedTakesItAlongAtOnce() {
        Playing playing = new Playing(HELD, 100, 1, Map.of());
        playing.holderGone(false);
        assertFalse(playing.frozen());
        assertTrue(playing.over());
    }

    @Test
    void aHolderThatNeverShowsUpIsNotWaitedForForever() {
        Playing playing = new Playing(HELD, 0, 1, Map.of());
        for (int i = 0; i < Playing.WAIT; i++) {
            assertTrue(playing.waitForHolder());
        }
        assertFalse(playing.waitForHolder());
        assertTrue(playing.over());
    }

    @Test
    void aFileReadAgainGoesOnWhereItWas() {
        Playing playing = new Playing(HELD, 0, 1, Map.of());
        playing.change(0.5F, Map.of("open", 1F));
        ticks(playing, 30);
        playing.end();
        ticks(playing, 10);
        Playing again = playing.reread(SHORT);
        assertEquals(SHORT, again.file());
        assertEquals(40, again.inputs(0, NONE).get("age"));
        assertEquals(1, again.value("open", 0));
        assertEquals(0.5F * 0.5F, again.level(0), 1e-6);
    }
}
