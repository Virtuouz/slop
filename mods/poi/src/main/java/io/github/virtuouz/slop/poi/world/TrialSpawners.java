package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Gives a trial spawner the fight that a {@code trial} file describes, as its saved form. */
final class TrialSpawners {
    private static final int MINUTE = 20 * 60;

    private TrialSpawners() {}

    static void fit(WorldGenLevel level, BlockPos pos, String id) {
        BlockEntity spawner = level.getBlockEntity(pos);
        if (spawner == null) {
            return;
        }
        SlopPoi.catalog()
                .trial(id)
                .ifPresent(
                        trial -> spawner.loadWithComponents(saved(trial), level.registryAccess()));
    }

    private static CompoundTag saved(Trial trial) {
        CompoundTag config = new CompoundTag();
        config.putFloat("total_mobs", trial.total());
        config.putFloat("total_mobs_added_per_player", trial.more());
        config.putFloat("simultaneous_mobs", trial.atOnce());
        config.put(
                "spawn_potentials",
                list(
                        trial.mobs(),
                        mob -> {
                            CompoundTag entity = new CompoundTag();
                            entity.putString("id", mob);
                            CompoundTag data = new CompoundTag();
                            data.put("entity", entity);
                            return data;
                        }));
        config.put("loot_tables_to_eject", list(trial.rewards(), StringTag::valueOf));
        CompoundTag saved = new CompoundTag();
        saved.put("normal_config", config);
        // An omen makes more of them, but they pay the same.
        saved.put("ominous_config", config.copy());
        saved.putInt("target_cooldown_length", trial.pause() * MINUTE);
        return saved;
    }

    private static ListTag list(List<Weighted> from, Function<String, Tag> data) {
        ListTag list = new ListTag();
        for (Weighted one : from) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("weight", one.weight());
            entry.put("data", data.apply(one.id()));
            list.add(entry);
        }
        return list;
    }
}
