package io.github.virtuouz.slop.magic.api;

import io.github.virtuouz.slop.magic.impl.cast.States;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a spell gives a player for some seconds, such as shots that split. The action {@code
 * slop_magic:grant} gives it. Whoever it concerns asks {@link #get}: a state does nothing by
 * itself. It ends with death and when the player leaves.
 */
public final class SpellStates {
    private SpellStates() {}

    /** What a state is like. */
    public interface Kind {
        /** Shows everybody near that the player has it. Every fourth tick. */
        void draw(ServerPlayer player, Given given);

        /** See {@link SpellAction#blows}. */
        default double blows(double seconds, double amount, double shots) {
            return 0;
        }
    }

    /**
     * @param cast the spell it came from
     * @param amount what the spell's file says, which each state reads in its own way
     * @param until the server's tick at which it ends
     */
    public record Given(Cast cast, double amount, int until) {}

    /**
     * Call once, while the mod starts, on the server and in players' games.
     *
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, Kind kind) {
        States.register(id, kind);
    }

    public static Optional<Given> get(ServerPlayer player, ResourceLocation state) {
        return States.get(player, state);
    }

    /** Ends it early, such as when it was good for one hit. */
    public static void end(ServerPlayer player, ResourceLocation state) {
        States.end(player, state);
    }
}
