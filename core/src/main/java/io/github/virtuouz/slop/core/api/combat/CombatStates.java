package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * States of the combat engine: something that is true of a body for a time, by a file in {@code
 * slop_combat/state}. For mods that give, count or use up one themselves. Only on the server's
 * thread. Without the engine nobody has a state.
 */
public final class CombatStates {
    /** What the combat engine does. */
    public interface Engine {
        int give(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by);

        int count(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by);

        int take(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by);
    }

    private static final Engine NONE =
            new Engine() {
                @Override
                public int give(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                    return 0;
                }

                @Override
                public int count(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                    return 0;
                }

                @Override
                public int take(LivingEntity body, ResourceLocation state, ServerPlayer by) {
                    return 0;
                }
            };

    private static volatile Engine engine = NONE;

    private CombatStates() {}

    /** For the combat engine. */
    public static void provide(Engine states) {
        engine = states;
    }

    /**
     * Gives the body a state, or renews it and counts one higher.
     *
     * @param by who gives it, or null. A player gives one only to those they may hurt, and to
     *     themselves
     * @return how high it counts now, or 0 if it wasn't given
     */
    public static int give(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by) {
        return engine.give(body, state, by);
    }

    /**
     * How high a state counts on a body, or 0 without it.
     *
     * @param by whose count, for a state that counts for each giver. Otherwise it doesn't matter
     */
    public static int count(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by) {
        return engine.count(body, state, by);
    }

    /** Ends a state and returns how high it counted. */
    public static int take(LivingEntity body, ResourceLocation state, @Nullable ServerPlayer by) {
        return engine.take(body, state, by);
    }
}
