package io.github.virtuouz.slop.combat.impl.weapon;

import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Server chooses the latch, limits and optional mantle. Input is integrated locally. */
public record Tether(long start, Vec3 pin, Vec3 lip, Winch.Line line) {
    private static final AttachmentType<Tether> ACTIVE =
            AttachmentRegistry.<Tether>create(
                    ResourceLocation.parse("slop_combat:tether"),
                    b ->
                            b.syncWith(
                                    StreamCodec.composite(
                                            ByteBufCodecs.VAR_LONG,
                                            Tether::start,
                                            ByteBufCodecs.fromCodec(Vec3.CODEC),
                                            Tether::pin,
                                            ByteBufCodecs.fromCodec(Vec3.CODEC),
                                            Tether::lip,
                                            ByteBufCodecs.DOUBLE,
                                            (Tether t) -> t.line.initial(),
                                            ByteBufCodecs.DOUBLE,
                                            (Tether t) -> t.line.range(),
                                            ByteBufCodecs.DOUBLE,
                                            (Tether t) -> t.line.extra(),
                                            (start, pin, lip, length, range, extra) ->
                                                    new Tether(
                                                            start,
                                                            pin,
                                                            lip,
                                                            new Winch.Line(length, range, extra))),
                                    AttachmentSyncPredicate.all()));

    public record Drop(long start) implements CustomPacketPayload {
        static final Type<Drop> ID = new Type<>(ResourceLocation.parse("slop_combat:unhook"));

        public Type<Drop> type() {
            return ID;
        }
    }

    public static void register() {
        io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks.register();
        PayloadTypeRegistry.playC2S()
                .register(Drop.ID, ByteBufCodecs.VAR_LONG.map(Drop::new, Drop::start));
        ServerPlayNetworking.registerGlobalReceiver(
                Drop.ID,
                (msg, ctx) -> {
                    Tether t = of(ctx.player());
                    if (t != null && t.start == msg.start) {
                        io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks.released(
                                ctx.player(), msg.start);
                        clear(ctx.player());
                    }
                });
    }

    public static Tether of(Player p) {
        return p.getAttached(ACTIVE);
    }

    public static void clear(ServerPlayer p) {
        p.removeAttached(ACTIVE);
    }

    public void sync(ServerPlayer p) {
        p.setAttached(ACTIVE, this);
    }

    public boolean mantle() {
        return !pin.equals(lip);
    }

    public boolean blocked(Player p) {
        Vec3 eye = p.getEyePosition();
        var hit =
                p.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        pin,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        p));
        return hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceTo(pin) > .04;
    }
}
