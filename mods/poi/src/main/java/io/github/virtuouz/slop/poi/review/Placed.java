package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The places that the commands put into one dimension, saved with it: they are no structures of the
 * world, and {@code explain} has to know them after a restart too.
 */
final class Placed extends SavedData {
    private static final String NAME = "slop_poi_placed";
    private static final String PLACES = "places";

    private static final Factory<Placed> FACTORY = new Factory<>(Placed::new, Placed::load, null);

    /** The newest last. */
    private final List<SavedPlace> places = new ArrayList<>();

    static Placed of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Remembers a place, and forgets those it was built over. */
    void add(SavedPlace place) {
        BoundingBox bounds = Outline.of(place);
        places.removeIf(old -> Outline.of(old).intersects(bounds));
        places.add(place);
        setDirty();
    }

    List<SavedPlace> places() {
        return places;
    }

    static Placed load(CompoundTag tag, HolderLookup.Provider registries) {
        Placed placed = new Placed();
        for (Tag entry : tag.getList(PLACES, Tag.TAG_COMPOUND)) {
            Optional<SavedPlace> read = SavedPlace.CODEC.parse(NbtOps.INSTANCE, entry).result();
            if (read.isPresent()) {
                placed.places.add(read.get());
            } else {
                SlopPoi.LOGGER.warn(
                        "A place put there by a command can't be read and is forgotten");
            }
        }
        return placed;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (SavedPlace place : places) {
            SavedPlace.CODEC.encodeStart(NbtOps.INSTANCE, place).result().ifPresent(list::add);
        }
        tag.put(PLACES, list);
        return tag;
    }
}
