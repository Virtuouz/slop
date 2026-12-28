package io.github.virtuouz.slop.graves.api;

import io.github.virtuouz.slop.graves.impl.CompassItem;
import io.github.virtuouz.slop.graves.impl.Compasses;
import io.github.virtuouz.slop.graves.impl.GraveStore;
import io.github.virtuouz.slop.graves.impl.Taking;
import io.github.virtuouz.slop.graves.impl.WornPlaces;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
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

    /** The saved graves of a player that wait to be bought back, the newest first. */
    public static List<Grave> saved(MinecraftServer server, UUID owner) {
        return of(server, owner).stream()
                .filter(grave -> grave.state() == Grave.State.SAVED)
                .toList();
    }

    /**
     * Gives the owner a saved grave back for a payment. The payment and the items are saved with
     * the player in one, so that no crash leaves them with neither or both. What doesn't fit stays
     * in the grave, which counts as paid: call this again for the rest.
     *
     * @param pay takes the price from the player's inventory, and nothing else. It only runs if
     *     something can be given and the grave isn't paid for already
     * @return {@link Given#NOT_POSSIBLE} if it isn't a saved grave of theirs or can't be saved.
     *     Then, as after {@link Given#NOTHING}, their inventory is as before
     */
    public static Given redeem(ServerPlayer player, UUID grave, Runnable pay) {
        return Taking.redeem(player, grave, pay);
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
     * Names an item of a mod that keeps others inside, so that no grave compass stays in it where
     * none may be. For when the game starts.
     */
    public static void addContainer(ItemsInside container) {
        CompassItem.add(container);
    }

    /**
     * Names a place of a mod that players wear something in, so that it comes back there. For when
     * the game starts.
     *
     * @param id is saved with the item. If there is no such place any more, the item goes into the
     *     inventory
     */
    public static void addPlace(ResourceLocation id, WornPlace place) {
        WornPlaces.add(id, place);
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
