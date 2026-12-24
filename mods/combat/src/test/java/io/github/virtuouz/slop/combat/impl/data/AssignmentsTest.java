package io.github.virtuouz.slop.combat.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class AssignmentsTest {
    private final Map<ResourceLocation, WeaponEntry> entries = new LinkedHashMap<>();

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("test", path);
    }

    private void entry(String name, String match, String moveset, int priority) {
        String json = "{%s,\"moveset\":\"%s\",\"priority\":%d}".formatted(match, moveset, priority);
        entries.put(
                id(name),
                WeaponEntry.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                        .getOrThrow());
    }

    /** An item test:blade in the tag test:blades, with the given attack speed. */
    private Optional<ResourceLocation> choose(double speed) {
        return Assignments.choose(
                entries,
                id("blade"),
                id("blades")::equals,
                Optional.of(new WeaponEntry.AttackStats(speed, 5)),
                Set.of(id("a"), id("b"), id("c"))::contains);
    }

    @Test
    void entriesThatNameTheItemBeatGuesses() {
        entry("guess", "\"attributes\":{}", "test:a", 100);
        assertEquals(Optional.of(id("a")), choose(1));
        entry("tag", "\"items\":\"#test:blades\"", "test:b", -100);
        assertEquals(Optional.of(id("b")), choose(1));
    }

    @Test
    void thePriorityDecidesAndThenTheIdOverTheTag() {
        entry("tag", "\"items\":\"#test:blades\"", "test:a", 1);
        entry("item", "\"items\":\"test:blade\"", "test:b", 0);
        assertEquals(Optional.of(id("a")), choose(1));
        entry("item", "\"items\":\"test:blade\"", "test:b", 1);
        assertEquals(Optional.of(id("b")), choose(1));
    }

    @Test
    void equalEntriesAreDecidedByTheirOwnId() {
        entry("z", "\"items\":\"test:blade\"", "test:b", 0);
        entry("y", "\"items\":\"test:blade\"", "test:a", 0);
        assertEquals(Optional.of(id("a")), choose(1));
    }

    @Test
    void attributesGuess() {
        entry("fast", "\"attributes\":{\"min_attack_speed\":1.8}", "test:a", 0);
        entry("else", "\"attributes\":{}", "test:b", -10);
        assertEquals(Optional.of(id("a")), choose(1.8));
        assertEquals(Optional.of(id("b")), choose(1.7));
    }

    @Test
    void noneKeepsVanillaAndMissingMovesetsArePassedOver() {
        entry("else", "\"attributes\":{}", "test:b", 0);
        entry("gone", "\"items\":\"test:blade\"", "test:gone", 5);
        assertEquals(Optional.of(id("b")), choose(1));
        entry("off", "\"items\":\"test:blade\"", "slop_combat:none", 0);
        assertEquals(Optional.empty(), choose(1));
    }
}
