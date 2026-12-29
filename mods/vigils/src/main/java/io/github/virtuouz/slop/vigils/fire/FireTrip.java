package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.journey.Crossing;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.journey.Trip;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** From one fire to another, as ash. */
final class FireTrip implements Trip {
    private static final ResourceLocation ASH = SlopVigils.id("ash");

    /** Holds the land around the fire at the other end. One for each traveler, so none is early. */
    private static final TicketType<UUID> TICKET =
            TicketType.create("slop_vigils_journey", UUID::compareTo);

    // The chunk of the fire comes to life, with its creatures, and those around it are there.
    private static final int LAND = 2;

    private final UUID traveler;
    private final UUID from;
    private final UUID to;
    private final Vec3 focus;
    // None if its dimension is no more.
    private final @Nullable ServerLevel level;
    private final BlockPos pos;

    FireTrip(ServerPlayer player, Fire from, Fire to) {
        traveler = player.getUUID();
        this.from = from.id();
        this.to = to.id();
        focus = Vec3.atBottomCenterOf(from.at().pos());
        level = Fires.level(player.server, to);
        pos = to.at().pos();
    }

    @Override
    public ResourceLocation picture() {
        return ASH;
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
    public Vec3 source(ServerPlayer player) {
        return Vec3.atBottomCenterOf(pos);
    }

    /** What is wrong with the fire they are at. */
    static Optional<Component> hindranceHere(ServerPlayer player, @Nullable Fire here) {
        if (here == null) {
            return why("gone_here");
        }
        if (!Visits.isAt(player, here)) {
            return why("not_at_fire");
        }
        if (!here.letsIn(player)) {
            return Optional.of(
                    Component.translatable("slop_vigils.why.private_here", Visits.owner(here)));
        }
        return BloodMoon.isOver(player.serverLevel()) ? why("out_here") : Optional.empty();
    }

    @Override
    public Optional<Component> hindrance(ServerPlayer player) {
        Fires fires = Fires.of(player.server);
        Fire origin = fires.get(from);
        Optional<Component> here = hindranceHere(player, origin);
        if (here.isPresent()) {
            return here;
        }
        long rest = Journeys.rest(player);
        if (rest > 0) {
            return Optional.of(
                    Component.translatable("slop_vigils.why.tired", Journeys.clock(rest)));
        }
        Fire there = fires.get(to);
        if (there == null || level == null) {
            return why("gone");
        }
        if (from.equals(to)) {
            return why("same");
        }
        if (!there.letsIn(player)) {
            return Optional.of(
                    Component.translatable("slop_vigils.why.private", Visits.owner(there)));
        }
        if (!Visits.knows(player, origin) || !Visits.knows(player, there)) {
            return why("unknown");
        }
        if (BloodMoon.isOver(level)) {
            return why("out");
        }
        if (BossFights.includes(player)) {
            return why("boss_here");
        }
        if (BossFights.reaches(level, Vec3.atCenterOf(pos))) {
            return why("boss_there");
        }
        // Whatever else holds players where they are, such as the arena of another mod.
        return MayMove.refusal(
                new MayMove.Request(
                        player,
                        ASH,
                        player.level() == level
                                ? Optional.of(Vec3.atCenterOf(pos))
                                : Optional.empty()));
    }

    private static Optional<Component> why(String key) {
        return Optional.of(Component.translatable("slop_vigils.why." + key));
    }

    @Override
    public void begin(ServerPlayer player) {
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(pos), LAND, traveler);
    }

    @Override
    public void close(ServerPlayer player) {
        level.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(pos), LAND, traveler);
    }

    @Override
    public boolean isReady(ServerPlayer player) {
        return Crossing.isLoaded(level, pos);
    }

    @Override
    public Optional<Component> end(ServerPlayer player) {
        if (!isReady(player)) {
            return why("no_land");
        }
        if (!(level.getBlockEntity(pos) instanceof VigilEntity vigil)
                || !vigil.fire(level).id().equals(to)) {
            // The list was wrong, as after a crash or when a tool changed the world.
            Fires.of(player.server).remove(player.server, to);
            return why("gone");
        }
        Optional<Vec3> ground =
                SafeGround.near(
                        level,
                        pos,
                        level.getBlockState(pos).getValue(Vigil.FACING),
                        SlopVigils.CONFIG.get().arriveWithin());
        if (ground.isEmpty()) {
            return why("blocked");
        }
        return Crossing.go(player, level, ground.get(), Vec3.atBottomCenterOf(pos));
    }
}
