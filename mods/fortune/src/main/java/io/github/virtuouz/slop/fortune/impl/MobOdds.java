package io.github.virtuouz.slop.fortune.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.entity.MobSpawnType;

/**
 * The chance of each tier of mobs at some scores. Only how they relate to those at the usual score
 * counts, so a server that changed the chances in Mob Affixes keeps its own proportions.
 *
 * @param spawns which mobs follow the players, by how they came into the world
 */
public record MobOdds(
        List<MobSpawnType> spawns,
        double usualScore,
        NavigableMap<Double, Map<String, Double>> scores) {
    static final MobOdds NONE = new MobOdds(List.of(), 100, new TreeMap<>());

    private static final Codec<MobSpawnType> SPAWN =
            Codec.STRING.comapFlatMap(
                    name -> {
                        for (MobSpawnType type : MobSpawnType.values()) {
                            if (type.name().toLowerCase(Locale.ROOT).equals(name)) {
                                return DataResult.success(type);
                            }
                        }
                        return DataResult.error(() -> "No way to spawn: " + name);
                    },
                    type -> type.name().toLowerCase(Locale.ROOT));

    private static final Codec<Double> SCORE =
            Codec.STRING.comapFlatMap(
                    text -> {
                        try {
                            double score = Double.parseDouble(text);
                            return Double.isFinite(score)
                                    ? DataResult.success(score)
                                    : DataResult.error(() -> "Not a score: " + text);
                        } catch (NumberFormatException e) {
                            return DataResult.error(() -> "Not a score: " + text);
                        }
                    },
                    String::valueOf);

    static final Codec<MobOdds> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    SPAWN.listOf().fieldOf("spawns").forGetter(MobOdds::spawns),
                                    Codec.DOUBLE
                                            .fieldOf("usual_score")
                                            .forGetter(MobOdds::usualScore),
                                    Codec.unboundedMap(
                                                    SCORE,
                                                    Codec.unboundedMap(
                                                            Codec.STRING,
                                                            Codec.doubleRange(0, 100)))
                                            .fieldOf("scores")
                                            .forGetter(MobOdds::scores))
                            .apply(
                                    i,
                                    (spawns, usual, scores) ->
                                            new MobOdds(spawns, usual, new TreeMap<>(scores))));

    /** The chances at this score, in even steps between the two next to it. */
    public Map<String, Double> at(double score) {
        if (scores.isEmpty()) {
            return Map.of();
        }
        Map.Entry<Double, Map<String, Double>> below = scores.floorEntry(score);
        Map.Entry<Double, Map<String, Double>> above = scores.ceilingEntry(score);
        if (below == null || above == null) {
            return (below == null ? above : below).getValue();
        }
        double width = above.getKey() - below.getKey();
        double part = width == 0 ? 0 : (score - below.getKey()) / width;
        Map<String, Double> chances = new HashMap<>();
        above.getValue()
                .forEach((tier, chance) -> {
                    double from = below.getValue().getOrDefault(tier, chance);
                    chances.put(tier, from + part * (chance - from));
                });
        return chances;
    }

    /** What each tier's chance is multiplied with. A tier that isn't in the file stays. */
    public ToDoubleFunction<String> factors(double score) {
        Map<String, Double> usual = at(usualScore);
        Map<String, Double> now = at(score);
        Map<String, Double> factors = new HashMap<>();
        usual.forEach((tier, chance) -> {
            if (chance > 0 && now.containsKey(tier)) {
                factors.put(tier, now.get(tier) / chance);
            }
        });
        return tier -> factors.getOrDefault(tier, 1.0);
    }
}
