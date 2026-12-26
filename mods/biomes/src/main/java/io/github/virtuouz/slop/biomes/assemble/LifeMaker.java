package io.github.virtuouz.slop.biomes.assemble;

import io.github.virtuouz.slop.biomes.data.Life;
import io.github.virtuouz.slop.biomes.data.Location;
import io.github.virtuouz.slop.biomes.life.LimitedSpawn;
import io.github.virtuouz.slop.biomes.life.SpawnTables;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;

/** Build each list once. The game's second check looks for the very entry it drew. */
record LifeMaker(Map<String, Biome> known, Consumer<String> missing) {
    MobSpawnSettings make(Life life, Location location) {
        Optional<MobSpawnSettings> common = life.mobs().map(mobs -> table(life, "mobs", mobs));
        MobSpawnSettings overworld = common.orElseGet(() -> usual(life, Biomes.PLAINS));
        MobSpawnSettings day = life.day().map(mobs -> table(life, "day", mobs)).orElse(overworld);
        MobSpawnSettings night =
                life.night().map(mobs -> table(life, "night", mobs)).orElse(overworld);
        MobSpawnSettings nether =
                life.nether()
                        .map(mobs -> table(life, "nether", mobs))
                        .or(() -> common)
                        .orElseGet(() -> usual(life, Biomes.NETHER_WASTES));
        MobSpawnSettings end =
                life.end()
                        .map(mobs -> table(life, "end", mobs))
                        .or(() -> common)
                        .orElseGet(() -> usual(life, Biomes.END_HIGHLANDS));
        SpawnTables tables =
                new SpawnTables(
                        day,
                        night,
                        nether,
                        end,
                        life.elites(),
                        life.families(),
                        life.boss().map(ResourceLocation::parse));
        // For callers with no level, show the likeliest list.
        Set<String> dimensions = location.dimensions().keySet();
        if (dimensions.equals(Set.of(Level.NETHER.location().toString()))) {
            return tables.attach(nether);
        }
        if (dimensions.equals(Set.of(Level.END.location().toString()))) {
            return tables.attach(end);
        }
        return tables.attach(day);
    }

    private MobSpawnSettings table(Life life, String name, Map<String, Life.Mob> mobs) {
        MobSpawnSettings.Builder builder =
                new MobSpawnSettings.Builder().creatureGenerationProbability(life.animals());
        mobs.forEach((id, mob) -> {
            EntityType<?> type =
                    BuiltInRegistries.ENTITY_TYPE
                            .getOptional(ResourceLocation.parse(id))
                            .orElse(null);
            if (type == null) {
                missing.accept("life." + name + ": there is no mob " + id);
            } else if (type.getCategory() == MobCategory.MISC) {
                // The game would send pigs instead.
                missing.accept("life." + name + ": " + id + " never appears by itself");
            } else if (mob.weight() > 0) {
                builder.addSpawn(type.getCategory(), LimitedSpawn.entry(type, mob));
                mob.cost()
                        .ifPresent(
                                cost -> builder.addMobCharge(type, cost.charge(), cost.budget()));
            }
        });
        return builder.build();
    }

    /** Never attach anything to the original, which belongs to the game's own biome. */
    private MobSpawnSettings usual(Life life, ResourceKey<Biome> key) {
        MobSpawnSettings.Builder builder =
                new MobSpawnSettings.Builder().creatureGenerationProbability(life.animals());
        Biome biome = known.get(key.location().toString());
        if (biome != null) {
            MobSpawnSettings source = biome.getMobSettings();
            for (MobCategory category : MobCategory.values()) {
                for (SpawnerData entry : source.getMobs(category).unwrap()) {
                    builder.addSpawn(category, entry);
                    MobSpawnSettings.MobSpawnCost cost = source.getMobSpawnCost(entry.type);
                    if (cost != null) {
                        builder.addMobCharge(entry.type, cost.charge(), cost.energyBudget());
                    }
                }
            }
        }
        return builder.build();
    }
}
