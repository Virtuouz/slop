package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Grave of Nations: his own box is the reared front, and the rest of him pours after it along
 * the way it went. It follows and doesn't collide, so it can't get stuck.
 */
public final class Centipede extends Body {
    private static final int PARTS = 5;
    private static final double SIZE = 2;
    // Where the first and last parts sit behind the middle of the head, and before the tail's end.
    private static final double FIRST = 2;
    private static final double END = 2.5;
    // The joints of the model's trailing segments, as far apart as they are drawn.
    private static final int JOINTS = 9;
    private static final double FIRST_JOINT = 2.2;
    private static final double JOINT_GAP = 1.1;

    private Trail trail;

    @Override
    protected void attach(Mob mob) {
        trail = new Trail(FIRST_JOINT + JOINT_GAP * JOINTS);
        trail.follow(mob);
    }

    @Override
    protected boolean tick(Mob mob) {
        trail.follow(mob);
        if (mob.tickCount % 8 == 0 && !parts.isEmpty()) {
            dust(mob);
        }
        return false;
    }

    /** Earth under each part, so that players without the mod see where the rest of him is. */
    private void dust(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        for (Interaction part : parts) {
            BlockState ground = level.getBlockState(part.blockPosition().below());
            if (!ground.isAir()) {
                Effects.particles(
                        level,
                        new BlockParticleOption(ParticleTypes.BLOCK, ground),
                        part.getX(),
                        part.getY() + 0.2,
                        part.getZ(),
                        4,
                        0.6,
                        0.1,
                        0.6,
                        0.02);
            }
            Effects.particles(
                    level,
                    ParticleTypes.SOUL,
                    part.getX(),
                    part.getY() + 1,
                    part.getZ(),
                    1,
                    0.4,
                    0.4,
                    0.4,
                    0.01);
        }
    }

    @Override
    protected List<Slot> layout(Mob mob) {
        double length = SlopMobAffixes.CONFIG.get().bodies().centipedeLength();
        double gap = (length - END - FIRST) / (PARTS - 1);
        List<Slot> slots = new ArrayList<>(PARTS);
        for (int i = 0; i < PARTS; i++) {
            slots.add(new Slot(trail.behind(mob.position(), FIRST + gap * i), SIZE, SIZE));
        }
        return slots;
    }

    @Override
    protected List<Vec3> path(Mob mob) {
        List<Vec3> path = new ArrayList<>(JOINTS);
        for (int i = 0; i < JOINTS; i++) {
            Vec3 joint = trail.behind(mob.position(), FIRST_JOINT + JOINT_GAP * i);
            path.add(joint.subtract(mob.position()));
        }
        return path;
    }
}
