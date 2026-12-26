package io.github.virtuouz.slop.bosses.celophane;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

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
    // She has come once: from then on she comes down first and strikes from her place.
    boolean seen;

    // Something of the players' called her, and not the first dragon's death.
    boolean called;
    // The scene that something of the players' asked for, or null for the usual one.
    @Nullable ResourceLocation scene;
    // A shard was used up for the visit that is going on.
    boolean spent;
    // Her fight, whatever body she has in it, and where she stands, from the end of her scene until
    // she has died or left.
    @Nullable UUID her;
    @Nullable BlockPos herPlace;
    // When she was last defeated, in game time, or -1.
    long wonAt = -1;
    // The world has had the shard that every world gets.
    boolean given;
    // So many shards are still to be laid down by the exit portal.
    int owed;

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
        saved.called = tag.getBoolean("called");
        saved.scene = ResourceLocation.tryParse(tag.getString("scene"));
        if (tag.getString("scene").isEmpty()) {
            saved.scene = null;
        }
        saved.spent = tag.getBoolean("spent");
        if (tag.hasUUID("her")) {
            saved.her = tag.getUUID("her");
            saved.herPlace = BlockPos.of(tag.getLong("her_place"));
        }
        saved.wonAt = tag.contains("won_at") ? tag.getLong("won_at") : -1;
        saved.given = tag.getBoolean("given");
        saved.owed = tag.getInt("owed");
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
        tag.putBoolean("called", called);
        if (scene != null) {
            tag.putString("scene", scene.toString());
        }
        tag.putBoolean("spent", spent);
        if (her != null && herPlace != null) {
            tag.putUUID("her", her);
            tag.putLong("her_place", herPlace.asLong());
        }
        tag.putLong("won_at", wonAt);
        tag.putBoolean("given", given);
        tag.putInt("owed", owed);
        return tag;
    }
}
