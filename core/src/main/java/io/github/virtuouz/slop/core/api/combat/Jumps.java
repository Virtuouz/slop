package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.combat.JumpUses;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * One jump, one use. Whatever makes something more of a player's jump from the ground, such as a
 * leap or a step through a rift, is asked here in a fixed order, and the first that wants the jump
 * has it. The others don't hear of it, so they spend nothing on it either.
 */
public final class Jumps {
    /** Something that makes more of a jump. */
    @FunctionalInterface
    public interface Use {
        /**
         * Whether to take this jump. Called while the game still checks the player's movement and
         * would undo a change to it, so only decide here.
         *
         * @return what to do at the end of this tick, or null to leave the jump to the next one.
         *     Not wearing it, resting and a refusal of {@link MayMove} are all reasons to leave it
         */
        Runnable take(ServerPlayer player);
    }

    private Jumps() {}

    /**
     * Call once, while the mod starts.
     *
     * @param order lower ones are asked first. What the player has to prepare goes before what any
     *     jump can set off. With the same order, the ID decides
     * @throws IllegalStateException if the ID is taken
     */
    public static void use(ResourceLocation id, int order, Use use) {
        JumpUses.add(id, order, use);
    }
}
