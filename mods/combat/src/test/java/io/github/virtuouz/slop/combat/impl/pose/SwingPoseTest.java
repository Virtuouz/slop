package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Circle;
import io.github.virtuouz.slop.combat.api.Line;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.PoseHint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SwingPoseTest {
    // Attack speeds of a dagger, a sword, an axe and a hammer, and the ends of what a tool has.
    private static final double[] SPEEDS = {4, 2, 1.6, 1.0, 0.8, 0.5};
    private static final double STEP = 0.05;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private record Case(String name, Attack attack, int step, boolean heavy, boolean twoHanded) {}

    private static List<Case> shipped() {
        List<Case> cases = new ArrayList<>();
        try (Stream<Path> files = Files.list(movesets())) {
            for (Path file : files.sorted().toList()) {
                Moveset moveset =
                        Moveset.CODEC
                                .parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(Files.readString(file)))
                                .getOrThrow();
                String name = file.getFileName().toString();
                for (int i = 0; i < moveset.light().size(); i++) {
                    cases.add(
                            new Case(
                                    name + " light " + i,
                                    moveset.light().get(i),
                                    i,
                                    false,
                                    moveset.twoHanded()));
                }
                moveset.heavy()
                        .ifPresent(heavy ->
                                cases.add(
                                        new Case(
                                                name + " heavy",
                                                heavy,
                                                0,
                                                true,
                                                moveset.twoHanded())));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertTrue(cases.size() >= 14, "Movesets missing: " + cases.size());
        // Shapes that only a data pack uses so far.
        cases.add(of("spin", new Attack(new Circle(3, 0, 3), 0.5, 1, 1, 0)));
        cases.add(of("slam", new Attack(new Circle(2, 2, 3), 0.7, 1, 1, 0)));
        cases.add(of("early", new Attack(new Arc(3, 120, 3), 0.15, 1, 1, 0)));
        cases.add(of("late", new Attack(new Line(3, 1), 0.95, 1, 1, 0)));
        return cases;
    }

    private static Path movesets() {
        try {
            return Path.of(
                            SwingPoseTest.class
                                    .getResource("/data/slop_combat/slop_combat/moveset/sword.json")
                                    .toURI())
                    .getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Case of(String name, Attack attack) {
        return new Case(name, attack, 0, false, false);
    }

    /** When the value first crosses zero while the blade is in front, or -1. */
    private static double crossing(
            SwingPose pose,
            double ready,
            ToDoubleFunction<Frame> value,
            ToDoubleFunction<Frame> ahead) {
        double before = 0;
        double found = -1;
        for (double t = 0; t <= pose.length(); t += STEP) {
            Frame frame = pose.at(t, ready);
            double now = value.applyAsDouble(frame);
            // Only while fully shown: going back to rest is no strike.
            if (frame.weight() > 0.9
                    && ahead.applyAsDouble(frame) > 0
                    && before * now < 0
                    && found < 0) {
                found = t;
            }
            if (Math.abs(now) > 1.0E-4) {
                before = now;
            }
        }
        return found;
    }

    /** The first moment at which the value is all but at its largest. */
    private static double peak(SwingPose pose, ToDoubleFunction<Vec3> value) {
        double most = -1.0E9;
        double at = -1;
        for (double t = 0; t <= pose.length(); t += STEP) {
            double now = value.applyAsDouble(pose.at(t, 0).tip());
            if (now > most + 0.002) {
                most = now;
                at = t;
            }
        }
        return at;
    }

    @Test
    void theBladePassesTheEnemyAtTheHitMoment() {
        for (Case test : shipped()) {
            for (double speed : SPEEDS) {
                double length = test.attack().duration() * 20 / speed;
                SwingPose pose =
                        SwingPose.of(
                                        test.attack(),
                                        test.step(),
                                        test.heavy(),
                                        length,
                                        test.twoHanded())
                                .orElseThrow();
                double hit = test.attack().hitTick(length);
                String name = test.name() + " at speed " + speed + ", hit " + hit;
                switch (pose.style()) {
                    case SWEEP, SPIN -> {
                        // In first person the tip crosses the middle of the view, and others
                        // see the blade point straight ahead.
                        near(name, hit, crossing(pose, 0, f -> f.tip().x, f -> f.tip().z));
                        near(name, hit, crossing(pose, 0, f -> f.tool().x, f -> f.tool().z));
                    }
                    case OVERHEAD, SLAM -> {
                        // The tip comes down through the line of sight's height at the enemy.
                        near(
                                name,
                                hit,
                                crossing(
                                        pose,
                                        0,
                                        f -> f.tool().y - Math.sin(Math.toRadians(24)),
                                        f -> f.tool().z));
                        near(
                                name,
                                hit,
                                crossing(
                                        pose,
                                        0,
                                        f -> f.blade().y - Math.sin(Math.toRadians(22)),
                                        f -> f.blade().z));
                        assertEquals(0, pose.at(hit, 0).tip().x, 0.05, name);
                    }
                    case THRUST -> {
                        near(name, hit, peak(pose, tip -> tip.z));
                        assertEquals(0, pose.at(hit, 0).tip().x, 0.05, name);
                    }
                    default -> throw new AssertionError(name);
                }
                assertEquals(1, pose.at(hit, 0).weight(), 1.0E-9, name);
                // A strike from a held weapon arrives at the same moment.
                if (pose.style() == PoseHint.Style.SWEEP) {
                    near(name, hit, crossing(pose, 1, f -> f.tip().x, f -> f.tip().z));
                }
            }
        }
    }

    private static void near(String name, double hit, double seen) {
        assertEquals(hit, seen, 1, name);
    }

    @Test
    void theAttacksOfAWeaponLookDifferentAtTheHit() {
        List<Case> cases = shipped().stream().filter(c -> c.name().contains(".json")).toList();
        for (Case one : cases) {
            for (Case other : cases) {
                String weapon = one.name().substring(0, one.name().indexOf('.'));
                // A combo may come back to the same cut, two swings later.
                if (one == other
                        || !other.name().startsWith(weapon + ".")
                        || one.attack().equals(other.attack())
                                && one.step() % 2 == other.step() % 2
                                && one.heavy() == other.heavy()) {
                    continue;
                }
                Frame a = atHit(one);
                Frame b = atHit(other);
                double apart = Math.max(angle(a.arm(), b.arm()), angle(a.tool(), b.tool()));
                assertTrue(
                        apart > 12 || Math.abs(a.lean() - b.lean()) > 4,
                        one.name() + " and " + other.name() + " look alike");
            }
        }
    }

    private static Frame atHit(Case test) {
        double length = test.attack().duration() * 20 / 1.6;
        return SwingPose.of(test.attack(), test.step(), test.heavy(), length, test.twoHanded())
                .orElseThrow()
                .at(test.attack().hitTick(length), 0);
    }

    private static double angle(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Math.clamp(a.dot(b), -1.0, 1.0)));
    }

    @Test
    void aHeldHeavyAttackNeverStandsStillOnItsWayToTheHit() {
        for (Case test : shipped()) {
            if (!test.heavy()) {
                continue;
            }
            double length = test.attack().duration() * 20 / 1.6;
            SwingPose pose =
                    SwingPose.of(test.attack(), 0, true, length, test.twoHanded()).orElseThrow();
            double hit = test.attack().hitTick(length);
            // It goes on from the held pose without a jump.
            Frame before = pose.ready(1);
            assertTrue(angle(before.tool(), pose.at(0, 1).tool()) < 1, test.name());
            assertTrue(before.hand().distanceTo(pose.at(0, 1).hand()) < 0.02, test.name());
            for (double t = 0.5; t <= hit; t += 0.5) {
                Frame now = pose.at(t, 1);
                double moved =
                        before.tip().distanceTo(now.tip()) + angle(before.tool(), now.tool()) / 100;
                assertTrue(moved > 0.015, test.name() + " stands still at " + t);
                before = now;
            }
        }
    }

    @Test
    void aSwingStartsAndEndsAtRest() {
        for (Case test : shipped()) {
            SwingPose pose =
                    SwingPose.of(test.attack(), test.step(), test.heavy(), 20, test.twoHanded())
                            .orElseThrow();
            assertEquals(0, pose.at(0, 0).weight(), 1.0E-9, test.name());
            assertEquals(0, pose.at(pose.length(), 0).weight(), 1.0E-9, test.name());
        }
    }

    @Test
    void theStyleFollowsTheShape() {
        assertEquals(PoseHint.Style.THRUST, style(new Line(3, 1), false));
        assertEquals(PoseHint.Style.SWEEP, style(new Arc(3, 90, 3), false));
        assertEquals(PoseHint.Style.OVERHEAD, style(new Arc(3, 90, 3), true));
        assertEquals(PoseHint.Style.OVERHEAD, style(new Arc(3, 60, 3), false));
        assertEquals(PoseHint.Style.SPIN, style(new Circle(3, 0, 3), false));
        assertEquals(PoseHint.Style.SLAM, style(new Circle(2, 2, 3), false));
    }

    private static PoseHint.Style style(
            io.github.virtuouz.slop.combat.api.HitShape shape, boolean heavy) {
        return SwingPose.of(new Attack(shape, 0.5, 1, 1, 0), 0, heavy, 12, false)
                .orElseThrow()
                .style();
    }

    @Test
    void theComboGoesThereAndBackAndWeaponsDiffer() {
        Attack attack = new Attack(new Arc(3, 90, 3), 0.5, 1, 1, 0);
        SwingPose first = SwingPose.of(attack, 0, false, 12.5, false).orElseThrow();
        SwingPose second = SwingPose.of(attack, 1, false, 12.5, false).orElseThrow();
        assertEquals(-first.side(), second.side());
        SwingPose dagger = SwingPose.of(attack, 0, false, 10, false).orElseThrow();
        SwingPose hammer = SwingPose.of(attack, 0, false, 25, true).orElseThrow();
        assertEquals(0, dagger.weight(), 1.0E-9);
        assertEquals(1, hammer.weight(), 1.0E-9);
        assertTrue(first.weight() > dagger.weight() && first.weight() < hammer.weight(), hammer.shaft());
    }

    @Test
    void theDataTunesThePose() {
        Attack tuned =
                Attack.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        "{\"shape\":{\"type\":\"arc\",\"reach\":3,\"angle\":90},"
                                                + "\"hit_at\":0.5,\"duration\":1,\"damage\":1,"
                                                + "\"pose\":{\"style\":\"thrust\",\"from\":\"off\","
                                                + "\"weight\":1,\"tilt\":-30}}"))
                        .getOrThrow();
        SwingPose pose = SwingPose.of(tuned, 0, false, 12, false).orElseThrow();
        assertEquals(PoseHint.Style.THRUST, pose.style());
        assertEquals(-1, pose.side());
        assertEquals(1, pose.weight(), pose.shaft());
        assertEquals(-15, pose.tilt());
        Attack vanilla =
                new Attack(
                        new Arc(3, 90, 3),
                        0.5,
                        1,
                        1,
                        0,
                        new PoseHint(
                                Optional.of(PoseHint.Style.VANILLA),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty()));
        assertTrue(SwingPose.of(vanilla, 0, false, 12, false).isEmpty());
    }

    @Test
    void aRollEndsUpright() {
        assertEquals(0, RollPose.turn(0), 1.0E-9);
        assertEquals(360, RollPose.turn(1), 1.0E-9);
        assertEquals(0, RollPose.tuck(1), 1.0E-9);
        assertEquals(0, RollPose.duck(1), 1.0E-9);
    }

    @Test
    void aRollingBodyStaysOnTheGround() {
        Vector3f[] axes = {new Vector3f(-1, 0, 0), new Vector3f(0, 0, 1)};
        for (int i = 0; i < 4; i++) {
            Vector3f axis = axes[i % 2];
            boolean bends = i > 1;
            for (double part = 0; part <= 1; part += 0.02) {
                List<Vector3f> corners = RollPose.corners(RollPose.tuck(part), bends);
                Vector3f middle = RollPose.middle(corners);
                Quaternionf turn =
                        new Quaternionf()
                                .rotationAxis((float) Math.toRadians(RollPose.turn(part)), axis);
                float height = RollPose.height(corners, middle, turn);
                double lowest =
                        corners.stream()
                                .mapToDouble(c -> new Vector3f(c).sub(middle).rotate(turn).y)
                                .min()
                                .orElseThrow();
                assertEquals(0, height + lowest, 1.0E-4);
                // Tucked, it is a ball well below a standing player's middle.
                if (RollPose.tuck(part) == 1) {
                    assertTrue(height < 0.85, "middle at " + height);
                }
            }
        }
    }
}
