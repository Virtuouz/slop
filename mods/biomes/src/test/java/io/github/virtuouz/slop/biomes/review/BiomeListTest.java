package io.github.virtuouz.slop.biomes.review;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.biomes.Settings;
import io.github.virtuouz.slop.biomes.data.Location;
import io.github.virtuouz.slop.biomes.data.Location.Range;
import io.github.virtuouz.slop.biomes.data.Location.Size;
import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class BiomeListTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    @Test
    void saysWhatEveryBiomeAsksForAndWhyNot() {
        Spot ordinary =
                spot(Map.of("#a:woods", true, "a:dark", false), Optional.of(0.1), Optional.empty());
        Spot rare = spot(Map.of("a:plains", true), Optional.empty(), Optional.of(5000));
        List<String> lines =
                BiomeList.lines(
                        List.of(
                                biome("broken", false, Map.of()),
                                biome("left", true, Map.of(OVERWORLD, rare)),
                                biome("nowhere", true, Map.of()),
                                biome("wood", true, Map.of(OVERWORLD, ordinary, NETHER, rare))),
                        new Settings(
                                true, 1, List.of("t:left"), Settings.DEFAULTS.limits(), Map.of()),
                        (own, dimension) -> dimension.equals(NETHER) ? "no such dimension" : null);
        assertEquals(
                List.of(
                        "t:broken: not used, its file has a mistake: see /slop_biomes check",
                        "t:left: not used, left_out in the settings names it",
                        "  minecraft:overworld: rare, one every 5000 blocks, in place of a:plains",
                        "t:nowhere: not used, it has no location, so only commands and world types"
                                + " bring it",
                        "t:wood: used",
                        "  minecraft:overworld: 10.0 %, in place of #a:woods but not a:dark",
                        "  minecraft:the_nether: rare, one every 5000 blocks, in place of a:plains."
                                + " Not here: no such dimension",
                        "1 of 4 biomes from files are used in this world."),
                lines);
    }

    private static Spot spot(
            Map<String, Boolean> insteadOf, Optional<Double> share, Optional<Integer> every) {
        return new Spot(
                insteadOf,
                share,
                Map.of(),
                every,
                Size.MEDIUM,
                Range.ANY,
                Range.ANY,
                Range.ANY,
                Range.ANY);
    }

    private static OwnBiome biome(String name, boolean whole, Map<String, Spot> spots) {
        return new OwnBiome(
                ResourceLocation.fromNamespaceAndPath("t", name),
                whole,
                null,
                Places.NONE,
                new Location(spots));
    }
}
