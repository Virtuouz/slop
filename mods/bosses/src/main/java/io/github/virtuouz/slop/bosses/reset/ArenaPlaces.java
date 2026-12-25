package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;

/**
 * The kinds of places an area file can name with {@code "where": {"type": ...}}. Register one for a
 * shape that a file can't describe, such as something the world generates from its seed.
 */
public final class ArenaPlaces {
    private static final Map<ResourceLocation, Function<JsonFields, ArenaPlace>> TYPES =
            new HashMap<>();

    static {
        register(ResourceLocation.parse("slop_bosses:box"), ArenaPlaces::box);
        register(ResourceLocation.parse("slop_bosses:end_towers"), fields -> endTowers());
    }

    private ArenaPlaces() {}

    /** The parser reads its own settings from the fields; any it leaves unread is refused. */
    public static void register(ResourceLocation type, Function<JsonFields, ArenaPlace> parser) {
        if (TYPES.putIfAbsent(type, parser) != null) {
            throw new IllegalStateException("There already is a place " + type);
        }
    }

    static ArenaPlace parse(JsonFields fields) {
        ResourceLocation type = fields.id("type");
        Function<JsonFields, ArenaPlace> parser = TYPES.get(type);
        if (parser == null) {
            throw new JsonParseException(fields.where("type") + ": there is no place " + type);
        }
        ArenaPlace place = parser.apply(fields);
        fields.done();
        return place;
    }

    /** Both corners belong to it. */
    private static ArenaPlace box(JsonFields fields) {
        int[] a = fields.integers("from", 3);
        int[] b = fields.integers("to", 3);
        return level ->
                (x, y, z) ->
                        x >= Math.min(a[0], b[0])
                                && x <= Math.max(a[0], b[0])
                                && y >= Math.min(a[1], b[1])
                                && y <= Math.max(a[1], b[1])
                                && z >= Math.min(a[2], b[2])
                                && z <= Math.max(a[2], b[2]);
    }

    /** The obsidian towers as this world's seed makes them, with their cages and crystals. */
    private static ArenaPlace endTowers() {
        return level -> {
            var spikes = SpikeFeature.getSpikesForLevel(level);
            LongOpenHashSet tops = new LongOpenHashSet();
            for (SpikeFeature.EndSpike spike : spikes) {
                int x = spike.getCenterX();
                int z = spike.getCenterZ();
                int top = spike.getHeight();
                // The crystal and the fire it stands in.
                tops.add(BlockPos.asLong(x, top, z));
                tops.add(BlockPos.asLong(x, top + 1, z));
                if (spike.isGuarded()) {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            for (int dy = 0; dy <= 3; dy++) {
                                if (Math.abs(dx) == 2 || Math.abs(dz) == 2 || dy == 3) {
                                    tops.add(BlockPos.asLong(x + dx, top + dy, z + dz));
                                }
                            }
                        }
                    }
                }
            }
            return (x, y, z) -> {
                for (SpikeFeature.EndSpike spike : spikes) {
                    int dx = x - spike.getCenterX();
                    int dz = z - spike.getCenterZ();
                    int radius = spike.getRadius();
                    if (y < spike.getHeight() && dx * dx + dz * dz <= radius * radius + 1) {
                        return true;
                    }
                }
                return tops.contains(BlockPos.asLong(x, y, z));
            };
        };
    }
}
