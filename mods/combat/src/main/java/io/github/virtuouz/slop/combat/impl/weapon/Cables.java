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
    public record Start(
            String socket, Vec3 before, Vec3 point, int source, int target, boolean taut) {
        static final StreamCodec<io.netty.buffer.ByteBuf, Start> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(64),
                        Start::socket,
                        ByteBufCodecs.fromCodec(Vec3.CODEC),
                        Start::before,
                        ByteBufCodecs.fromCodec(Vec3.CODEC),
                        Start::point,
                        ByteBufCodecs.VAR_INT,
                        Start::source,
                        ByteBufCodecs.VAR_INT,
                        Start::target,
                        ByteBufCodecs.BOOL,
                        Start::taut,
                        Start::new);

        public Start(String socket, Vec3 before, Vec3 point) {
            this(socket, before, point, 0, 0, false);
        }
    }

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
                                                    Start.CODEC,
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
        bind(owner, slot, name, from, position, length, 0, 0, false);
    }

    /** Entity IDs retarget a tensioned span to the rendered bodies. Zero keeps a world point. */
    public static void bind(
            ServerPlayer owner,
            int slot,
            String name,
            Vec3 from,
            Vec3 position,
            float length,
            int source,
            int target,
            boolean taut) {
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
            list.add(
                    new End(
                            slot,
                            previous,
                            position,
                            length,
                            now,
                            new Start(name, prior, from, source, target, taut)));
        owner.setAttached(ENDS, List.copyOf(list));
    }
}
