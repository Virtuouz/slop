package io.github.virtuouz.slop.biomes.life;

import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import org.jetbrains.annotations.Nullable;

/** One registered biome can occur in several levels at once. Never swap its lists in place. */
public record SpawnTables(
        MobSpawnSettings day,
        MobSpawnSettings night,
        MobSpawnSettings nether,
        MobSpawnSettings end,
        double elites,
        Map<String, Double> families,
        Optional<ResourceLocation> boss) {
    public interface Carrier {
        @Nullable
        SpawnTables slopBiomes$tables();

        void slopBiomes$tables(SpawnTables tables);
    }

    public MobSpawnSettings attach(MobSpawnSettings settings) {
        ((Carrier) settings).slopBiomes$tables(this);
        return settings;
    }

    static @Nullable SpawnTables of(MobSpawnSettings settings) {
        return ((Carrier) settings).slopBiomes$tables();
    }

    public static MobSpawnSettings current(MobSpawnSettings original, Level level) {
        SpawnTables tables = of(original);
        if (tables == null) {
            return original;
        }
        if (level.dimension() == Level.NETHER
                || level.dimensionTypeRegistration().is(BuiltinDimensionTypes.NETHER)) {
            return tables.nether;
        }
        if (level.dimension() == Level.END
                || level.dimensionTypeRegistration().is(BuiltinDimensionTypes.END)) {
            return tables.end;
        }
        return level.isNight() ? tables.night : tables.day;
    }
}
