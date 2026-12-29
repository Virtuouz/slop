package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An action that tells a small encounter with figures of its own. It decides itself when it is over
 * and who has earned the bag. It keeps nothing: after a restart the encounter is simply gone.
 */
abstract class Encounter implements EventActions.Action {
    interface Context extends EventActions.Context {
        UUID anchor();

        /** Ends the whole event. With nobody it leaves no bag and sends no signal. */
        void finish(Collection<UUID> earned);

        /** Moves the middle of the event along with what happens in it. */
        void follow(BlockPos center);

        boolean nearby(ServerPlayer player);
    }

    /** No encounter goes on this close to where somebody lives. */
    static final int HOME = 24;

    private static final int BOSS = 96;
    private static final int CHECK = 40;

    private final List<Figure> figures = new ArrayList<>();
    protected Context context;
    protected ServerLevel level;
    private boolean over;
    protected int age;

    @Override
    public final void open(EventActions.Context given, boolean resumed) {
        if (!(given instanceof Context own))
            throw new IllegalArgumentException("Encounters run only in Slop Events");
        context = own;
        level = given.level();
        if (resumed) finish(Set.of());
        else begin();
    }

    @Override
    public final void tick(EventActions.Context given) {
        if (over) return;
        age++;
        figures.forEach(Figure::pass);
        if (age % CHECK == 0 && disturbed()) {
            vanish();
            finish(cameAlong());
            return;
        }
        step();
    }

    abstract void begin();

    abstract void step();

    /** Who has earned something already if it has to stop here. */
    protected Collection<UUID> cameAlong() {
        return Set.of();
    }

    private boolean disturbed() {
        return level.players().stream().anyMatch(p -> near(p) && EventDirector.bossNearby(p, BOSS))
                || figures.stream().anyMatch(f -> Wild.homeNear(level, f.blockPosition(), HOME));
    }

    /** Whether they can take part: alive, no spectator, and in range. */
    protected final boolean near(ServerPlayer player) {
        return context.nearby(player);
    }

    protected final List<ServerPlayer> players() {
        return level.players().stream().filter(this::near).toList();
    }

    @Nullable
    protected final ServerPlayer nearest(Vec3 to) {
        ServerPlayer best = null;
        for (var player : players())
            if (best == null || player.distanceToSqr(to) < best.distanceToSqr(to)) best = player;
        return best;
    }

    protected final boolean sees(ServerPlayer player, Vec3 at) {
        return sees(player, at, ClipContext.Block.COLLIDER);
    }

    /** With {@code OUTLINE} grass and flowers are in the way too. */
    protected final boolean sees(ServerPlayer player, Vec3 at, ClipContext.Block through) {
        var line =
                new ClipContext(
                        player.getEyePosition(), at, through, ClipContext.Fluid.NONE, player);
        return level.clip(line).getType() == HitResult.Type.MISS;
    }

    protected final Figure add(Figure figure, Vec3 at, float yaw) {
        figure.moveTo(at.x, at.y, at.z, yaw, 0);
        figure.setYBodyRot(yaw);
        figure.setYHeadRot(yaw);
        ((EventMob) (Entity) figure).slopEvents$own(context.run());
        if (!level.addFreshEntity(figure)) throw new IllegalStateException("No room for a figure");
        figures.add(figure);
        return figure;
    }

    protected final void finish(Collection<UUID> earned) {
        over = true;
        context.finish(earned);
    }

    protected final void sound(Vec3 at, SoundEvent sound, double volume, double pitch) {
        level.playSound(
                null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, (float) volume, (float) pitch);
    }

    /** A little smoke where each stood, so that nobody looks for them. */
    protected final void vanish() {
        for (var figure : figures) {
            if (figure.isRemoved()) continue;
            if (figure.isShown())
                level.sendParticles(
                        ParticleTypes.SMOKE,
                        figure.getX(),
                        figure.getY() + 1,
                        figure.getZ(),
                        14,
                        0.25,
                        0.6,
                        0.25,
                        0.01);
            figure.discard();
        }
        figures.clear();
    }

    @Override
    public void close() {
        figures.forEach(Figure::discard);
        figures.clear();
    }

    /** The height to stand on under the open sky, or NaN where the land isn't loaded. */
    protected final double ground(double x, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        var chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        if (chunk == null) return Double.NaN;
        return chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx & 15, bz & 15) + 1;
    }

    static Vec3 flat(Vec3 way) {
        return new Vec3(way.x, 0, way.z).normalize();
    }

    static float yaw(Vec3 way) {
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    static Vec3 way(double yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0, Math.cos(angle));
    }
}
