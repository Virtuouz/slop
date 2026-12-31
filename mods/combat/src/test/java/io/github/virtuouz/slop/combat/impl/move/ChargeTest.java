package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChargeTest {
    @Test
    void aFractionalLapKeepsTheLastSampleAndDoesNotBlendFromCarry() throws java.io.IOException {
        var root =
                java.nio.file.Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat");
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        java.nio.file.Files.readString(
                                                root.resolve("graph/charge.json"))))
                        .getOrThrow();
        var profile =
                Profile.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        java.nio.file.Files.readString(
                                                root.resolve("profile/charge.json"))))
                        .getOrThrow();
        var id = net.minecraft.resources.ResourceLocation.parse("slop_combat_test:charge");
        var plan = new Plan(id, graph, java.util.Map.of(), profile);
        var ask = new Ask(id, 1, 1, 1, false, java.util.Set.of(), Steering.NONE);
        var run = Run.begin(7, plan, ask, .5, r -> true).orElseThrow();
        var playing = new io.github.virtuouz.slop.combat.impl.clip.Playing();
        playing.tick(8, run, false);
        var old = playing.at(7.9);
        var next = run.charge().advance(run, run.end(), false);
        playing.tick(9, next, false);
        assertSame(run, playing.at(8.25).run());
        var carried = playing.at(8.75);
        assertSame(next, carried.run());
        assertEquals(old.change(), carried.change());
        assertEquals(.25, carried.tick());
    }

    @Test
    void onlyOneUpSurvivesHeavySettlementAndNoneSurvivesInterruption() {
        var key = new AttackKey();
        var presses = new Presses();
        var events = new ArrayList<InputMessage.Kind>();
        key.press(1, 1, () -> false, true);
        for (int tick = 1; tick <= 6; tick++) {
            key.tick(tick, true, false, 6);
            presses.tick(
                    key,
                    Steering.NONE,
                    true,
                    true,
                    (kind, held) -> {
                        events.add(kind);
                        if (kind == InputMessage.Kind.HOLD) presses.charge();
                    });
        }
        assertEquals(List.of(InputMessage.Kind.PRESS, InputMessage.Kind.HOLD), events);
        for (int tick = 0; tick < 10000; tick++) assertFalse(presses.release(true));
        assertTrue(presses.release(false));
        assertFalse(presses.release(false));
        presses.charge();
        presses.leave();
        assertFalse(presses.release(false));
    }

    @Test
    void levelsUseTheFractionAndHaveNoLastTick() {
        var data =
                JsonParser.parseString(
                        """
                        {"walk":0.72,"levels":[{"after":0,"node":"low","velocity":[0,0,0]},
                        {"after":8.5,"node":"middle","velocity":[0.25,0,0]},
                        {"after":16,"node":"high","velocity":[0.5,0,0]}]}
                        """);
        var charge = Charge.CODEC.parse(JsonOps.INSTANCE, data).getOrThrow();
        for (int delay : List.of(0, 1, 2)) {
            for (float part : List.of(.25f, .75f)) {
                var message =
                        new InputMessage(3, InputMessage.Kind.RELEASE, 0, InputMessage.phase(part));
                double elapsed = 8 + delay + message.fraction() - delay;
                assertEquals(part < .5 ? "low" : "middle", charge.level(elapsed).node());
            }
        }
        assertEquals("middle", charge.level(8.5).node());
        assertEquals("high", charge.level(16).node());
        assertEquals("high", charge.level(1e9).node());
        data.getAsJsonObject()
                .getAsJsonArray("levels")
                .get(1)
                .getAsJsonObject()
                .addProperty("after", 0);
        assertTrue(Charge.CODEC.parse(JsonOps.INSTANCE, data).error().isPresent());
    }
}
