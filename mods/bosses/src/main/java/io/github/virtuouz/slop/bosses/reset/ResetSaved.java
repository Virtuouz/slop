package io.github.virtuouz.slop.bosses.reset;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** The running reset of a dimension, saved with it. */
public final class ResetSaved extends SavedData {
    public static final String NAME = "slop_bosses_arena_reset";

    ResetJob job;

    public static ResetSaved get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(factory(level), NAME);
    }

    /** For reading it from a level's data files, as after a restart. */
    public static SavedData.Factory<ResetSaved> factory(ServerLevel level) {
        return new SavedData.Factory<>(
                ResetSaved::new, (tag, registries) -> load(level, tag), null);
    }

    private static ResetSaved load(ServerLevel level, CompoundTag tag) {
        ResetSaved saved = new ResetSaved();
        if (tag.contains("job")) {
            try {
                saved.job = ResetJob.load(level, tag.getCompound("job"));
            } catch (RuntimeException e) {
                SlopBosses.LOGGER.error(
                        "The arena reset in {} can't go on and is dropped, nothing more is removed",
                        level.dimension().location(),
                        e);
            }
        }
        return saved;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (job != null) {
            tag.put("job", job.save());
        }
        return tag;
    }
}
