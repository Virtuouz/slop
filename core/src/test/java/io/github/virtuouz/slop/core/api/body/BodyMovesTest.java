package io.github.virtuouz.slop.core.api.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Which of several rules says what a body does. */
class BodyMovesTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("test", path);
    }

    private static void says(String rule, int rank, String move) {
        BodyMoves.when(
                id(rule), rank, player -> move == null ? null : new BodyMoves.Move(id(move), 0));
    }

    private static ResourceLocation now() {
        BodyMoves.Move move = BodyMoves.of(null);
        return move == null ? null : move.id();
    }

    @AfterEach
    void silence() {
        for (String rule : new String[] {"a", "b", "c", "broken"}) {
            says(rule, 0, null);
        }
    }

    @Test
    void nobodySaysAnything() {
        assertNull(now());
        says("a", 5, null);
        assertNull(now());
    }

    @Test
    void theHighestRankWins() {
        says("a", 100, "down");
        says("b", 200, "grabbed");
        says("c", 0, "waves");
        assertEquals(id("grabbed"), now());
        says("b", 200, null);
        assertEquals(id("down"), now());
    }

    @Test
    void theIdDecidesATie() {
        says("b", 100, "second");
        says("a", 100, "first");
        assertEquals(id("first"), now());
    }

    @Test
    void aBrokenRuleKeepsNobodyElseFromAnswering() {
        BodyMoves.when(
                id("broken"),
                300,
                player -> {
                    throw new IllegalStateException("on purpose");
                });
        says("a", 100, "down");
        assertEquals(id("down"), now());
    }
}
