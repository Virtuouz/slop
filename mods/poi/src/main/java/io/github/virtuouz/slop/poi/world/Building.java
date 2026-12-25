package io.github.virtuouz.slop.poi.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Builds a place into the running world, with the builder that world generation uses. */
public final class Building {
    private final Prepared place;

    public Building(SavedPlace saved) {
        this.place = Prepared.of(saved);
    }

    /** The part inside one chunk, which should be loaded together with the chunks around it. */
    public void chunk(ServerLevel level, BoundingBox chunk) {
        PoiWorld.BUILDER.build(place, new WorldCanvas(level, chunk, place.saved()));
    }
}
