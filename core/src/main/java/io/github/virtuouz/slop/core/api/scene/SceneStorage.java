package io.github.virtuouz.slop.core.api.scene;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/** The running scenes of one level, saved with the world. */
public final class SceneStorage extends SavedData {
    private static final String NAME = "slop_bosses_scenes";

    private final ServerLevel level;
    final Map<UUID, SceneRun> runs = new LinkedHashMap<>();
    // What ended scenes leave to remove, once it is loaded. Nothing is loaded for it.
    private final Set<UUID> toRemove = new LinkedHashSet<>();

    private SceneStorage(ServerLevel level) {
        this.level = level;
    }

    static SceneStorage of(ServerLevel level) {
        return of(level, level.getDataStorage());
    }

    /** Also used to read an older world's data in tests. */
    public static SceneStorage of(ServerLevel level, DimensionDataStorage storage) {
        // Without data fixer types, which Fabric API allows.
        return storage.computeIfAbsent(
                new SavedData.Factory<>(
                        () -> new SceneStorage(level), (tag, registries) -> load(level, tag), null),
                NAME);
    }

    void add(SceneRun run) {
        run.attach(level, this);
        runs.put(run.uuid(), run);
        setDirty();
    }

    void remove(UUID entity) {
        toRemove.add(entity);
        setDirty();
    }

    void tick() {
        if (runs.isEmpty() && toRemove.isEmpty()) {
            return;
        }
        List<SceneRun> ticking = List.copyOf(runs.values());
        for (SceneRun run : ticking) {
            if (!run.isOver()) {
                run.tick();
            }
        }
        sweep();
    }

    /** Takes out what is over. */
    void sweep() {
        if (runs.values().removeIf(SceneRun::isOver)) {
            setDirty();
        }
        if (toRemove.removeIf(
                uuid -> {
                    Entity entity = level.getEntity(uuid);
                    if (entity != null) {
                        entity.discard();
                    }
                    return entity != null;
                })) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        runs.values().stream()
                .filter(run -> !run.isOver() && !run.transientScene)
                .forEach(run -> list.add(run.save()));
        tag.put("runs", list);
        ListTag remove = new ListTag();
        toRemove.forEach(uuid -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("entity", uuid);
            remove.add(entry);
        });
        tag.put("remove", remove);
        return tag;
    }

    static SceneStorage load(ServerLevel level, CompoundTag tag) {
        SceneStorage storage = new SceneStorage(level);
        ListTag remove = tag.getList("remove", Tag.TAG_COMPOUND);
        for (int i = 0; i < remove.size(); i++) {
            storage.toRemove.add(remove.getCompound(i).getUUID("entity"));
        }
        ListTag list = tag.getList("runs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            SceneRun.load(list.getCompound(i), level, storage)
                    .ifPresent(run -> storage.runs.put(run.uuid(), run));
        }
        return storage;
    }
}
