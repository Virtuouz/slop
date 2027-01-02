package io.github.virtuouz.slop.combat.impl.weapon;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** World endpoints for clips whose authored cable is retargeted at runtime. */
public final class Cables {
    public record Start(String socket, Vec3 before, Vec3 point) {}

    private static final StreamCodec<io.netty.buffer.ByteBuf, Start> START =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(64),
                    Start::socket,
                    ByteBufCodecs.fromCodec(Vec3.CODEC),
                    Start::before,
                    ByteBufCodecs.fromCodec(Vec3.CODEC),
                    Start::point,
                    Start::new);

    public record End(int slot, Vec3 before, Vec3 point, float length, long tick, Start start) {}

    private static final AttachmentType<List<End>> ENDS =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:cable_ends"),
                    b ->
                            b.syncWith(
                                    StreamCodec.composite(
                                                    ByteBufCodecs.VAR_INT,
                                                    End::slot,
                                                    ByteBufCodecs.fromCodec(Vec3.CODEC),
                                                    End::before,
                                                    ByteBufCodecs.fromCodec(Vec3.CODEC),
                                                    End::point,
                                                    ByteBufCodecs.FLOAT,
                                                    End::length,
                                                    ByteBufCodecs.VAR_LONG,
                                                    End::tick,
                                                    START,
                                                    End::start,
                                                    End::new)
                                            .apply(ByteBufCodecs.list(8)),
                                    AttachmentSyncPredicate.all()));

    public static List<End> view(Player player) {
        return player.getAttachedOrElse(ENDS, List.of());
    }

    static void clear(ServerPlayer player) {
        player.removeAttached(ENDS);
    }

    static void tell(ServerPlayer owner, int slot, Vec3 position, float length) {
        socket(owner, slot, "hand", owner.getRopeHoldPosition(1), position, length);
    }

    public static void span(ServerPlayer owner, int slot, Vec3 from, Vec3 to, float length) {
        socket(owner, slot, "", from, to, length);
    }

    /** Name an authored socket. The world fallback also covers idle frames between clips. */
    public static void socket(
            ServerPlayer owner, int slot, String name, Vec3 from, Vec3 position, float length) {
        if (name.length() > 64) throw new IllegalArgumentException("socket");
        Vec3 prior = from;
        if (slot < 0 || slot >= 8 || !Float.isFinite(length))
            throw new IllegalArgumentException("cable");
        var list = new ArrayList<>(view(owner));
        long now = owner.level().getGameTime();
        Vec3 previous = position;
        for (var e : List.copyOf(list)) {
            if (e.slot == slot) {
                if (now - e.tick <= 2) previous = now == e.tick ? e.before : e.point;
                if (now - e.tick <= 2 && name.equals(e.start.socket))
                    prior = now == e.tick ? e.start.before : e.start.point;
                list.remove(e);
            } else if (now - e.tick > 3) list.remove(e);
        }
        if (length > 0)
            list.add(new End(slot, previous, position, length, now, new Start(name, prior, from)));
        owner.setAttached(ENDS, List.copyOf(list));
    }
}
