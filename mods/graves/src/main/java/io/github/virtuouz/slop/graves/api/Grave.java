package io.github.virtuouz.slop.graves.api;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A grave as it was when somebody asked. Changing the items here changes nothing in the grave.
 *
 * @param position where it stands. It moves if the ground below it breaks away
 * @param cause the death message
 * @param diedAt in milliseconds, as {@link System#currentTimeMillis()} counts
 * @param secondsLeft of the owner's played time
 * @param experience in points
 * @param worth how much it was worth when its time was up, if it was saved, else 0: 1 is as good as
 *     crafted diamond gear. A price goes by it
 * @param paid whether its owner has paid to have it back, see {@link Graves#redeem}
 */
public record Grave(
        UUID id,
        UUID owner,
        String ownerName,
        ResourceKey<Level> level,
        Vec3 position,
        Component cause,
        long diedAt,
        int secondsLeft,
        State state,
        List<ItemStack> items,
        int experience,
        double worth,
        boolean paid) {
    public enum State {
        /** Stands in the world, and its time runs. */
        STANDING,
        /** Its time is up. It pops as soon as somebody is near. */
        DUE,
        /**
         * Saved by a {@link GraveEvents.TimeUp}: in the world's save, but no longer in the world.
         */
        SAVED
    }
}
