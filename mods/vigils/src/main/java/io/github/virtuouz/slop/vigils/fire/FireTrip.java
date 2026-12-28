package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.vigils.SlopVigils;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.TamableAnimal;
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
    // How far animals are looked for that are with the traveler, in blocks.
    private static final double COMPANY = 24;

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
        Optional<Component> here = hindranceHere(player, fires.get(from));
        if (here.isPresent()) {
            return here;
        }
        long rest = Journeys.rest(player);
        if (rest > 0) {
            return Optional.of(Component.translatable("slop_vigils.why.tired", clock(rest)));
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
        if (!Visits.knows(player, there)) {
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

    /** Minutes and seconds. */
    static String clock(long ticks) {
        long seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    @Override
    public void begin(ServerPlayer player) {
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(pos), LAND, traveler);
    }

    @Override
    public void close(ServerPlayer player) {
        level.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(pos), LAND, traveler);
    }

    /** Whether everything is loaded that is looked at on arriving. Never waits for it. */
    @Override
    public boolean isReady(ServerPlayer player) {
        int around = SlopVigils.CONFIG.get().arriveWithin() + 1;
        for (int x = pos.getX() - around >> 4; x <= pos.getX() + around >> 4; x++) {
            for (int z = pos.getZ() - around >> 4; z <= pos.getZ() + around >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null
                        || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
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
        leaveBehind(player);
        Vec3 at = ground.get();
        Vec3 look = Vec3.atBottomCenterOf(pos).subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, at.x, at.y, at.z, yaw, 15);
        if (player.level() != level || player.position().distanceToSqr(at) > 4) {
            // Another mod said no.
            return why("held");
        }
        player.resetFallDistance();
        Journeys.setRest(player, Math.round(SlopVigils.CONFIG.get().restMinutes() * 1200));
        return Optional.empty();
    }

    /** Only the player goes, with what they carry. Their animals wait at the fire. */
    private static void leaveBehind(ServerPlayer player) {
        player.ejectPassengers();
        for (Entity entity :
                player.level().getEntities(player, player.getBoundingBox().inflate(COMPANY))) {
            if (entity instanceof Leashable tied && tied.getLeashHolder() == player) {
                // Else the lead would only tear later, wherever its end is then.
                tied.dropLeash(true, true);
            }
            if (entity instanceof TamableAnimal pet && pet.isOwnedBy(player)) {
                pet.setOrderedToSit(true);
            }
        }
    }
}
