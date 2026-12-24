package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Sleeping God floats above the ground or water. It takes its paths like any mob, and where the
 * ground gives out before the end of one, it drifts straight on. In its weak state it sinks down.
 * It moves for real, so players without the mod see it too. It has no parts.
 */
public final class Hover extends Body {
    // Below this many blocks there is no ground for it.
    private static final int DEPTH = 6;
    // From a mob's movement speed to its blocks a tick on the ground.
    private static final double PACE = 0.45;
    private static final double RISE = 0.25;

    private double ground = Double.NaN;

    @Override
    protected void attach(Mob mob) {
        AttributeInstance gravity = mob.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            SlopMobAffixes.id("hover"),
                            -1,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    protected void detach(Mob mob) {
        AttributeInstance gravity = mob.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.removeModifier(SlopMobAffixes.id("hover"));
        }
    }

    @Override
    protected boolean tick(Mob mob) {
        if (mob.tickCount % 2 == 0 || Double.isNaN(ground)) {
            ground = ground(mob);
        }
        double height = SlopMobAffixes.CONFIG.get().bodies().hoverHeight();
        double want = mob.getY();
        LivingEntity target = mob.getTarget();
        if (!Double.isNaN(ground)) {
            want = ground + (Behaviors.isExposed(mob) ? 0 : height);
        } else if (target != null) {
            // Over a chasm it comes down to whoever it fights, never stays above them.
            want = Math.min(want, target.getY() + height);
        }
        double up = Mth.clamp((want - mob.getY()) * 0.25, -RISE, RISE);
        Vec3 motion = mob.getDeltaMovement();
        // Rises over what it drifted into.
        if (mob.horizontalCollision
                && motion.horizontalDistanceSqr() > 1.0E-4
                && mob.getY() < want + 2) {
            up = RISE;
        }
        mob.setDeltaMovement(motion.x, up, motion.z);
        mob.resetFallDistance();
        return false;
    }

    /** In place of the walking that paths are followed with. */
    public void follow(Mob mob, @Nullable Path path, double speed) {
        if (path == null || Behaviors.isImmobile(mob)) {
            return;
        }
        Vec3 to = null;
        double arrive = Math.max(0.4, mob.getBbWidth() * 0.25);
        // Where the path ends short of its target, or over a chasm that no path crosses.
        if (!path.canReach()
                && (path.isDone() || Double.isNaN(ground))
                && open(mob, path.getTarget())) {
            to = Vec3.atBottomCenterOf(path.getTarget());
            arrive = mob.getBbWidth() / 2 + 1;
        } else if (!path.isDone()) {
            to = path.getNextEntityPos(mob);
        }
        if (to == null) {
            return;
        }
        Vec3 way = to.subtract(mob.position()).multiply(1, 0, 1);
        if (way.length() <= arrive) {
            if (!path.isDone()) {
                path.advance();
            }
            return;
        }
        double pace = mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * speed * PACE;
        Vec3 step = way.normalize().scale(pace);
        mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
        float yaw = (float) (Mth.atan2(step.z, step.x) * Mth.RAD_TO_DEG) - 90;
        mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 15));
        mob.yBodyRot = mob.getYRot();
    }

    /** Nothing between its eyes and the air over that spot. */
    private static boolean open(Mob mob, BlockPos spot) {
        ClipContext line =
                new ClipContext(
                        mob.getEyePosition(),
                        Vec3.atBottomCenterOf(spot).add(0, 1.5, 0),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        mob);
        return mob.level().clip(line).getType() == HitResult.Type.MISS;
    }

    /** The height of the floor or water under it, or NaN. */
    public double ground() {
        return ground;
    }

    /** The highest ground under its middle and corners. */
    private static double ground(Mob mob) {
        double out = mob.getBbWidth() / 2 - 0.1;
        double best = Double.NaN;
        double[][] spots = {{0, 0}, {out, out}, {-out, out}, {out, -out}, {-out, -out}};
        for (double[] spot : spots) {
            double top = top(mob, mob.getX() + spot[0], mob.getZ() + spot[1]);
            if (!Double.isNaN(top) && !(top < best)) {
                best = top;
            }
        }
        return best;
    }

    private static double top(Mob mob, double x, double z) {
        Level level = mob.level();
        int from = Mth.floor(mob.getY() + 0.5);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = from; y >= from - DEPTH; y--) {
            pos.set(x, y, z);
            FluidState fluid = level.getFluidState(pos);
            if (!fluid.isEmpty()) {
                return y + fluid.getHeight(level, pos);
            }
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return y + shape.max(Direction.Axis.Y);
            }
        }
        return Double.NaN;
    }

    @Override
    protected List<Slot> layout(Mob mob) {
        return List.of();
    }
}
