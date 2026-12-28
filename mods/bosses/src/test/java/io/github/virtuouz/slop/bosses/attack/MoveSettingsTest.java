package io.github.virtuouz.slop.bosses.attack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How a boss gets from one stroke into the next, and whom a plain one meets. */
class MoveSettingsTest {
    private static final MoveSettings.Way WAY = new MoveSettings.Way(6, 120, 20, 3, 1.5, 0.5);

    /** Facing south, so that those to the east stand to its left. */
    private static MoveDriver.Entry to(double x, double z) {
        return WAY.to(new Vec3(5, 0, 5), 0, 0, new Vec3(5 + x, 0, 5 + z));
    }

    private static void same(double turn, double approach, double ticks, MoveDriver.Entry is) {
        assertEquals(turn, is.turn(), 1.0E-4);
        assertEquals(approach, is.approach(), 1.0E-6);
        assertEquals(ticks, is.ticks(), 1.0E-4);
    }

    @Test
    void itTurnsFromHowItStands() {
        // The last move left it with its back to where it struck, and somebody is there.
        MoveDriver.Entry entry = WAY.to(Vec3.ZERO, 0, 170, new Vec3(0, 0, -5));
        assertEquals(180, Math.abs(entry.turn()), 1.0E-4);
        assertEquals(WAY.ticks(), entry.ticks(), 1.0E-6);
    }

    @Test
    void itTurnsAndSteps() {
        same(0, 0, 6, to(0, 3));
        same(0, 1, 6, to(0, 4));
        same(0, 1.5, 6, to(0, 9));
        same(0, -0.5, 6, to(0, 1));
        same(-90, 0, 6, to(3, 0));
        same(90, 0, 6, to(-3, 0));
        // At 20 degrees a tick.
        double far = Math.toRadians(119);
        same(119, 0, 6, to(-3 * Math.sin(far), 3 * Math.cos(far)));
        same(
                -90,
                0,
                9,
                new MoveSettings.Way(6, 120, 10, 3, 0, 0).to(Vec3.ZERO, 0, 0, new Vec3(3, 0, 0)));
        assertNull(to(0, -3));
        same(0, -0.5, 6, to(0, 0));
    }

    /** A step takes at least a tick. */
    @Test
    void aStepWithoutTime() {
        same(
                0,
                1,
                1,
                new MoveSettings.Way(0, 180, 30, 3, 1, 0).to(Vec3.ZERO, 0, 0, new Vec3(0, 0, 9)));
    }

    @Test
    void aPlainOneMeetsWhatIsBeforeIt() {
        MoveSettings.Plain plain = new MoveSettings.Plain("", 20, List.of(10), 4, 120);
        assertTrue(plain.meets(Vec3.ZERO, 0, new Vec3(0, 0, 3.9)));
        assertFalse(plain.meets(Vec3.ZERO, 0, new Vec3(0, 0, 4.1)));
        assertTrue(plain.meets(Vec3.ZERO, 0, new Vec3(3, 0, 2)));
        assertFalse(plain.meets(Vec3.ZERO, 0, new Vec3(3, 0, 1)));
        assertTrue(plain.meets(Vec3.ZERO, 180, new Vec3(0, 0, -3)));
    }

    @Test
    void mistakes() {
        assertEquals("strokes is empty", new MoveSettings(1, List.of()).problem());
        MoveSettings.Plain late = new MoveSettings.Plain("", 20, List.of(21), 4, 120);
        MoveSettings.Stroke usual =
                MoveSettings.Stroke.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        assertNull(new MoveSettings(1, List.of(usual)).problem());
        MoveSettings.Stroke wrong =
                new MoveSettings.Stroke(usual.move(), usual.aim(), usual.way(), 0, 0, 0, 0, late);
        assertTrue(new MoveSettings(1, List.of(wrong)).problem().contains("21"));
        MoveSettings.Stroke stuck =
                new MoveSettings.Stroke(
                        usual.move(), usual.aim(), usual.way(), 0, 9, 5, 0, usual.plain());
        assertTrue(new MoveSettings(1, List.of(stuck)).problem().contains("stuck_from"));
    }
}
