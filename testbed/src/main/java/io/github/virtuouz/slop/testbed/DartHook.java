package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One server-owned ride. The client only chooses an exit. */
final class DartHook {
    static final int BACK = 1, LEFT = 2, RIGHT = 4, JUMP = 8, ATTACK = 16;

    enum Exit {
        FRONT,
        STAB,
        LEFT_ARC,
        RIGHT_ARC,
        OVER
    }

    private final Level level;
    private final LivingEntity target;
    private final BlockHitResult block;
    private final BlockState surface;
    private final Vec3 start, front;
    final boolean closing, yank;
    private final double radius, shift;
    private final int duration;
    private int age, finishing;
    private Vec3 previous, velocity = Vec3.ZERO;
    private Exit exit;
    private int keys;

    static boolean legal(ServerPlayer p, LivingEntity v) {
        return v != null
                && v.level() == p.level()
                && Targets.sweptUp(p, v)
                && !v.isPassenger()
                && (!(v instanceof ServerPlayer other)
                        || p.server.isPvpAllowed() && other.canHarmPlayer(p));
    }

    static boolean small(ServerPlayer p, LivingEntity v) {
        return !Harm.isBoss(v)
                && v.getBbWidth() <= p.getType().getWidth()
                && v.getBbHeight() <= p.getType().getHeight();
    }

    static Exit choice(int keys) {
        if ((keys & ATTACK) != 0) return Exit.STAB;
        if ((keys & JUMP) != 0) return Exit.OVER;
        if ((keys & LEFT) != 0) return Exit.LEFT_ARC;
        if ((keys & RIGHT) != 0) return Exit.RIGHT_ARC;
        return Exit.FRONT;
    }

    static boolean loaded(Level level, AABB area) {
        for (int x = ((int) Math.floor(area.minX)) >> 4;
                x <= ((int) Math.floor(area.maxX) >> 4);
                x++)
            for (int z = ((int) Math.floor(area.minZ)) >> 4;
                    z <= ((int) Math.floor(area.maxZ) >> 4);
                    z++) if (!level.hasChunk(x, z)) return false;
        return true;
    }

    private static BlockHitResult ray(ServerPlayer p, Vec3 to) {
        return p.level()
                .clip(
                        new ClipContext(
                                p.getEyePosition(),
                                to,
                                ClipContext.Block.OUTLINE,
                                ClipContext.Fluid.NONE,
                                p));
    }

    static DartHook cast(ServerPlayer p, LivingEntity marked, int keys) {
        var eye = p.getEyePosition();
        var end = eye.add(p.getLookAngle().scale(12));
        if (!loaded(p.level(), new AABB(eye, end))) return null;
        var block = ray(p, end);
        boolean solid = block.getType() == HitResult.Type.BLOCK;
        double distance = eye.distanceTo(block.getLocation());
        if (solid && distance <= p.blockInteractionRange()) return null;
        if (marked != null) {
            if (!legal(p, marked) || !visible(p, marked)) return null;
            return new DartHook(p, marked, null, true, keys);
        }
        LivingEntity first = null;
        for (var v :
                p.level()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                new AABB(eye, end).inflate(.1),
                                v -> v != p && !v.isSpectator())) {
            var hit = v.getBoundingBox().clip(eye, end);
            if (hit.isPresent() && eye.distanceTo(hit.get()) < distance) {
                first = v;
                distance = eye.distanceTo(hit.get());
            }
        }
        if (first != null)
            return legal(p, first) && visible(p, first)
                    ? new DartHook(p, first, null, false, keys)
                    : null;
        return solid
                        && !p.level()
                                .getBlockState(block.getBlockPos())
                                .getCollisionShape(p.level(), block.getBlockPos())
                                .isEmpty()
                ? new DartHook(p, null, block, false, keys)
                : null;
    }

    private static boolean visible(ServerPlayer p, LivingEntity v) {
        var end = v.getBoundingBox().getCenter();
        return p.getEyePosition().distanceTo(end) <= 12.5
                && loaded(p.level(), new AABB(p.getEyePosition(), end))
                && ray(p, end).getType() == HitResult.Type.MISS;
    }

    private DartHook(ServerPlayer p, LivingEntity v, BlockHitResult b, boolean free, int buttons) {
        level = p.level();
        target = v;
        block = b;
        surface = b == null ? null : level.getBlockState(b.getBlockPos());
        closing = free;
        keys = buttons;
        yank = free && (keys & BACK) != 0 && small(p, v);
        start = previous = (yank ? v : p).position();
        shift = Math.min(2.5, Math.max(0, p.position().subtract(start).horizontalDistance() - 1));
        var delta = p.position().subtract(v == null ? anchor() : v.position()).multiply(1, 0, 1);
        front =
                delta.horizontalDistance() < .01
                        ? Vec3.directionFromRotation(0, p.getYRot() + 180)
                        : delta.normalize();
        // Wide enemies such as ravagers reach out past their box with their head.
        radius =
                v == null
                        ? 0
                        : Math.max(
                                (p.getBbWidth() + v.getBbWidth()) * .5 + .75, 1.4 * v.getBbWidth());
        duration = Math.max(4, (int) Math.ceil(start.distanceTo(goal()) / .78));
    }

    Vec3 anchor() {
        return target == null ? block.getLocation() : target.getBoundingBox().getCenter();
    }

    private Vec3 goal() {
        if (yank) return start.add(front.scale(shift));
        if (target != null) return target.position().add(front.scale(radius));
        var face = block.getDirection();
        double down = face == Direction.UP ? 0 : face == Direction.DOWN ? 1.85 : 1.25;
        return anchor().add(
                        Vec3.atLowerCornerOf(face.getNormal())
                                .scale(face.getAxis().isHorizontal() ? .48 : .02))
                .add(0, -down, 0);
    }

    void input(int buttons) {
        keys |= buttons;
    }

    private Vec3 finish(double t) {
        double angle =
                switch (exit) {
                    case LEFT_ARC -> -Math.PI * t;
                    case RIGHT_ARC -> Math.PI * t;
                    default -> 0;
                };
        Vec3 offset =
                angle == 0
                        ? front.scale(radius * (1 - 2 * t))
                        : front.yRot((float) angle).scale(radius);
        double height =
                exit == Exit.OVER
                        ? Math.min(1, Math.min(t, 1 - t) * 4) * (target.getBbHeight() + .45)
                        : 0;
        return target.position().add(offset).add(0, height, 0);
    }

    private static boolean step(LivingEntity actor, Vec3 to) {
        var delta = to.subtract(actor.position());
        if (delta.length() > 1.65) return false;
        var area = actor.getBoundingBox().expandTowards(delta);
        var level = actor.level();
        if (!loaded(level, area)
                || !level.getWorldBorder().isWithinBounds(area)
                || area.minY < level.getMinBuildHeight()
                || area.maxY > level.getMaxBuildHeight()
                || !level.noCollision(actor, area)) return false;
        float debt = actor.fallDistance;
        actor.setDeltaMovement(Vec3.ZERO);
        if (actor instanceof ServerPlayer player)
            player.connection.teleport(
                    to.x,
                    to.y,
                    to.z,
                    player.getYRot(),
                    player.getXRot(),
                    Set.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        else actor.setPos(to);
        // Travel on the line neither earns nor forgives a fall.
        actor.fallDistance = debt;
        return true;
    }

    DartFrame pose(ServerPlayer p, boolean extended, Vec3 anchor) {
        var clip = yank ? DartMotion.PULL : DartMotion.STAB;
        float time = yank ? 10 + 11f * age / duration : 8 + 13f * age / duration;
        if (target == null) {
            clip = DartMotion.LEDGE;
            time = 4 + 11f * age / duration;
        }
        if (exit != null) {
            switch (exit) {
                case LEFT_ARC, RIGHT_ARC -> {
                    clip = DartMotion.BEHIND;
                    time = 18 + finishing * 1.5f;
                    if (exit == Exit.LEFT_ARC) time = -time;
                }
                case OVER -> {
                    clip = DartMotion.VAULT;
                    time = 18 + finishing * 2;
                }
                default -> time = 21 + finishing * 1.5f;
            }
        }
        var route =
                clip == DartMotion.STAB
                        ? new DartFrame.Route(
                                start,
                                goal(),
                                target.position().subtract(front.scale(radius)),
                                duration)
                        : null;
        return new DartFrame(
                p.getId(), extended, DartFrame.HOOK, anchor, anchor, clip, time, age, route);
    }

    boolean advance(ServerPlayer p) {
        var actor = yank ? target : p;
        if (!DartTrial.allowed(p)
                || p.level() != level
                || actor.position().distanceTo(previous) > 1.5
                || ++age > 45) return false;
        if (target != null) {
            if (!legal(p, target) || !visible(p, target) || yank && !small(p, target)) return false;
        } else {
            if (!loaded(level, new AABB(p.position(), anchor()).inflate(.1))
                    || level.getBlockState(block.getBlockPos()) != surface) return false;
            var obstruction = ray(p, anchor());
            if (obstruction.getType() != HitResult.Type.MISS
                    && !obstruction.getBlockPos().equals(block.getBlockPos())) return false;
            if ((keys & JUMP) != 0) {
                p.setDeltaMovement(velocity.scale(.85 / Math.max(.85, velocity.length())));
                p.hurtMarked = true;
                return false;
            }
        }
        Vec3 to;
        if (age <= duration) {
            double t = (double) age / duration;
            to = start.lerp(goal(), t).add(0, yank ? 0 : .36 * Math.sin(Math.PI * t), 0);
        } else {
            if (exit == null) exit = choice(keys);
            if (exit == Exit.FRONT) return false;
            to = finish(++finishing / 8.);
        }
        if (!step(actor, to)) return false;
        velocity = to.subtract(previous);
        previous = to;
        if (exit == Exit.STAB && finishing == 4) target.hurt(p.damageSources().playerAttack(p), 8);
        if (age == duration && (!closing || yank || choice(keys) == Exit.FRONT)) return false;
        return finishing < 8;
    }
}
