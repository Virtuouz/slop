package io.github.virtuouz.slop.downed.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * What happens to those who go down, on the server. A death at the end is an ordinary death: use
 * Fabric's {@code ServerLivingEntityEvents.AFTER_DEATH} for it.
 */
public final class DownedEvents {
    /** Whether somebody goes down instead of dying. The first no counts, and they die. */
    public static final Event<AllowDown> ALLOW_DOWN =
            EventFactory.createArrayBacked(
                    AllowDown.class,
                    listeners ->
                            (player, source) -> {
                                for (AllowDown listener : listeners) {
                                    if (!listener.allow(player, source)) {
                                        return false;
                                    }
                                }
                                return true;
                            });

    /** Somebody went down. */
    public static final Event<Down> DOWN =
            EventFactory.createArrayBacked(
                    Down.class,
                    listeners ->
                            (player, source) -> {
                                for (Down listener : listeners) {
                                    listener.down(player, source);
                                }
                            });

    /** Whether somebody may get up. The first no counts, and they stay down. */
    public static final Event<AllowUp> ALLOW_UP =
            EventFactory.createArrayBacked(
                    AllowUp.class,
                    listeners ->
                            (player, cause, helper) -> {
                                for (AllowUp listener : listeners) {
                                    if (!listener.allow(player, cause, helper)) {
                                        return false;
                                    }
                                }
                                return true;
                            });

    /** Somebody got up. */
    public static final Event<Up> UP =
            EventFactory.createArrayBacked(
                    Up.class,
                    listeners ->
                            (player, cause, helper) -> {
                                for (Up listener : listeners) {
                                    listener.up(player, cause, helper);
                                }
                            });

    private DownedEvents() {}

    @FunctionalInterface
    public interface AllowDown {
        boolean allow(ServerPlayer player, DamageSource source);
    }

    @FunctionalInterface
    public interface Down {
        void down(ServerPlayer player, DamageSource source);
    }

    @FunctionalInterface
    public interface AllowUp {
        /**
         * @param cause the way, or what a mod called it
         * @param helper the player themselves if nobody else did it
         */
        boolean allow(ServerPlayer player, ResourceLocation cause, ServerPlayer helper);
    }

    @FunctionalInterface
    public interface Up {
        void up(ServerPlayer player, ResourceLocation cause, ServerPlayer helper);
    }
}
