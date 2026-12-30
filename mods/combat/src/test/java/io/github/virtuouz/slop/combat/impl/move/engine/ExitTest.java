package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ExitTest {
    private static <T> T read(String folder, Codec<T> codec) throws IOException {
        Path path =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat",
                        folder,
                        "exits.json");
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                .getOrThrow();
    }

    private static Run wrath() throws IOException {
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var plan =
                new Plan(id, read("graph", Graph.CODEC), Map.of(), read("profile", Profile.CODEC));
        var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
        return Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
    }

    @Test
    void downYieldSettlementAndExpiry() throws IOException {
        Run r = wrath();
        for (double at :
                new double[] {3.19, 3.2, 3.21, 6.49, 6.5, 6.51, 7.99, 8, 8.01, 17.99, 18, 18.01}) {
            var order = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, at, at);
            assertEquals(
                    at < 3.2 || at > 18 ? Double.POSITIVE_INFINITY : Math.max(8, at), order.due(r));
        }
        var held = Rules.Order.attack(Graph.Input.HEAVY, Steering.NONE, 5, 10);
        assertEquals(10, held.due(r));
        assertTrue(Rules.choose(r, held, 9, Set.of(Condition.HELD, Condition.LEFT)).isEmpty());
        assertTrue(Rules.choose(r, held, 10, Set.of(Condition.LEFT)).isEmpty());
        assertEquals(
                "loaded",
                Rules.choose(r, held, 10, Set.of(Condition.HELD, Condition.LEFT))
                        .orElseThrow()
                        .entry());
        assertTrue(Rules.choose(r, held, 18.01, Set.of(Condition.HELD, Condition.LEFT)).isEmpty());
    }

    @Test
    void refusalEndsSearchAndRollIsHalfOpen() throws IOException {
        Run r = wrath();
        var order = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, 5, 5);
        assertTrue(Rules.choose(r, order, 8, Set.of(Condition.BACK)).isEmpty());
        assertEquals(
                "low",
                Rules.choose(
                                r,
                                order,
                                8,
                                Set.of(
                                        Condition.ROLL,
                                        Condition.AIR,
                                        Condition.RISING,
                                        Condition.BACK))
                        .orElseThrow()
                        .entry());
        assertEquals(3, Rules.roll(r, 1).orElseThrow());
        assertEquals(3, Rules.roll(r, 3).orElseThrow());
        assertEquals(6.99, Rules.roll(r, 6.99).orElseThrow());
        assertTrue(Rules.roll(r, 7).isEmpty());
        assertEquals(24, Rules.expires(Rules.resume(r, 2, 6)));
    }
}
