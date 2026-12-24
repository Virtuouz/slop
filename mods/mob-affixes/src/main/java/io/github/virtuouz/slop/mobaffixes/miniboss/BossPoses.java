package io.github.virtuouz.slop.mobaffixes.miniboss;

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
import net.minecraft.network.codec.ByteBufCodecs;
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
     * @param serial changes with every move, so the same one twice in a row plays twice
     */
    public record Pose(
            int entity, String title, String move, int strikeIn, int serial, boolean enraged)
            implements CustomPacketPayload {
        public static final Type<Pose> TYPE = new Type<>(SlopMobAffixes.id("boss_pose"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pose> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Pose::entity,
                        ByteBufCodecs.STRING_UTF8,
                        Pose::title,
                        ByteBufCodecs.STRING_UTF8,
                        Pose::move,
                        ByteBufCodecs.VAR_INT,
                        Pose::strikeIn,
                        ByteBufCodecs.VAR_INT,
                        Pose::serial,
                        ByteBufCodecs.BOOL,
                        Pose::enraged,
                        Pose::new);

        @Override
        public Type<Pose> type() {
            return TYPE;
        }
    }

    private record Playing(String move, long strikeAt, int serial) {}

    private static final AttachmentType<Playing> PLAYING =
            AttachmentRegistry.create(SlopMobAffixes.id("playing"));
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
                send(mob, List.of(player));
            }
        });
    }

    public static void play(Mob mob, String move, int strikeIn) {
        Playing last = mob.getAttached(PLAYING);
        mob.setAttached(
                PLAYING,
                new Playing(
                        move,
                        mob.level().getGameTime() + strikeIn,
                        last == null ? 1 : last.serial + 1));
        update(mob);
    }

    public static void stop(Mob mob) {
        Playing last = mob.getAttached(PLAYING);
        if (last != null && !last.move.isEmpty()) {
            mob.setAttached(PLAYING, new Playing("", 0, last.serial));
            update(mob);
        }
    }

    /** Sends its current state again, such as after it became enraged. */
    public static void update(Mob mob) {
        send(mob, PlayerLookup.tracking(mob));
    }

    private static void send(Mob mob, Iterable<ServerPlayer> players) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (titles.contains(keyword)) {
                send(pose(mob, keyword), players);
                return;
            }
        }
        // Lower tiers have moves too, shown by their tier look.
        if (mob.hasAttached(PLAYING)) {
            send(pose(mob, null), players);
        }
    }

    private static void send(Pose pose, Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            if (ServerPlayNetworking.canSend(player, Pose.TYPE)) {
                ServerPlayNetworking.send(player, pose);
            }
        }
    }

    /**
     * What a player who starts to see the mob now should be told.
     *
     * @param title null for a mob without one, which is never enraged
     */
    public static Pose pose(Mob mob, @Nullable Keyword title) {
        Playing playing = mob.getAttached(PLAYING);
        int strikeIn = playing == null ? 0 : (int) (playing.strikeAt - mob.level().getGameTime());
        // Too late to show a move that has already struck.
        String move = strikeIn > 0 ? playing.move : "";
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
                playing == null ? 0 : playing.serial,
                enraged);
    }
}
