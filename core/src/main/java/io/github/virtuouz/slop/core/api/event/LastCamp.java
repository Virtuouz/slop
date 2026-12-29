package io.github.virtuouz.slop.core.api.event;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Optional answers on the server thread. Neither a grave nor a working fire changes hands. */
public final class LastCamp {
    private LastCamp() {}

    /** A picture only. The provider must check the player and offer again on delivery. */
    public record Offer(UUID grave, UUID drop, ItemStack picture) {}

    public interface Losses {
        Optional<Offer> offer(ServerPlayer player);

        /** Delivers directly into the owner's inventory, at most once per grave. */
        boolean claim(ServerPlayer player, Offer offer);
    }

    /**
     * Horizontal offsets from the fire, or zero for unknown. The foot is one step from the pillow.
     */
    public record Look(BlockState fire, BlockPos bed, Direction foot, BlockPos chest) {}

    private static Losses losses;
    private static Function<ServerPlayer, Optional<Look>> looks = player -> Optional.empty();

    public static void provideLosses(Losses provider) {
        losses = provider;
    }

    public static void provideLooks(Function<ServerPlayer, Optional<Look>> provider) {
        looks = provider;
    }

    public static Optional<Offer> lost(ServerPlayer player) {
        return losses == null ? Optional.empty() : losses.offer(player);
    }

    public static boolean claim(ServerPlayer player, Offer offer) {
        return losses != null && losses.claim(player, offer);
    }

    public static Optional<Look> look(ServerPlayer player) {
        return looks.apply(player);
    }
}
