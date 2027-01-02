package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** R01. One more tap, with no retries to hide a lost click. */
class WrathTapTest {
    private static final ResourceLocation SWORD = ResourceLocation.parse("slop_combat:sword");
    private static final Steering FORWARD = Steering.of(1, 0);
    private static final double EPSILON = 1e-9;

    private static <T> T read(Codec<T> codec, String folder, ResourceLocation id) {
        String file =
                "/data/"
                        + id.getNamespace()
                        + "/slop_combat/"
                        + folder
                        + "/"
                        + id.getPath()
                        + ".json";
        try (var input = WrathTapTest.class.getResourceAsStream(file)) {
            if (input == null) {
                throw new AssertionError(file);
            }
            String json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        } catch (IOException e) {
            throw new AssertionError(file, e);
        }
    }

    // Empty offhand and lowered shield both reach the engine as this unpaired weapon.
    private static Weapon sword() {
        Moveset set =
                read(Moveset.CODEC, "moveset", ResourceLocation.parse("slop_combat:sword_legacy"));
        assertFalse(set.twoHanded());
        return new Weapon(SWORD, set, Optional.empty(), set.moves().orElseThrow());
    }

    private static final Weapon WEAPON = sword();
    private static final Plan PLAN =
            Plan.of(
                            WEAPON.moves().light(),
                            read(Graph.CODEC, "graph", WEAPON.moves().light()),
                            clip -> read(BladePath.CODEC, "path", clip))
                    .getOrThrow();

    private static Run wrath(double speed, double start) {
        Ask ask = new Ask(PLAN.id(), speed, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        Run run = Run.begin(1, PLAN, ask, start, leap -> true).orElseThrow();
        assertEquals("wrath", run.node());
        return run;
    }

    private record Message(Kind kind, Steering held) {}

    private static final List<Message> TAP =
            List.of(new Message(Kind.PRESS, FORWARD), new Message(Kind.RELEASE, FORWARD));

    private static List<Message> tap(Run run, long now) {
        return tap(run, now, Profile.LEGACY);
    }

    private static Profile trial() throws IOException {
        Path file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/profile/wrath_tap.json");
        Profile profile =
                Profile.codec(file.toString())
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                        .getOrThrow();
        assertEquals(2, profile.version());
        assertNull(new Profile.Source(PLAN.graph(), profile).problem());
        return profile;
    }

    private static List<Message> tap(Run run, long now, Profile profile) {
        AttackKey key = new AttackKey();
        Presses presses = new Presses();
        List<Message> sent = new ArrayList<>();
        boolean heavy = WEAPON.move(Graph.Input.HEAVY).isPresent();
        // MoveKeys.before translates clocks. ClientSwings.attackKey tests the upcoming tick.
        long ticks = 100;
        if (now < run.end()) {
            presses.before(key, ticks, now, run, profile, heavy);
        }
        assertTrue(key.press(ticks + 1, 1, () -> false, heavy));
        for (int i = 1; i <= 3; i++) {
            key.tick(ticks + i, i == 1, false, CombatConfig.DEFAULT.holdTicks());
            Steering held = key.steering(i == 1 ? FORWARD : Steering.of(0, 1));
            assertTrue(
                    presses.tick(
                            key,
                            held,
                            heavy,
                            true,
                            (kind, direction) -> sent.add(new Message(kind, direction))));
        }
        assertFalse(key.coming());
        return sent;
    }

    @Test
    void legacySwordBuffersBeforeItsGate() {
        Run run = wrath(1.6, 0);
        assertEquals(6.5, Rules.open(run), EPSILON);
        assertEquals(8, run.end(), EPSILON);
        assertEquals(18, run.end() + run.plan().graph().keep(), EPSILON);
        assertEquals(TAP, tap(run, 4));
        assertEquals(TAP, tap(run, 5));
        assertEquals(TAP, tap(run, 6));
        assertEquals(TAP, tap(run, 7));
        assertEquals(TAP, tap(run, 18));
        assertEquals(TAP, tap(run, 19));
    }

    private static Optional<Run> link(Run run, double at) {
        return Rules.link(run, Graph.Input.LIGHT, FORWARD, at);
    }

    private static Run middle(Run run, double at, double start) {
        Run next = link(run, at).orElseThrow();
        assertEquals("middle", next.node());
        assertEquals(start, next.start(), EPSILON);
        assertEquals(8, next.part().from(), EPSILON);
        return next;
    }

    @Test
    void directLinksUseTheGivenTimeWithoutTheKeysLookAhead() {
        Run run = wrath(1.6, 0);
        assertEquals(3.2, run.time(run.part().blows().getFirst().at().first()), EPSILON);
        // PlayerMoves can wait on an early request. Rules.link alone cannot.
        for (double at : new double[] {3.19, 3.2, 3.21, 4, 5, 6, 6.49}) {
            assertTrue(link(run, at).isEmpty(), "at " + at);
        }
        for (double at : new double[] {6.5, 6.51, 7, 7.99, 8}) {
            middle(run, at, 8);
        }
        for (double at : new double[] {8.01, 17.99, 18}) {
            middle(run, at, at);
        }
        assertTrue(link(run, 18.01).isEmpty());
        assertTrue(link(run, 19).isEmpty());
    }

    @Test
    void speedTwoKeepsTheFractionOfATick() {
        Run run = wrath(2, 0);
        assertEquals(5.2, Rules.open(run), EPSILON);
        assertEquals(TAP, tap(run, 4));
        assertEquals(TAP, tap(run, 5));
        Run next = middle(run, 6, 6.4);
        assertEquals(0.75, next.tick(7), EPSILON);

        Run shifted = wrath(2, 0.9);
        assertEquals(6.1, Rules.open(shifted), EPSILON);
        assertEquals(TAP, tap(shifted, 5));
        assertEquals(TAP, tap(shifted, 6));
        middle(shifted, 7, 7.3);
    }

    @Test
    void trialSavesTheImpactTapWithoutMovingTheLink() throws IOException {
        Run run = wrath(1.6, 0);
        Profile profile = trial();
        assertEquals(TAP, tap(run, 2, profile));
        for (int age : new int[] {3, 4, 5, 6, 7, 18, 19}) {
            assertEquals(TAP, tap(run, age, profile), "completed " + age);
        }
        assertEquals(TAP, tap(wrath(2, 0.9), 3, profile));
        for (double at :
                new double[] {3.19, 3.2, 3.21, 6.49, 6.5, 6.51, 7.99, 8, 8.01, 17.99, 18, 18.01}) {
            assertEquals(
                    at >= 3.2 - 6 && at <= 18,
                    Presses.accepts(profile, run, at, true),
                    "server " + at);
        }
        Run slow = wrath(0.8, 0.25);
        assertFalse(Presses.accepts(profile, slow, slow.time(3.2) - 6.01, true));
        assertTrue(Presses.accepts(profile, slow, slow.time(3.2) - 6, true));
        assertFalse(Presses.accepts(profile, slow, slow.time(3.2) - 0.01, true, 0));
        assertTrue(Presses.accepts(profile, slow, slow.time(3.2), true, 0));
        assertTrue(Presses.accepts(profile, slow, slow.end() + 10, true));
        assertFalse(Presses.accepts(profile, slow, slow.end() + 10.01, true));
    }

    @Test
    void onlyTheFirstDownCanBecomeHeavy() throws IOException {
        Profile profile = trial();
        Run run = wrath(1.6, 0);
        for (int clicks : new int[] {1, 2}) {
            Presses presses = new Presses();
            AttackKey key = new AttackKey();
            List<Message> sent = new ArrayList<>();
            for (int age = 4; age < 16; age++) {
                if (age < 8) presses.before(key, 100 + age, age, run, profile, true);
                else key.open();
                assertTrue(key.press(101 + age, age == 4 ? clicks : 0, () -> false, true));
                key.tick(101 + age, true, false, 6);
                assertTrue(
                        presses.tick(
                                key,
                                age == 4 ? FORWARD : Steering.NONE,
                                true,
                                true,
                                (kind, direction) -> sent.add(new Message(kind, direction))));
                if (clicks == 1 && age < 9) assertEquals(List.of(TAP.getFirst()), sent);
            }
            assertEquals(
                    clicks == 1 ? List.of(TAP.getFirst(), new Message(Kind.HOLD, FORWARD)) : TAP,
                    sent);
        }
    }
}
