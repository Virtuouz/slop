package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.WornPlace;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The places of other mods. A mistake in one of them must not cost any item. */
public final class WornPlaces {
    private static final Map<ResourceLocation, WornPlace> ALL = new LinkedHashMap<>();

    private WornPlaces() {}

    public static void add(ResourceLocation id, WornPlace place) {
        if (ALL.putIfAbsent(id, place) != null) {
            throw new IllegalArgumentException("There is a place " + id + " already");
        }
    }

    /** What a player has in these places now, the stacks themselves. */
    static List<Kept> of(ServerPlayer player) {
        List<Kept> worn = new ArrayList<>();
        ALL.forEach((id, place) -> {
            try {
                ItemStack stack = place.get(player);
                if (!stack.isEmpty()) {
                    worn.add(new Kept(Kept.NO_SLOT, id, stack, null));
                }
            } catch (RuntimeException e) {
                SlopGraves.LOGGER.error("The place {} failed", id, e);
            }
        });
        return worn;
    }

    /** Whether it can go back where it was worn. */
    static boolean takes(ServerPlayer player, Kept kept) {
        WornPlace place = kept.place() == null ? null : ALL.get(kept.place());
        if (place == null || !kept.known()) {
            return false;
        }
        try {
            return place.get(player).isEmpty() && place.accepts(player, kept.stack().copy());
        } catch (RuntimeException e) {
            SlopGraves.LOGGER.error("The place {} failed", kept.place(), e);
            return false;
        }
    }

    static void put(ServerPlayer player, Kept kept) {
        WornPlace place = ALL.get(kept.place());
        try {
            place.put(player, kept.stack().copy());
        } catch (RuntimeException e) {
            SlopGraves.LOGGER.error("The place {} failed", kept.place(), e);
            // The grave has given it away already.
            if (place.get(player).isEmpty()) {
                player.drop(kept.stack().copy(), false);
            }
        }
    }
}
