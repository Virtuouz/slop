package io.github.virtuouz.slop.combat.impl.weapon.harpoon;

import io.github.virtuouz.slop.combat.impl.weapon.*;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** One permission per released latch. A landing cancels it without touching the normal cooldown. */
public final class AirHooks {
    public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Long> FINISH =
            net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.<Long>create(
                    ResourceLocation.parse("slop_combat:harpoon_finish"),
                    b ->
                            b.syncWith(
                                    net.minecraft.network.codec.ByteBufCodecs.VAR_LONG,
                                    net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate
                                            .all()));

    interface Rider extends WeaponRule {
        void recast(ServerPlayer player);
    }

    static final class Trip {
        private int count;
        private long token, ready;
        private boolean open;

        void latch() {
            count++;
            open = false;
        }

        void release(long start, long tick) {
            open = count > 0 && count < 3;
            token = start;
            ready = tick + 3;
        }

        boolean take(long start, long tick) {
            if (!open || start != token || tick < ready) return false;
            open = false;
            return true;
        }

        boolean full() {
            return count >= 3;
        }
    }

    private static final WeakHashMap<ServerPlayer, Trip> trips = new WeakHashMap<>();

    static Trip trip(ServerPlayer p) {
        return trips.computeIfAbsent(p, k -> new Trip());
    }

    public static void latched(ServerPlayer p) {
        trip(p).latch();
    }

    /** A ground contact ends the trip. Changing weapons drops only the permission. */
    private static boolean finished(ServerPlayer p) {
        if (!p.isAlive() || p.hasDisconnected() || (p.onGround() && Tether.of(p) == null))
            return true;
        if (!(WeaponRule.held(p) instanceof Rider) || WeaponSession.staggered(p))
            trips.get(p).open = false;
        return false;
    }

    public static void released(ServerPlayer p, long token) {
        if (!p.onGround() && WeaponRule.held(p) instanceof Rider)
            trip(p).release(token, p.level().getGameTime());
    }

    public record Cast(long token) implements CustomPacketPayload {
        static final Type<Cast> ID = new Type<>(ResourceLocation.parse("slop_combat:air_hook"));

        public Type<Cast> type() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S()
                .register(Cast.ID, ByteBufCodecs.VAR_LONG.map(Cast::new, Cast::token));
        ServerPlayNetworking.registerGlobalReceiver(
                Cast.ID,
                (message, ctx) -> {
                    var p = ctx.player();
                    if (!p.onGround()
                            && p.isAlive()
                            && !WeaponSession.staggered(p)
                            && WeaponRule.held(p) instanceof Rider gun
                            && Tether.of(p) == null
                            && trip(p).take(message.token, p.level().getGameTime())) gun.recast(p);
                });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
                server -> trips.keySet().removeIf(p -> p.server == server && finished(p)));
    }
}
