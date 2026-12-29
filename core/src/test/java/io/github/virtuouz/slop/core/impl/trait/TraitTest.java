package io.github.virtuouz.slop.core.impl.trait;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TraitTest {
    private static final double EXACT = 1e-9;

    private static Trait read(String metal) {
        Path file =
                Path.of(
                        System.getProperty("slop.core.folder"),
                        "src/gametest/traits/data/slop_trait_test/slop_core/trait",
                        metal + ".json");
        try {
            return Trait.CODEC
                    .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                    .getOrThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static DataResult<Rule> rule(String json) {
        return Rule.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static double dealt(Rule rule, TraitState state, long now) {
        return Limits.dealt(rule.dealt().at(state.level(rule, now), 0));
    }

    @Test
    void everyMetalOfThePlanIsAFile() {
        for (String metal :
                new String[] {
                    "cobalt",
                    "bloodiron",
                    "wraithsteel",
                    "wrathsteel",
                    "enderite",
                    "starmetal",
                    "eclipse_ore"
                }) {
            Trait trait = read(metal);
            var json = Trait.CODEC.encodeStart(JsonOps.INSTANCE, trait).getOrThrow();
            assertEquals(trait, Trait.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), metal);
        }
    }

    @Test
    void onlyTheFirstBlowAfterARollIsHarder() {
        Rule cobalt = read("cobalt").weapon().rule(true);
        TraitState state = new TraitState();
        assertEquals(0.9, dealt(cobalt, state, 0), EXACT);
        state.on(cobalt, TraitEvent.ROLL, 1, 0);
        assertEquals(1.4, dealt(cobalt, state, 10), EXACT);
        state.on(cobalt, TraitEvent.HIT, 1, 10);
        assertEquals(0.9, dealt(cobalt, state, 11), EXACT);
        state.on(cobalt, TraitEvent.ROLL, 1, 20);
        assertEquals(0.9, dealt(cobalt, state, 60), EXACT, "It waits two seconds, no longer");
    }

    @Test
    void smallBlowsSpendAndBuildUpAsMuchAsAWholeSwing() {
        Rule cobalt = read("cobalt").weapon().rule(true);
        TraitState state = new TraitState();
        state.on(cobalt, TraitEvent.ROLL, 1, 0);
        for (int blow = 0; blow < 3; blow++) {
            assertTrue(state.level(cobalt, 1) > 0, "Blow " + blow);
            state.on(cobalt, TraitEvent.HIT, 1.0 / 3, 1);
        }
        assertEquals(0, state.level(cobalt, 1), EXACT);

        Rule bloodiron = read("bloodiron").weapon().rule(true);
        TraitState whole = new TraitState();
        TraitState small = new TraitState();
        whole.on(bloodiron, TraitEvent.HIT, 1, 0);
        for (int blow = 0; blow < 4; blow++) {
            small.on(bloodiron, TraitEvent.HIT, 0.25, 0);
        }
        assertEquals(whole.level(bloodiron, 1), small.level(bloodiron, 1), EXACT);
    }

    @Test
    void aStreakGrowsToItsMostAndAHitTakesItAll() {
        Rule bloodiron = read("bloodiron").weapon().rule(true);
        TraitState state = new TraitState();
        for (int hit = 0; hit < 20; hit++) {
            state.on(bloodiron, TraitEvent.HIT, 1, hit);
        }
        assertEquals(1, state.level(bloodiron, 20), EXACT);
        state.on(bloodiron, TraitEvent.HURT, 1, 21);
        assertEquals(0, state.level(bloodiron, 21), EXACT);
    }

    @Test
    void aForgottenStreakBeginsAnew() {
        Rule bloodiron = read("bloodiron").weapon().rule(true);
        TraitState state = new TraitState();
        state.on(bloodiron, TraitEvent.HIT, 5, 0);
        state.on(bloodiron, TraitEvent.HIT, 1, 100);
        assertEquals(1.0 / 8, state.level(bloodiron, 101), EXACT);
    }

    @Test
    void aFullComboReturnsMoreAndABrokenOneNothing() {
        Rule enderite = read("enderite").weapon().rule(true);
        Rule.Store store = enderite.store().orElseThrow();
        TraitState state = new TraitState();
        for (int blow = 0; blow < 3; blow++) {
            state.keep(store, blow, 3, 10);
        }
        assertEquals(9 * 1.15, state.release(store), EXACT);
        assertEquals(0, state.release(store), EXACT);
        state.keep(store, "next", 3, 10);
        state.on(enderite, TraitEvent.BROKEN_COMBO, 1, 0);
        assertEquals(0, state.stored(), EXACT);
    }

    @Test
    void nobodySavesUpInACrowdOrForLong() {
        Rule.Store store = read("enderite").weapon().rule(true).store().orElseThrow();
        TraitState state = new TraitState();
        state.keep(store, "one blow", 2, 7);
        state.keep(store, "one blow", 3, 10);
        state.keep(store, "one blow", 3, 10);
        assertEquals(3, state.stored(), EXACT, "Of one blow only the most");
        for (int blow = 0; blow < 50; blow++) {
            state.keep(store, blow, 3, 10);
        }
        assertEquals(20, state.stored(), EXACT);
    }

    @Test
    void traitsTogetherStayWithinTheirLimits() {
        assertEquals(1.6, Limits.dealt(3), EXACT);
        assertEquals(0.5, Limits.dealt(-3), EXACT);
        assertEquals(1.5, Limits.taken(3), EXACT);
        assertEquals(1.3, Limits.dealt(0.1 + 0.2), EXACT, "They are added, not multiplied");
    }

    @Test
    void aStandInOnlyCountsWithoutTheEngine() {
        Trait.Side cobalt = read("cobalt").weapon();
        assertTrue(cobalt.rule(true).charge().orElseThrow().on().contains(TraitEvent.ROLL));
        assertTrue(cobalt.rule(false).charge().orElseThrow().on().contains(TraitEvent.REST));
        Trait.Side bloodiron = read("bloodiron").weapon();
        assertEquals(bloodiron.rule(true), bloodiron.rule(false));
    }

    @Test
    void mistakesAreNamed() {
        String unknown = rule("{\"daelt\": {}}").error().orElseThrow().message();
        assertTrue(unknown.contains("daelt"), unknown);
        String charge = rule("{\"dealt\": {\"charged\": 0.3}}").error().orElseThrow().message();
        assertTrue(charge.contains("needs a charge"), charge);
    }
}
