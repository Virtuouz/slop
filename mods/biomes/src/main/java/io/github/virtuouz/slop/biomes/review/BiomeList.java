package io.github.virtuouz.slop.biomes.review;

import io.github.virtuouz.slop.biomes.Settings;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.Layers;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /slop_biomes list}: every biome from files, and whether new land of this world gets it.
 */
public final class BiomeList {
    private BiomeList() {}

    public static List<String> lines(MinecraftServer server) {
        return lines(
                SlopBiomes.all(server.registryAccess()),
                SlopBiomes.settings(),
                (own, dimension) -> whyNot(server, own, dimension));
    }

    /**
     * @param whyNot why a dimension has none of a biome, or null if it has some
     */
    static List<String> lines(
            List<OwnBiome> biomes,
            Settings settings,
            BiFunction<OwnBiome, String, @Nullable String> whyNot) {
        if (biomes.isEmpty()) {
            return List.of("No data pack of this world has a biome file.");
        }
        List<String> lines = new ArrayList<>();
        int used = 0;
        for (OwnBiome own : biomes) {
            String id = own.id().toString();
            Map<String, Spot> spots = new TreeMap<>(own.location().dimensions());
            String off = off(own, settings);
            Map<String, String> missing = new LinkedHashMap<>();
            if (off == null) {
                for (String dimension : spots.keySet()) {
                    String why = whyNot.apply(own, dimension);
                    if (why != null) {
                        missing.put(dimension, why);
                    }
                }
            }
            boolean some = off == null && missing.size() < spots.size();
            used += some ? 1 : 0;
            lines.add(id + ": " + (some ? "used" : "not used" + (off == null ? "" : ", " + off)));
            spots.forEach((dimension, spot) -> {
                String why = missing.get(dimension);
                lines.add(
                        "  "
                                + dimension
                                + ": "
                                + amount(spot)
                                + ", in place of "
                                + replaces(spot)
                                + (why == null ? "" : ". Not here: " + why));
            });
        }
        lines.add(used + " of " + biomes.size() + " biomes from files are used in this world.");
        if (settings.common() != 1 && settings.common() > 0) {
            lines.add(
                    "common is "
                            + settings.common()
                            + " in the settings, a factor on the amounts.");
        }
        return lines;
    }

    /** Why no dimension gets it, or null. */
    private static @Nullable String off(OwnBiome own, Settings settings) {
        if (!own.whole()) {
            return "its file has a mistake: see /slop_biomes check";
        }
        if (own.location().dimensions().isEmpty()) {
            return "it has no location, so only commands and world types bring it";
        }
        if (!settings.enabled()) {
            return "enabled is false in the settings";
        }
        if (settings.common() == 0) {
            return "common is 0 in the settings";
        }
        return settings.leftOut().contains(own.id().toString())
                ? "left_out in the settings names it"
                : null;
    }

    /** What the file asks for, in words. */
    static String amount(Spot spot) {
        String amount =
                spot.every()
                        .map(every -> "rare, one every " + every + " blocks")
                        .orElseGet(() -> Survey.percent(spot.share().orElseThrow()));
        double from = spot.fromMiddle().min();
        return from > 0
                ? amount + " from " + String.format(Locale.ROOT, "%.0f", from) + " blocks from 0, 0"
                : amount;
    }

    /** The kinds of land as the file names them, exceptions last. */
    static String replaces(Spot spot) {
        List<String> yes = new ArrayList<>();
        List<String> no = new ArrayList<>();
        new TreeMap<>(spot.insteadOf()).forEach((name, take) -> (take ? yes : no).add(name));
        return String.join(", ", yes) + (no.isEmpty() ? "" : " but not " + String.join(", ", no));
    }

    private static @Nullable String whyNot(MinecraftServer server, OwnBiome own, String dimension) {
        ResourceLocation id = ResourceLocation.parse(dimension);
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) {
            return "this world has no such dimension";
        }
        Spot spot = own.location().dimensions().get(dimension);
        String none = noLand(spot, SlopBiomes.settings().limits(dimension));
        if (none != null) {
            return none;
        }
        if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator
                && generator.getBiomeSource() instanceof Layers.Asking)) {
            return "its kind of world, such as flat or of one biome, takes no biomes from files";
        }
        Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
        Holder<Biome> biome =
                server.registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolderOrThrow(ResourceKey.create(Registries.BIOME, own.id()));
        return layer == null || !layer.biomes().contains(biome)
                ? "none of the land it names is in this dimension"
                : null;
    }

    /** Whether the limits leave nothing for a biome of this kind. */
    private static @Nullable String noLand(Spot spot, Settings.Limits limits) {
        if (limits.atMost() == 0) {
            return "at_most is 0 in the settings";
        }
        if (spot.rare()) {
            return limits.rareAtMost() == 0 ? "rare_at_most is 0 in the settings" : null;
        }
        return limits.atMost() <= limits.rareAtMost()
                ? "at_most isn't above rare_at_most, which leaves ordinary biomes nothing"
                : null;
    }
}
