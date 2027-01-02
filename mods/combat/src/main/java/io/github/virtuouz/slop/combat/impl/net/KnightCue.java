package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.StepWay;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;

/** Sent only after acceptance. Offset -1 joins a reactive take at its first contact. */
public record KnightCue(int actor, String clip, int offset, float damage, double tempo)
        implements CustomPacketPayload {
    public static final Type<KnightCue> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "knight_pose"));
    static final StreamCodec<FriendlyByteBuf, KnightCue> CODEC =
            StreamCodec.of(
                    (b, m) -> {
                        b.writeVarInt(m.actor);
                        b.writeUtf(m.clip);
                        b.writeByte(m.offset);
                        b.writeFloat(m.damage);
                        b.writeDouble(m.tempo);
                    },
                    b ->
                            new KnightCue(
                                    b.readVarInt(),
                                    b.readUtf(),
                                    b.readByte(),
                                    b.readFloat(),
                                    b.readDouble()));

    @Override
    public Type<KnightCue> type() {
        return TYPE;
    }

    public static String direction(ServerPlayer player, StepWay way) {
        return switch (player.getMainArm() == HumanoidArm.LEFT ? way.mirrored() : way) {
            case LEFT -> "Left";
            case RIGHT -> "Right";
            case BACK -> "Back";
            default -> "Forward";
        };
    }

    public static void play(ServerPlayer p, String clip, int offset) {
        send(p, clip, offset, 0);
    }

    public static void send(ServerPlayer p, String clip, int offset, float damage) {
        io.github.virtuouz.slop.combat.impl.KnightClock.mark(p, "cue " + clip + " " + offset);
        var m =
                new KnightCue(
                        p.getId(),
                        clip,
                        offset,
                        damage,
                        io.github.virtuouz.slop.combat.impl.ShieldRules.tempo());
        if (ServerPlayNetworking.canSend(p, TYPE)) ServerPlayNetworking.send(p, m);
        for (var watcher : PlayerLookup.tracking(p))
            if (watcher != p && ServerPlayNetworking.canSend(watcher, TYPE))
                ServerPlayNetworking.send(watcher, m);
    }
}
