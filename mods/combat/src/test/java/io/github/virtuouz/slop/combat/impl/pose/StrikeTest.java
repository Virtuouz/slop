package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** A weapon's weight is in how long it is wound up. Every strike is fast, and hits as it passes. */
class StrikeTest {
    @Test
    void theHitIsAlwaysInTheMiddleOfTheStrike() {
        for (double hit : new double[] {1, 2, 4, 7, 9, 14}) {
            for (double from : new double[] {-1, -0.3, 0}) {
                double length = 2.5 * hit;
                double last = -1;
                for (double t = 0; t <= length + 1; t += 0.01) {
                    double time = Strike.time(t, from, hit, length);
                    assertTrue(time >= last - 1.0E-9, "back at " + t);
                    last = time;
                }
                assertEquals(1, Strike.time(hit, from, hit, length), 1.0E-9);
                assertEquals(2, last, 1.0E-9);
                double begin = Math.max(0, hit - Strike.TICKS);
                assertEquals(0, Strike.time(begin, from, hit, length), 1.0E-9);
            }
        }
    }

    @Test
    void everyStrikeIsFastHoweverSlowTheWeaponIs() throws IOException {
        strikes("sword", 1.6, false);
        strikes("dagger", 2.0, false);
        strikes("axe", 1.0, false);
        strikes("hammer", 0.8, true);
    }

    /** Its longer wind-up is taken from the way back, at every speed and damage a tier gives. */
    @Test
    void aHammerIsNoSlowerAndNoWeakerForItsWindUp() throws IOException {
        List<Attack> light = moveset("hammer").light();
        for (Attack attack : light) {
            assertEquals(1, attack.duration(), 1.0E-6);
        }
        assertEquals(2, light.stream().mapToDouble(Attack::damage).sum(), 1.0E-6);
    }

    /** The hit may come later, but never the answer to a click: the wind-up shows at once. */
    @Test
    void aClickShowsWithinATick() throws IOException {
        for (String kind : new String[] {"sword", "hammer"}) {
            AnimationSet set =
                    AnimationSet.read(
                            json("/assets/slop_combat/", "animation/" + kind).getAsJsonObject());
            for (AnimationSet one : new AnimationSet[] {set, set.pair()}) {
                double hit = kind.equals("hammer") ? 7 : 2;
                BodyMotion body = new BodyMotion();
                body.use(0, one);
                body.tick(1, false);
                double[] before = body.at(1);
                body.hold(1, 1, Hands.MAIN, 0, false, 8, hit);
                double[] pressed = body.at(2);
                assertTrue(moved(before, pressed) > 4, kind + ": " + moved(before, pressed));
                body.swing(2, Hands.MAIN, 0, false, hit, 3 * hit + 4);
                double[] swung = body.at(3);
                assertTrue(moved(before, swung) > 10, kind + ": " + moved(before, swung));
            }
        }
    }

    // How far the weapon turned in the own view, in degrees.
    private static double moved(double[] a, double[] b) {
        int at = Channel.VIEW_BLADE.at();
        double cosine = Frame.direction(a[at], a[at + 1]).dot(Frame.direction(b[at], b[at + 1]));
        return Math.toDegrees(Math.acos(Math.clamp(cosine, -1.0, 1.0)));
    }

    private static void strikes(String kind, double speed, boolean twoHanded) throws IOException {
        Moveset moveset = moveset(kind);
        JsonElement drawn = json("/assets/slop_combat/", "animation/" + kind);
        AnimationSet set = drawn == null ? null : AnimationSet.read(drawn.getAsJsonObject());
        List<Attack> attacks = new ArrayList<>(moveset.light());
        attacks.add(moveset.heavy().orElseThrow());
        for (int i = 0; i < attacks.size(); i++) {
            Attack attack = attacks.get(i);
            boolean heavy = i == attacks.size() - 1;
            double length = attack.duration() * 20 / speed;
            double hit = attack.hitTick(length);
            double took = strike(tip(set, attack, i, heavy, length, twoHanded), hit);
            String which = kind + (heavy ? " heavy" : " light " + (i + 1));
            // Measured in steps of a hundredth.
            assertTrue(took >= 0.9 && took <= 3.02, which + " strikes for " + took + " ticks");
        }
    }

    private static Moveset moveset(String kind) throws IOException {
        return Moveset.CODEC
                .parse(JsonOps.INSTANCE, json("/data/slop_combat/", "moveset/" + kind))
                .getOrThrow();
    }

    /** Where the weapon's tip is, about. */
    private static DoubleFunction<Vec3> tip(
            @Nullable AnimationSet set,
            Attack attack,
            int step,
            boolean heavy,
            double length,
            boolean twoHanded) {
        if (set == null) {
            SwingPose pose =
                    SwingPose.of(attack, heavy ? 0 : step, heavy, length, twoHanded).orElseThrow();
            // As a tap or a long press does it: drawn back already.
            return t -> {
                Frame frame = pose.at(t, heavy ? 1 : 0);
                return frame.arm().scale(0.6).add(frame.tool());
            };
        }
        Track track = heavy ? set.heavy() : set.light(Hands.MAIN, step);
        double hit = attack.hitTick(length);
        return t -> {
            double[] pose = track.at(Strike.time(t, Track.PRESSED, hit, length));
            int at = Channel.BLADE.at();
            int hand = Channel.HAND.at();
            return new Vec3(pose[hand], pose[hand + 1], pose[hand + 2])
                    .scale(1 / 16.0)
                    .add(Frame.direction(pose[at], pose[at + 1]));
        };
    }

    /** How long before the hit the tip was furthest from where it hits. */
    private static double strike(DoubleFunction<Vec3> tip, double hit) {
        Vec3 there = tip.apply(hit);
        double most = 0;
        double from = hit;
        for (double t = 0; t < hit; t += 0.01) {
            double off = tip.apply(t).distanceTo(there);
            if (off >= most) {
                most = off;
                from = t;
            }
        }
        return hit - from;
    }

    @Nullable
    private static JsonElement json(String root, String path) throws IOException {
        try (var in =
                StrikeTest.class.getResourceAsStream(root + "slop_combat/" + path + ".json")) {
            return in == null
                    ? null
                    : JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
