package io.github.virtuouz.slop.graves.api;

import io.github.virtuouz.slop.graves.impl.Compasses;
import io.github.virtuouz.slop.graves.impl.GraveStore;
import io.github.virtuouz.slop.graves.impl.Taking;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Asking about graves and giving them back. On the server's thread. */
public final class Graves {
    public enum Given {
        /** The grave is empty and gone. */
        ALL,
        /** What didn't fit is still in it. */
        PART,
        /** Nothing fit. */
        NOTHING,
        /** There is no such grave, or it couldn't be saved. Nothing has changed. */
        NOT_POSSIBLE
    }

    private Graves() {}

    /** All graves of a player that still hold something, the newest first. Saved ones too. */
    public static List<Grave> of(MinecraftServer server, UUID owner) {
        return GraveStore.of(server).views(owner);
    }

    public static Optional<Grave> get(MinecraftServer server, UUID grave) {
        return GraveStore.of(server).view(grave);
    }

    /**
     * Gives a player what is in a grave, as if they had used it. Whoever calls this decides whether
     * they may have it: it isn't asked here whose grave it is or how far away.
     */
    public static Given give(ServerPlayer player, UUID grave) {
        return Taking.give(player, grave);
    }

    /**
     * Gives the owner of a grave a new compass for it, or has it wait for room. The one they had
     * stops working, so there is never more than one for a grave.
     *
     * @return false if the grave isn't theirs or no longer stands in the world
     */
    public static boolean compass(ServerPlayer player, UUID grave) {
        return Compasses.again(player, grave);
    }

    /**
     * What a player's grave that popped last held and nobody picked up in time: it despawned,
     * burned or was lost in the void. As these items are gone, some may be given back without
     * doubling any. Empty until then.
     */
    public static List<ItemStack> lost(MinecraftServer server, UUID owner) {
        return GraveStore.of(server).clocks().lost(owner);
    }

    /**
     * Takes one of {@link #lost} off that list, for whoever gives it back.
     *
     * @param index in that list
     */
    public static ItemStack takeLost(MinecraftServer server, UUID owner, int index) {
        return GraveStore.of(server).clocks().takeLost(owner, index);
    }
}
