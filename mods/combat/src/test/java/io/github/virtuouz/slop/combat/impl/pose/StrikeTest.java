package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleFunction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** A weapon's weight is in how long it is wound up. Every strike is fast, and hits as it passes. */
class StrikeTest {
    @Test
    void theHitIsAlwaysInTheMiddleOfTheStrike() {
        for (double hit : new double[] {1, 2, 4, 7, 9, 14}) {
            for (double press : new double[] {0, 2, 6}) {
                double length = 2.5 * hit;
                double last = -press - 1;
                for (double at = -1; at <= 2; at += 0.01) {
                    double tick = Strike.tick(at, press, hit, length);
                    assertTrue(tick >= last - 1.0E-9, "back at " + at);
                    last = tick;
                }
                assertEquals(-press, Strike.tick(-1, press, hit, length), 1.0E-9);
                double begin = Math.max(0, hit - Strike.TICKS);
                assertEquals(begin, Strike.tick(0, press, hit, length), 1.0E-9);
                assertEquals(hit, Strike.tick(1, press, hit, length), 1.0E-9);
                assertEquals(length, Strike.tick(2, press, hit, length), 1.0E-9);
            }
        }
    }

    @Test
    void everyStrikeIsFastHoweverSlowTheWeaponIs() throws IOException {
        strikes("sword", 1.6, false);
        strikes("dagger", 2.0, false);
        strikes("axe", 1.0, false);
        strikes("hammer", 0.8, true);
        // Added by files only, by the pack of the game tests.
        strikes("glaive", 1.0, true);
        strikes("colossus", 1.0, true);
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
                BodyMotion.Blow first = new BodyMotion.Blow(Hands.MAIN, 0, false, hit, 3 * hit + 4);
                body.hold(1, 1, first, null, 8);
                double[] pressed = body.at(2);
                assertTrue(moved(before, pressed) > 4, kind + ": " + moved(before, pressed));
                body.swing(2, first, null);
                double[] swung = body.at(3);
                assertTrue(moved(before, swung) > 10, kind + ": " + moved(before, swung));
            }
        }
    }

    // How far the weapon turned in the own view, in degrees.
    private static double moved(double[] a, double[] b) {
        Weapon own = Weapon.ALL.get(2);
        return Math.toDegrees(own.blade(a).angle(own.blade(b)));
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
            for (StepWay way : ways(attack)) {
                Attack one = attack.toward(way);
                double length = one.duration() * 20 / speed;
                double hit = one.hitTick(length);
                double took = strike(tip(set, one, i, way, heavy, length, twoHanded), hit);
                String which = kind + (heavy ? " heavy " : " light " + (i + 1) + " ") + way;
                // Measured in steps of a hundredth.
                assertTrue(took >= 0.9 && took <= 3.02, which + " strikes for " + took + " ticks");
            }
        }
    }

    private static Set<StepWay> ways(Attack attack) {
        return attack.choices().map(all -> all.ways().keySet()).orElse(Set.of(StepWay.NONE));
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
            StepWay way,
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
        Track track = heavy ? set.heavy() : set.light(Hands.MAIN, step, way);
        Flow.Part part = new Flow.Part(track, attack.hitTick(length), length);
        Flow flow = new Flow(null, part, null, set.fight(), 2, set.weight());
        return t -> {
            double[] pose = flow.at(t);
            int at = Channel.BLADE.at();
            int hand = Channel.HAND.at();
            return new Vec3(pose[hand], pose[hand + 1], pose[hand + 2])
                    .scale(1 / 16.0)
                    .add(new Vec3(pose[at], pose[at + 1], pose[at + 2]))
                    .yRot((float) Math.toRadians(pose[Channel.SPIN.at()]));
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
            if (in != null) {
                return JsonParser.parseString(
                        new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
            Path added =
                    Path.of(
                            "../../../src/gametest/resources",
                            root.replace("slop_combat", "slop_combat_test"),
                            "slop_combat",
                            path + ".json");
            return Files.exists(added) ? JsonParser.parseString(Files.readString(added)) : null;
        }
    }
}
