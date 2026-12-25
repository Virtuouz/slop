package io.github.virtuouz.slop.bosses.celophane;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** What the End remembers of her coming. */
final class ArrivalSaved extends SavedData {
    private static final String NAME = "slop_bosses_celophane";

    CelophaneArrival.State state = CelophaneArrival.State.NONE;
    // The run of the scene, while it plays.
    UUID run;
    // The island has been cleared for this arrival.
    boolean cleared;
    // Her reset of the island is under way.
    boolean clearing;
    // The whole scene has been shown in this world: later ones are short.
    boolean seen;

    static ArrivalSaved get(ServerLevel end) {
        return end.getDataStorage()
                .computeIfAbsent(
                        new SavedData.Factory<>(
                                ArrivalSaved::new, (tag, registries) -> load(tag), null),
                        NAME);
    }

    private static ArrivalSaved load(CompoundTag tag) {
        ArrivalSaved saved = new ArrivalSaved();
        String state = tag.getString("state");
        for (CelophaneArrival.State known : CelophaneArrival.State.values()) {
            if (known.name().toLowerCase(Locale.ROOT).equals(state)) {
                saved.state = known;
            }
        }
        if (tag.hasUUID("run")) {
            saved.run = tag.getUUID("run");
        }
        saved.cleared = tag.getBoolean("cleared");
        saved.clearing = tag.getBoolean("clearing");
        saved.seen = tag.getBoolean("seen");
        return saved;
    }

    static void reload(ServerLevel end) {
        CompoundTag tag = get(end).save(new CompoundTag(), end.registryAccess());
        end.getDataStorage().set(NAME, load(tag));
        get(end).setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("state", state.name().toLowerCase(Locale.ROOT));
        if (run != null) {
            tag.putUUID("run", run);
        }
        tag.putBoolean("cleared", cleared);
        tag.putBoolean("clearing", clearing);
        tag.putBoolean("seen", seen);
        return tag;
    }
}
