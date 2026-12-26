package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.wound.FreeGround;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A route on open ground from anywhere in the fight, even from directly under Doom. */
class DoomReachTest {
    private static JsonObject file(String path) throws IOException {
        try (var reader =
                new InputStreamReader(
                        DoomReachTest.class.getResourceAsStream(
                                "/data/slop_bosses/" + path + ".json"),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    /** All approaches to the middle are radial. Starting nearer skips part of this same walk. */
    private static int travel(FieldMotion.Placed field, double from, double to, double speed) {
        double sign = Math.signum(to - from);
        int ticks = 0;
        for (double x = from; (to - x) * sign > 0; ticks++) {
            AABB player = new AABB(x - 0.3, 0, -0.3, x + 0.3, 1.8, 0.3);
            FieldMotion.Pull pull = FieldMotion.pull(null, player, field, null);
            assertTrue(pull.kills() == null && !pull.holds(), "Caught at " + x);
            assertEquals(0, pull.drift().z, 1.0E-8);
            assertEquals(0, pull.drift().y, 1.0E-8);
            double step = sign * speed * pull.control() + pull.drift().x;
            assertTrue(step * sign > 0 && ticks < 1000, "Stopped at " + x);
            x += step;
        }
        return ticks;
    }

    @Test
    void eitherHandOnFootAndBothBeforeTheBell() throws IOException {
        var numbers =
                RisingHandsAttack.Numbers.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                file("boss_fight/celophane")
                                        .getAsJsonObject("attacks")
                                        .getAsJsonObject("rising_hands")
                                        .get("settings"))
                        .getOrThrow();
        FieldType usual =
                FieldType.CODEC.parse(JsonOps.INSTANCE, file("force_field/doom")).getOrThrow();
        // No blocks between them and the hole, so the full pull acts.
        FieldType clear =
                new FieldType(
                        usual.duration(),
                        usual.zones(),
                        usual.affects(),
                        usual.escapes(),
                        Optional.empty());
        Vec3 hole = new Vec3(0, numbers.height(), 0);
        var both = new FieldMotion.Placed(DoomCast.aboveGround(clear), hole);
        var one = both.withStrength(numbers.oneHandStrength());
        AABB below = AABB.ofSize(new Vec3(0, 0.9, 0), 0.6, 1.8, 0.6);
        assertTrue(
                FieldMotion.pull(null, below, new FieldMotion.Placed(clear, hole), null).holds());
        assertTrue(FieldMotion.pull(null, below.move(hole), both, null).kills() != null);

        double far = BossConfig.DEFAULT.bosses().celophane().calmRange() + numbers.distance();
        // Two blocks of arm and two of a blade's three blocks, leaving room for a step.
        assertTrue(
                file("slop_wound/ground_hand").getAsJsonObject("fist").get("size").getAsDouble()
                                * 0.85
                        >= 2);
        double near = numbers.between() / 2 - 4;
        int time = (int) Math.round(20 * numbers.killsAfterSeconds());
        assertEquals(900, time);
        assertEquals(10, numbers.hitsPerHand());
        for (double speed : new double[] {FreeGround.WALK, FreeGround.SPRINT}) {
            int approach = travel(both, far, 0, speed);
            int either = travel(both, 0, near, speed);
            int other = travel(one, near, 0, speed) + travel(one, 0, near, speed);
            int blows = numbers.hitsPerHand() * 10;
            assertTrue(approach + either + blows < time, "First hand at " + speed);
            int finish = either + other + 2 * blows;
            // Even at a walk from the whole field. From the arena's rim sprint to the field.
            int inside = travel(both, both.type().range(), 0, speed);
            assertTrue(inside + finish < time, "Both from the field at " + speed);
            if (speed == FreeGround.SPRINT) {
                assertTrue(approach + finish < time, "Both from the rim in " + (approach + finish));
                // Even if cover takes away every bit of help on the inward legs.
                int unaided = (int) Math.ceil(far / speed) + (int) Math.ceil(near / speed);
                assertTrue(unaided + either + travel(one, 0, near, speed) + 2 * blows < time);
            }
        }
    }
}
