package io.github.virtuouz.slop.biomes.review;

import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * A look at a square of the world from above, by the map alone and without making any land.
 *
 * @param step how many blocks apart the points are
 * @param usual what the game has at each point, row by row
 * @param now with our biomes
 */
public record Survey(Layer layer, int side, int step, Holder<Biome>[] usual, Holder<Biome>[] now) {
    /**
     * @param middleX the middle, in blocks
     * @param side how many points
     */
    public static Survey of(Layer layer, int middleX, int middleZ, int side, int step) {
        Holder<Biome>[] usual = points(side);
        Holder<Biome>[] now = points(side);
        IntStream.range(0, side)
                .parallel()
                .forEach(row -> {
                    for (int column = 0; column < side; column++) {
                        int x = QuartPos.fromBlock(middleX + (column - side / 2) * step);
                        int z = QuartPos.fromBlock(middleZ + (row - side / 2) * step);
                        int i = row * side + column;
                        usual[i] = layer.usual(x, layer.top(), z);
                        now[i] = layer.at(x, layer.top(), z, usual[i]);
                    }
                });
        return new Survey(layer, side, step, usual, now);
    }

    @SuppressWarnings("unchecked")
    private static Holder<Biome>[] points(int side) {
        return (Holder<Biome>[]) new Holder<?>[side * side];
    }

    /**
     * One of ours on the map.
     *
     * @param ofAll its part of the whole map
     * @param ofItsLand its part of the land that it may take the place of
     * @param nearest how far its nearest point is from the map's middle, in blocks. -1 if there is
     *     none.
     */
    public record Found(Holder<Biome> biome, double ofAll, double ofItsLand, int nearest) {}

    public List<Found> found() {
        Reference2IntMap<Holder<Biome>> land = count(usual);
        Reference2IntMap<Holder<Biome>> have = count(now);
        Map<Holder<Biome>, Double> nearest = new HashMap<>();
        for (int i = 0; i < now.length; i++) {
            if (now[i] != usual[i]) {
                double away = Math.hypot(i % side - side / 2, i / side - side / 2) * step;
                nearest.merge(now[i], away, Math::min);
            }
        }
        List<Found> all = new ArrayList<>();
        for (Holder<Biome> biome : layer.biomes()) {
            int possible =
                    land.reference2IntEntrySet().stream()
                            .filter(entry -> layer.takes(biome, entry.getKey()))
                            .mapToInt(Reference2IntMap.Entry::getIntValue)
                            .sum();
            int is = have.getInt(biome);
            all.add(
                    new Found(
                            biome,
                            (double) is / now.length,
                            possible == 0 ? 0 : (double) is / possible,
                            (int) Math.round(nearest.getOrDefault(biome, -1.0))));
        }
        all.sort(Comparator.comparingDouble(Found::ofAll).reversed());
        return all;
    }

    /** How much of each of the game's biomes became one of ours, from 0 to 1. */
    public Map<Holder<Biome>, Double> lost() {
        Reference2IntMap<Holder<Biome>> before = count(usual);
        Reference2IntMap<Holder<Biome>> after = count(now);
        Map<Holder<Biome>, Double> lost = new HashMap<>();
        before.forEach((biome, count) -> lost.put(biome, 1 - (double) after.getInt(biome) / count));
        return lost;
    }

    private static Reference2IntMap<Holder<Biome>> count(Holder<Biome>[] points) {
        Reference2IntMap<Holder<Biome>> counts = new Reference2IntOpenHashMap<>();
        for (Holder<Biome> point : points) {
            counts.put(point, counts.getInt(point) + 1);
        }
        return counts;
    }

    /** Of the map without water: how much is ours, from 0 to 1. */
    public double ours() {
        int land = 0;
        int ours = 0;
        for (int i = 0; i < now.length; i++) {
            if (now[i] != usual[i]) {
                ours++;
                land++;
            } else if (!isWater(now[i])) {
                land++;
            }
        }
        return land == 0 ? 0 : (double) ours / land;
    }

    private static boolean isWater(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER);
    }

    public void draw(Path file) throws IOException {
        int[] colors = new int[now.length];
        Reference2IntMap<Holder<Biome>> known = new Reference2IntOpenHashMap<>();
        for (int i = 0; i < colors.length; i++) {
            if (!known.containsKey(now[i])) {
                known.put(now[i], color(now[i]));
            }
            colors[i] = known.getInt(now[i]);
        }
        Png.write(file, side, colors);
    }

    /** Ours are bright and the game's are dull. */
    int color(Holder<Biome> holder) {
        Biome biome = holder.value();
        int hash = name(holder).hashCode() * 0x9E3779B9 >>> 8;
        int ours = layer.biomes().indexOf(holder);
        if (ours >= 0) {
            float hue = (float) ours / layer.biomes().size();
            return Mth.hsvToRgb(hue, ours % 2 == 0 ? 1 : 0.65F, 1) & 0xFFFFFF;
        }
        int base =
                isWater(holder)
                        ? 0x33496B
                        : holder.is(BiomeTags.IS_OVERWORLD)
                                ? biome.getGrassColor(0, 0)
                                : biome.getFogColor();
        // Different shades for different biomes, all near a middle grey.
        double shade = 0.6 + 0.35 * (hash % 100) / 100;
        int grey = 0x80;
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int part = (int) (((base >> shift & 0xFF) * 0.6 + grey * 0.4) * shade);
            color |= Math.min(255, part) << shift;
        }
        return color;
    }

    static String name(Holder<Biome> biome) {
        return OwnBiome.of(biome.value())
                .map(own -> own.id().toString())
                .orElseGet(() -> biome.unwrapKey().orElseThrow().location().toString());
    }

    public static String percent(double part) {
        return String.format(Locale.ROOT, "%.1f %%", 100 * part);
    }
}
