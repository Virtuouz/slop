package io.github.virtuouz.slop.core.api.poi;

import io.github.virtuouz.slop.core.SlopCore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Places that keep room for a boss say what they want by ID, and the mod that has that boss
 * registers a provider for it. Neither needs to know the other.
 */
public final class BossSlots {
    private static final Map<ResourceLocation, Provider> PROVIDERS = new ConcurrentHashMap<>();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private BossSlots() {}

    /**
     * @param id what is asked for
     * @param pos where it should stand: the middle of the free floor
     * @param facing toward the way it is come at from
     * @param room the room inside its walls
     * @param place the kind of place
     */
    public record Slot(
            ResourceLocation id,
            ServerLevel level,
            BlockPos pos,
            Direction facing,
            BoundingBox room,
            ResourceLocation place) {}

    public enum Answer {
        /** The boss is there. It must stay until it is killed: the slot is never asked again. */
        FILLED,
        /** Ask again later, such as while a gate is closed. */
        NOT_NOW,
        /** Never, such as if the config has switched the boss off. */
        DECLINED,
        /** The provider threw. A provider doesn't answer this itself. */
        FAILED
    }

    @FunctionalInterface
    public interface Provider {
        /**
         * Called on the server thread, with a player near the slot. What a gate says and telling
         * players its hint is the provider's part.
         */
        Answer fill(Slot slot);
    }

    /** Registering an ID again replaces it. */
    public static void register(ResourceLocation id, Provider provider) {
        PROVIDERS.put(id, provider);
    }

    public static boolean provided(ResourceLocation id) {
        return PROVIDERS.containsKey(id);
    }

    /** Asks the provider of the slot's ID. Without one the answer is {@link Answer#DECLINED}. */
    public static Answer fill(Slot slot) {
        Provider provider = PROVIDERS.get(slot.id());
        if (provider == null) {
            return Answer.DECLINED;
        }
        try {
            return provider.fill(slot);
        } catch (RuntimeException | LinkageError e) {
            // Once for each slot: it is asked again and again.
            if (FAILED.add(slot.id() + " " + slot.level().dimension().location() + slot.pos())) {
                SlopCore.LOGGER.error(
                        "The provider {} of {} failed for the slot at {}",
                        provider.getClass().getName(),
                        slot.id(),
                        slot.pos(),
                        e);
            }
            return Answer.FAILED;
        }
    }
}
