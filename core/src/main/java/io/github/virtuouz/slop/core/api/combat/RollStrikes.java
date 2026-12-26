package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.combat.RollDashes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The blow right after a roll, and how far it carries the player to whom they look at. Everything
 * that lengthens it offers its blocks here, and the player goes once, as far as the best offer.
 *
 * <p>It is a run and no teleport: walls stop it, it goes over the ground, nothing protects the
 * player on the way, and it ends in front of the target. So it doesn't ask {@link MayMove}. Needs a
 * combat engine, as rolls and swings are its own.
 */
public final class RollStrikes {
    /** Something that carries the player. */
    @FunctionalInterface
    public interface Stride {
        /** How many blocks at most, or 0 for not now. */
        double blocks(ServerPlayer player, boolean heavy);

        /** This offer is the one that carries them. The others spend nothing. */
        default void taken(ServerPlayer player, Entity target) {}
    }

    private RollStrikes() {}

    /**
     * Call once, while the mod starts.
     *
     * @throws IllegalStateException if the ID is taken
     */
    public static void offer(ResourceLocation id, Stride stride) {
        RollDashes.add(id, stride);
    }
}
