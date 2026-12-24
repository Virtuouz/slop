package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Ossuary Leviathan swims in the ground. Its own box walks over steps and slopes as before;
 * players with the mod see it sunk to the ribs, and everyone sees the earth it throws up. It dives
 * while it gathers some moves and breaches as they strike. No block changes. Where the ground
 * doesn't reach under all of it, such as on a bridge, it glides on top.
 */
public final class Leviathan extends Body {
    private static final Set<String> DIVES = Set.of("royal_guard", "arrow_rain");
    // How far out the ground has to reach for it to sink.
    private static final double FOOTING = 2.5;
    // It takes this long to come up after a breach before it settles again.
    private static final int BREACH_TICKS = 20;
    private static final float STEP = 0.2F;

    private final Trail trail = new Trail(8);
    private boolean footing;
    private String diving;
    private int breached;
    private float sunk;

    @Override
    protected boolean tick(Mob mob) {
        trail.follow(mob);
        if (mob.tickCount % 10 == 0 || parts.isEmpty()) {
            footing = footing(mob);
        }
        String move = BossPoses.windingUp(mob);
        if (move != null && DIVES.contains(move)) {
            diving = move;
        } else if (diving != null) {
            diving = null;
            breached = BREACH_TICKS;
            breach(mob);
        }
        float rest = footing ? (float) SlopMobAffixes.CONFIG.get().bodies().groundSink() : 0;
        float want = !footing || breached > 0 ? 0 : diving != null ? mob.getBbHeight() : rest;
        if (Behaviors.isSkull(mob)) {
            want = 0;
        }
        breached = Math.max(0, breached - 1);
        if (mob.tickCount % 6 == 0 && sunk > 0) {
            dust(mob);
        }
        if (sunk == want) {
            return false;
        }
        sunk = Mth.approach(sunk, want, breached > 0 ? 1 : STEP);
        return true;
    }

    @Override
    protected List<Slot> layout(Mob mob) {
        // Diving, little of it shows, but it can still be hit.
        double shown = diving != null ? 0.4 : 1;
        // Fallen apart, only the skull is left, which is the mob's own box.
        if (Behaviors.isSkull(mob)) {
            shown = 0;
        }
        List<Slot> slots = new ArrayList<>(5);
        slots.add(new Slot(point(mob, 0, 0, 3), 2.5, 3.5 * shown));
        slots.add(new Slot(point(mob, 2.25, 0, 0), 1.5, 2.5 * shown));
        slots.add(new Slot(point(mob, -2.25, 0, 0), 1.5, 2.5 * shown));
        slots.add(new Slot(trail.behind(mob.position(), 2.8), 2.4, 3 * shown));
        slots.add(new Slot(trail.behind(mob.position(), 5), 2, 2 * shown));
        return slots;
    }

    @Override
    public float sink() {
        return sunk;
    }

    private static boolean footing(Mob mob) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pos.set(
                        mob.getX() + x * FOOTING,
                        Math.floor(mob.getY() + 0.5) - 1,
                        mob.getZ() + z * FOOTING);
                BlockState under = mob.level().getBlockState(pos);
                // A step down is still ground.
                if (!under.isFaceSturdy(mob.level(), pos, Direction.UP)
                        && !mob.level()
                                .getBlockState(pos.move(Direction.DOWN))
                                .isFaceSturdy(mob.level(), pos, Direction.UP)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Earth thrown up around it as it swims. */
    private static void dust(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        BlockState ground = level.getBlockState(mob.blockPosition().below());
        if (!ground.isAir()) {
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    mob.getX(),
                    mob.getY() + 0.2,
                    mob.getZ(),
                    8,
                    1.5,
                    0.1,
                    1.5,
                    0.05);
        }
    }

    private static void breach(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 at = mob.position();
        BlockState ground = level.getBlockState(mob.blockPosition().below());
        if (!ground.isAir()) {
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    at.x,
                    at.y + 0.2,
                    at.z,
                    80,
                    2,
                    0.3,
                    2,
                    0.3);
        }
        level.playSound(
                null, at.x, at.y, at.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2, 0.7F);
    }
}
