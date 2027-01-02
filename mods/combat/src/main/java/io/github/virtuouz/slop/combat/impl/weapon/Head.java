package io.github.virtuouz.slop.combat.impl.weapon;

import io.github.virtuouz.slop.combat.impl.Targets;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** One handle per projectile. The server samples the head independently of the boots. */
public final class Head {
    public record Contact(Vec3 point, LivingEntity body, BlockPos block) {
        public boolean hit() {
            return body != null || block != null;
        }
    }

    private final ServerPlayer owner;
    private final WeaponSession session;
    private Vec3 position;
    private Contact bite;
    private Vec3 local;
    private boolean returning;

    public Head(ServerPlayer owner, Vec3 muzzle) {
        this.owner = owner;
        this.session = WeaponSession.of(owner);
        position = muzzle;
    }

    public static Contact trace(ServerPlayer owner, Vec3 from, Vec3 to, double radius) {
        var wall =
                owner.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        owner));
        Vec3 end = wall.getLocation();
        return owner
                .level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(from, end).inflate(radius),
                        body -> Targets.attackable(owner, body))
                .stream()
                .map(body -> {
                    AABB box = body.getBoundingBox().inflate(radius);
                    Vec3 point = box.contains(from) ? from : box.clip(from, end).orElse(null);
                    return new Contact(point, body, null);
                })
                .filter(c -> c.point != null)
                .min(
                        Comparator.comparingDouble((Contact c) -> from.distanceToSqr(c.point))
                                .thenComparingInt(c -> c.body.getId()))
                .orElseGet(() ->
                        new Contact(
                                end,
                                null,
                                wall.getType() == HitResult.Type.BLOCK
                                        ? wall.getBlockPos()
                                        : null));
    }

    public Contact advance(Vec3 to, double radius, boolean hook) {
        if (!session.active() || returning || attached())
            return new Contact(position(), null, null);
        Contact c = trace(owner, position, to, radius);
        position = c.point;
        if (hook
                && c.hit()
                && !(c.body instanceof Player)
                && (c.body == null || !owner.isAlliedTo(c.body))) {
            bite = c;
            if (c.body != null) {
                var b = c.body.getBoundingBox();
                local =
                        new Vec3(
                                unit(position.x - b.minX, b.getXsize()),
                                unit(position.y - b.minY, b.getYsize()),
                                unit(position.z - b.minZ, b.getZsize()));
            }
        }
        return c;
    }

    private static double unit(double offset, double size) {
        return Math.clamp(offset / Math.max(.001, size), 0, 1);
    }

    public boolean attached() {
        if (bite == null) return false;
        if (!session.active()
                || (bite.body != null
                        ? !bite.body.isAlive()
                                || bite.body.isRemoved()
                                || bite.body.level() != owner.level()
                        : owner.level()
                                .getBlockState(bite.block)
                                .getCollisionShape(owner.level(), bite.block)
                                .isEmpty())) {
            bite = null;
            return false;
        }
        return true;
    }

    public void show(int slot, float length) {
        if (session.active()) Cables.tell(owner, slot, position(), length);
    }

    public Vec3 position() {
        if (attached() && bite.body != null) {
            var b = bite.body.getBoundingBox();
            position =
                    new Vec3(b.minX, b.minY, b.minZ)
                            .add(local.multiply(b.getXsize(), b.getYsize(), b.getZsize()));
        }
        return position;
    }

    public void release() {
        position();
        bite = null;
        returning = true;
    }

    public Vec3 recall(int ticksLeft) {
        release();
        if (session.active())
            position =
                    ticksLeft <= 1
                            ? owner.getEyePosition()
                            : position.lerp(owner.getEyePosition(), 1.0 / ticksLeft);
        return position;
    }

    /**
     * Returns false if a wall stopped the owner. Calling this while attached follows a moving box.
     */
    public boolean tow(double speed, double slack) {
        if (!session.active() || returning || !(speed > 0 && speed <= 16) || slack < 0)
            return false;
        Vec3 start = owner.position();
        Vec3 d = position().subtract(owner.getBoundingBox().getCenter());
        if (d.length() <= slack) return true;
        Vec3 delta = d.normalize().scale(Math.min(speed, d.length() - slack));
        if (delta.y < 0
                && !owner.level().noCollision(owner, owner.getBoundingBox().move(0, -.001, 0)))
            delta = delta.multiply(1, 0, 1);
        owner.move(MoverType.SELF, delta);
        owner.setDeltaMovement(Vec3.ZERO);
        owner.hurtMarked = true;
        return start.add(delta).distanceToSqr(owner.position()) < .0001;
    }

    public static boolean vault(
            ServerPlayer owner, Contact brace, double reach, Vec3 velocity, double stagger) {
        if (!owner.isAlive()
                || !brace.hit()
                || owner.position().distanceTo(brace.point) > reach
                || LivePass.clip(owner, owner.getEyePosition(), brace.point)
                                .distanceToSqr(brace.point)
                        > .001
                || !Double.isFinite(velocity.lengthSqr())) return false;
        if (brace.body != null) {
            if (!brace.body.isAlive()
                    || brace.body.level() != owner.level()
                    || !brace.body.getBoundingBox().inflate(.05).contains(brace.point))
                return false;
            if (brace.body instanceof net.minecraft.world.entity.Mob mob && stagger > 0)
                io.github.virtuouz.slop.core.api.combat.Stagger.add(mob, owner, stagger);
        } else if (owner
                .level()
                .getBlockState(brace.block)
                .getCollisionShape(owner.level(), brace.block)
                .toAabbs()
                .stream()
                .noneMatch(b -> b.move(brace.block).inflate(.01).contains(brace.point)))
            return false;
        owner.setDeltaMovement(velocity);
        owner.hurtMarked = true;
        return true;
    }
}
