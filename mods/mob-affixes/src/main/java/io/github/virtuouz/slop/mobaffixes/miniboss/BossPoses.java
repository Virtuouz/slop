package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * Tells players which titled minibosses they see and what those are doing, so that their game can
 * show the custom model. Only sent to players who have this mod: the others see the normal mob.
 */
public final class BossPoses {
    /** Below this share of its health a titled miniboss is enraged. */
    public static final String ENRAGE_HEALTH = "enrage_health";

    /**
     * @param entity the mob's ID in this session
     * @param title the keyword ID, which names the model, or empty for a mob without one
     * @param move the animation to play, or empty for none
     * @param strikeIn ticks until the move strikes
     * @param windUp ticks from its start to its strike, more than the above for one who joins late
     * @param serial changes with every move, so the same one twice in a row plays twice
     * @param loop the animation to repeat while no move plays, or empty for idle and walking
     * @param glow how bright the glowing parts are, from 0 to 1
     */
    public record Pose(
            int entity,
            String title,
            String move,
            int strikeIn,
            int windUp,
            int serial,
            boolean enraged,
            String loop,
            float glow)
            implements CustomPacketPayload {
        // A new name whenever the layout changes, so old and new versions don't misread each other.
        public static final Type<Pose> TYPE = new Type<>(SlopMobAffixes.id("boss_pose_3"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pose> CODEC =
                CustomPacketPayload.codec(Pose::write, Pose::read);

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeVarInt(entity);
            buffer.writeUtf(title);
            buffer.writeUtf(move);
            buffer.writeVarInt(strikeIn);
            buffer.writeVarInt(windUp);
            buffer.writeVarInt(serial);
            buffer.writeBoolean(enraged);
            buffer.writeUtf(loop);
            buffer.writeFloat(glow);
        }

        private static Pose read(RegistryFriendlyByteBuf buffer) {
            return new Pose(
                    buffer.readVarInt(),
                    buffer.readUtf(),
                    buffer.readUtf(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readBoolean(),
                    buffer.readUtf(),
                    buffer.readFloat());
        }

        @Override
        public Type<Pose> type() {
            return TYPE;
        }
    }

    private record Playing(String move, int strikeIn, long strikeAt, int serial) {}

    private static final AttachmentType<Playing> PLAYING =
            AttachmentRegistry.create(SlopMobAffixes.id("playing"));
    private static final AttachmentType<String> LOOP =
            AttachmentRegistry.create(SlopMobAffixes.id("loop"));
    private static final AttachmentType<Float> GLOW =
            AttachmentRegistry.create(SlopMobAffixes.id("glow"));
    private static Set<Keyword> titles = Set.of();

    private BossPoses() {}

    /**
     * @param withModels the titles that have a custom model
     */
    public static void register(Set<Keyword> withModels) {
        titles = withModels;
        PayloadTypeRegistry.playS2C().register(Pose.TYPE, Pose.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof Mob mob) {
                send(mob, List.of(player), true);
            }
        });
    }

    /** Returns what to give {@link #stop(Mob, int)} to stop this one and no later one. */
    public static int play(Mob mob, String move, int strikeIn) {
        Playing last = mob.getAttached(PLAYING);
        int serial = last == null ? 1 : last.serial + 1;
        mob.setAttached(
                PLAYING, new Playing(move, strikeIn, mob.level().getGameTime() + strikeIn, serial));
        update(mob);
        return serial;
    }

    public static void stop(Mob mob) {
        Playing last = mob.getAttached(PLAYING);
        if (last != null && !last.move.isEmpty()) {
            mob.setAttached(PLAYING, new Playing("", 0, 0, last.serial));
            update(mob);
        }
    }

    public static void stop(Mob mob, int serial) {
        Playing last = mob.getAttached(PLAYING);
        if (last != null && last.serial == serial) {
            stop(mob);
        }
    }

    /** The animation to repeat while no move plays, or empty for none. */
    public static void loop(Mob mob, String animation) {
        if (!animation.equals(mob.getAttachedOrElse(LOOP, ""))) {
            mob.setAttached(LOOP, animation.isEmpty() ? null : animation);
            update(mob);
        }
    }

    /** How bright the glowing parts of the model are, from 0 to 1. */
    public static void glow(Mob mob, float brightness) {
        float glow = Math.clamp(brightness, 0, 1);
        if (glow != mob.getAttachedOrElse(GLOW, 1F)) {
            mob.setAttached(GLOW, glow == 1 ? null : glow);
            update(mob);
        }
    }

    /** Sends its current state again, such as after it became enraged. */
    public static void update(Mob mob) {
        send(mob, PlayerLookup.tracking(mob), false);
    }

    private static void send(Mob mob, Iterable<ServerPlayer> players, boolean isNew) {
        Parts.NETWORK.enter();
        try {
            sendUnmeasured(mob, players, isNew);
        } finally {
            Parts.NETWORK.exit();
        }
    }

    private static void sendUnmeasured(Mob mob, Iterable<ServerPlayer> players, boolean isNew) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (titles.contains(keyword)) {
                send(pose(mob, keyword, isNew), players);
                return;
            }
        }
        // Lower tiers have moves too, shown by their tier look. When something changed they are
        // told,
        // even if that was the end of a loop.
        if (!isNew || mob.hasAttached(PLAYING) || mob.hasAttached(LOOP) || mob.hasAttached(GLOW)) {
            send(pose(mob, null, isNew), players);
        }
    }

    private static void send(Pose pose, Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            if (ServerPlayNetworking.canSend(player, Pose.TYPE)) {
                ServerPlayNetworking.send(player, pose);
            }
        }
    }

    /** The move whose animation is winding up, or null. */
    @Nullable
    public static String windingUp(Mob mob) {
        Playing playing = mob.getAttached(PLAYING);
        return playing != null && playing.strikeAt > mob.level().getGameTime()
                ? playing.move
                : null;
    }

    /**
     * What a player who starts to see the mob now should be told.
     *
     * @param title null for a mob without one, which is never enraged
     */
    public static Pose pose(Mob mob, @Nullable Keyword title) {
        return pose(mob, title, true);
    }

    private static Pose pose(Mob mob, @Nullable Keyword title, boolean isNew) {
        Playing playing = mob.getAttached(PLAYING);
        String move = "";
        int strikeIn = 0;
        if (playing != null) {
            strikeIn = (int) (playing.strikeAt - mob.level().getGameTime());
            // Too late to show a move that has already struck. Those watching already play it.
            move = isNew && strikeIn <= 0 ? "" : playing.move;
        }
        boolean enraged =
                title != null
                        && mob.getHealth()
                                < mob.getMaxHealth()
                                        * SlopMobAffixes.CONFIG.get().value(title, ENRAGE_HEALTH);
        return new Pose(
                mob.getId(),
                title == null ? "" : title.id(),
                move,
                Math.max(0, strikeIn),
                playing == null ? 0 : playing.strikeIn,
                playing == null ? 0 : playing.serial,
                enraged,
                mob.getAttachedOrElse(LOOP, ""),
                mob.getAttachedOrElse(GLOW, 1F));
    }
}
