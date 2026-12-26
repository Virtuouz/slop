package io.github.virtuouz.slop.weapons.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The shipped materials: each has an advantage and a price, and mixing two is no way around it. */
class TradeTest {
    // Tests run in build/run/test.
    private static final Path DATA = Path.of("../../../src/main/resources/data");
    private static final boolean[] EITHER = {true, false};

    private static Map<String, TradeData> families;
    private static Map<String, Material> materials;

    @BeforeAll
    static void read() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        families = read("slop_core/slop_weapons/material_family", TradeData.CODEC);
        materials = read("slop_weapons/slop_weapons/material", Material.CODEC);
    }

    private static <T> Map<String, T> read(String folder, Codec<T> codec) throws IOException {
        Map<String, T> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            for (Path file : files.toList()) {
                found.put(
                        file.getFileName().toString().replace(".json", ""),
                        codec.parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(Files.readString(file)))
                                .getOrThrow());
            }
        }
        return found;
    }

    private static Trade trade(Material material, boolean engine, boolean spells) {
        TradeData family = families.get(material.family().getPath());
        return material.trade().or(family).trade(engine, spells);
    }

    /** Everything that differs, each so that more is better. */
    private static double[] values(Material head, Material handle, boolean engine, boolean spells) {
        Trade first = trade(head, engine, spells);
        Trade second = trade(handle, engine, spells);
        Trade both = Trade.of(first, second);
        double durability =
                Trade.mix(
                        head.durability() * first.durability(),
                        handle.durability() * second.durability());
        return new double[] {
            both.damage(),
            durability,
            -both.blockLeak(),
            -both.blockCost(),
            both.armor(),
            both.knockbackResistance(),
            both.spellChance()
        };
    }

    @Test
    void everyFamilyHasItsNumbers() {
        materials.forEach((name, material) ->
                assertTrue(families.containsKey(material.family().getPath()), name));
    }

    /** Only one of a higher level may be: netherite is better than iron. */
    @Test
    void noMaterialIsAheadOfAnotherOfItsLevelInEverything() {
        for (boolean engine : EITHER) {
            materials.forEach((a, first) ->
                    materials.forEach((b, second) -> {
                        if (a.equals(b) || first.level() > second.level()) {
                            return;
                        }
                        double[] one = values(first, first, engine, true);
                        double[] other = values(second, second, engine, true);
                        boolean somewhereBehind = false;
                        for (int i = 0; i < one.length; i++) {
                            somewhereBehind |= one[i] < other[i];
                        }
                        assertTrue(
                                somewhereBehind,
                                a + " is never behind " + b + ", engine " + engine);
                    }));
        }
    }

    /** The three steps of each family, which are vanilla's iron, diamond and netherite. */
    @Test
    void eachFamilyHasTheSameSteps() {
        for (List<String> step :
                List.of(
                        List.of("iron", "bone", "lapis"),
                        List.of("diamond", "wither_bone", "amethyst"),
                        List.of("netherite", "boss_bone", "echo"))) {
            double level = materials.get(step.getFirst()).level();
            step.forEach(name -> assertEquals(level, materials.get(name).level(), name));
        }
        assertEquals(6, materials.get("iron").level());
        assertEquals(7, materials.get("diamond").level());
        assertEquals(8, materials.get("netherite").level());
        assertTrue(materials.get("copper").level() < materials.get("iron").level());
    }

    @Test
    void mixingIsNeverBetterThanTheBetterHalf() {
        for (boolean engine : EITHER) {
            for (boolean spells : EITHER) {
                for (Material head : materials.values()) {
                    for (Material handle : materials.values()) {
                        double[] mixed = values(head, handle, engine, spells);
                        double[] one = values(head, head, engine, spells);
                        double[] other = values(handle, handle, engine, spells);
                        for (int i = 0; i < mixed.length; i++) {
                            assertTrue(mixed[i] <= Math.max(one[i], other[i]) + 1e-9);
                            assertTrue(mixed[i] >= Math.min(one[i], other[i]) - 1e-9);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theHeadCountsTwiceAsMuch() {
        Trade bone = trade(materials.get("bone"), true, false);
        Trade ironOnBone = Trade.of(Trade.NONE, bone);
        Trade boneOnIron = Trade.of(bone, Trade.NONE);
        assertEquals(1 - (1 - bone.damage()) / 3, ironOnBone.damage(), 1e-9);
        assertEquals(1 - (1 - bone.damage()) * 2 / 3, boneOnIron.damage(), 1e-9);
        assertEquals(bone.armor() / 3, ironOnBone.armor(), 1e-9);
    }

    /** Until there are spells, arcane would only be worse. */
    @Test
    void arcanePaysNothingBeforeThereAreSpells() {
        Material lapis = materials.get("lapis");
        Material iron = materials.get("iron");
        for (boolean engine : EITHER) {
            assertEquals(Trade.NONE, trade(lapis, engine, false));
            assertEquals(iron.durability(), lapis.durability());
            Trade later = trade(lapis, engine, true);
            assertTrue(later.damage() < 1 && later.durability() < 1 && later.spellChance() > 0);
        }
    }

    @Test
    void metalIsTheMeasure() {
        for (boolean engine : EITHER) {
            assertEquals(Trade.NONE, trade(materials.get("iron"), engine, false));
        }
    }

    @Test
    void aMaterialReplacesSingleNumbersOfItsFamily() {
        TradeData own =
                TradeData.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"armor\": 1}"))
                        .getOrThrow();
        Trade trade = own.or(families.get("bone")).trade(true, false);
        assertEquals(1, trade.armor());
        assertEquals(families.get("bone").damage().orElseThrow(), trade.damage());
    }

    @Test
    void numbersOutOfRangeAndTyposAreRefused() {
        for (String wrong :
                new String[] {
                    "{\"armor\": 9}",
                    "{\"damage\": 0}",
                    "{\"block_leak\": -0.1}",
                    "{\"without_combat\": {\"armor\": 20}}",
                    "{\"spell_chance\": 2}",
                    "{\"damege\": 1}"
                }) {
            assertFalse(
                    TradeData.CODEC
                            .parse(JsonOps.INSTANCE, JsonParser.parseString(wrong))
                            .isSuccess(),
                    wrong);
        }
    }
}
