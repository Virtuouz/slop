package io.github.virtuouz.slop.vigils.obol;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.SafeGround;
import io.github.virtuouz.slop.vigils.journey.Crossing;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.journey.Trip;
import io.github.virtuouz.slop.vigils.journey.TripSounds;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** To another player, through black water. It leads to wherever they are when it ends. */
final class VisitTrip implements Trip {
    private static final ResourceLocation WATER = SlopVigils.id("water");
    // How far before the other one likes to come out.
    private static final double BEFORE = 2;
    // Looking for ground is much work, so a waiting player does it four times a second.
    private static final int LOOK_EVERY = 5;

    private final UUID host;
    private final String hostName;
    // They said yes this time. Else only companions are let in.
    private final boolean invited;
    private final Vec3 focus;
    private boolean sentBack;
    private boolean arrived;
    private boolean ready;
    private int looksAt;

    VisitTrip(ServerPlayer player, ServerPlayer host, boolean invited) {
        this.host = host.getUUID();
        hostName = host.getGameProfile().getName();
        this.invited = invited;
        focus = player.position().add(Vec3.directionFromRotation(0, player.getYRot()));
    }

    UUID host() {
        return host;
    }

    boolean hasArrived() {
        return arrived;
    }

    /** The one they are on the way to doesn't want it any more. */
    void sendBack() {
        sentBack = true;
    }

    @Override
    public ResourceLocation picture() {
        return WATER;
    }

    @Override
    public double seconds(boolean fighting) {
        return SlopVigils.CONFIG.get().travelSeconds(fighting);
    }

    @Override
    public Vec3 focus() {
        return focus;
    }

    @Override
    public TripSounds sounds() {
        return TripSounds.WATER;
    }

    private @Nullable ServerPlayer host(ServerPlayer player) {
        return player.server.getPlayerList().getPlayer(host);
    }

    private Optional<Component> why(String key) {
        return Optional.of(Component.translatable("slop_vigils.why." + key, hostName));
    }

    @Override
    public Optional<Component> hindrance(ServerPlayer player) {
        if (sentBack) {
            return why("sent_back");
        }
        if (!Obol.carries(player)) {
            return why("no_coin");
        }
        long rest = Journeys.rest(player);
        if (rest > 0) {
            return Optional.of(
                    Component.translatable("slop_vigils.why.tired", Journeys.clock(rest)));
        }
        ServerPlayer other = host(player);
        if (other == null) {
            return why("not_online");
        }
        if (!other.isAlive() || other.isSpectator()) {
            return why("not_there");
        }
        if (!invited && !Companions.of(player.server).are(player.getUUID(), host)) {
            return why("parted");
        }
        if (BossFights.includes(player)) {
            return why("boss_here");
        }
        if (BossFights.includes(other)
                || BossFights.reaches(other.serverLevel(), other.position())) {
            return why("boss_with");
        }
        return MayMove.refusal(
                new MayMove.Request(
                        player,
                        WATER,
                        player.level() == other.level()
                                ? Optional.of(other.position())
                                : Optional.empty()));
    }

    /** Whoever flies or swims may still come down to where somebody can stand beside them. */
    @Override
    public boolean isReady(ServerPlayer player) {
        int now = player.server.getTickCount();
        if (now >= looksAt) {
            looksAt = now + LOOK_EVERY;
            ServerPlayer other = host(player);
            ready = other != null && ground(player, other).isPresent();
        }
        return ready;
    }

    @Override
    public Component waited() {
        return why("blocked_with").orElseThrow();
    }

    @Override
    public Optional<Component> end(ServerPlayer player) {
        ServerPlayer other = host(player);
        if (other == null) {
            return why("not_online");
        }
        // Not where it was a moment ago: they or the land may have changed since.
        Optional<Vec3> ground = ground(player, other);
        if (ground.isEmpty()) {
            return why("blocked_with");
        }
        Optional<Component> failure =
                Crossing.go(player, other.serverLevel(), ground.get(), other.position());
        arrived = failure.isEmpty();
        return failure;
    }

    @Override
    public void close(ServerPlayer player) {
        Asks.ended(player, this);
    }

    /** Before the other if possible, and not where somebody stands already. */
    private static Optional<Vec3> ground(ServerPlayer player, ServerPlayer other) {
        ServerLevel level = other.serverLevel();
        BlockPos middle = other.blockPosition();
        if (!Crossing.isLoaded(level, middle)) {
            return Optional.empty();
        }
        Vec3 before = Vec3.directionFromRotation(0, other.getYRot()).scale(BEFORE);
        List<Vec3> places =
                SafeGround.near(
                                level,
                                middle,
                                other.position().add(before),
                                SlopVigils.CONFIG.get().arriveWithin())
                        .filter(at ->
                                level.getWorldBorder().isWithinBounds(BlockPos.containing(at)))
                        .toList();
        return places.stream()
                .filter(at -> isFree(level, player, at))
                .findFirst()
                .or(() -> places.stream().findFirst());
    }

    private static boolean isFree(ServerLevel level, ServerPlayer player, Vec3 at) {
        return level.getEntitiesOfClass(
                        Player.class,
                        EntityType.PLAYER.getDimensions().makeBoundingBox(at),
                        one -> one != player && !one.isSpectator())
                .isEmpty();
    }
}
