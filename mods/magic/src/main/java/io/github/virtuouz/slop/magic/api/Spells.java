package io.github.virtuouz.slop.magic.api;

import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.cast.Release;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Casting for other mods. Everything here happens on the server's thread. */
public final class Spells {
    /** Before a spell is cast. If a listener returns false, it isn't, and doesn't rest either. */
    public static final Event<Before> BEFORE =
            EventFactory.createArrayBacked(
                    Before.class,
                    listeners ->
                            (caster, spell, source) -> {
                                for (Before listener : listeners) {
                                    if (!listener.allow(caster, spell, source)) {
                                        return false;
                                    }
                                }
                                return true;
                            });

    /** After a spell was cast. */
    public static final Event<After> AFTER =
            EventFactory.createArrayBacked(
                    After.class,
                    listeners ->
                            cast -> {
                                for (After listener : listeners) {
                                    listener.cast(cast);
                                }
                            });

    private Spells() {}

    /**
     * Casts a spell where the player looks. The one way for books, staffs, commands and mods.
     *
     * @return whether it was cast: not if there is no such spell, it still rests, or the player can
     *     do nothing just now
     */
    public static boolean cast(ServerPlayer caster, ResourceLocation spell, Source source) {
        return Release.cast(caster, spell, source);
    }

    /** How many ticks the player's spell still rests, 0 if it is ready. */
    public static int rest(ServerPlayer player, ResourceLocation spell) {
        return Cooldowns.left(player, spell);
    }

    /** Lets something of a spell run on from the next tick. For {@link SpellAction#run}. */
    public static void start(Cast cast, Running running) {
        Runs.start(cast, running);
    }

    @FunctionalInterface
    public interface Before {
        boolean allow(ServerPlayer caster, ResourceLocation spell, Source source);
    }

    @FunctionalInterface
    public interface After {
        void cast(Cast cast);
    }
}
