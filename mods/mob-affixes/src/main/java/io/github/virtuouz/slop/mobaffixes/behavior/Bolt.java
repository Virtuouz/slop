package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A projectile made of particles. It flies until it hits a foe or a block, or its time is up.
 * Subclasses draw it and say what it does.
 */
abstract class Bolt implements Spells.Spell {
    protected final Mob caster;
    protected final ServerLevel level;
    protected Vec3 position;

    /** Blocks a tick. */
    protected Vec3 velocity;

    /** Added to the vertical speed each tick. About 0.04 for something thrown. */
    protected double gravity;

    /** What it curves toward, or null to fly straight. */
    @Nullable protected LivingEntity homing;

    /** Degrees it may curve a tick. Around 3 can be outrun, 8 can't. */
    protected double turn = 3;

    /** How close a foe's hitbox must be, in blocks. */
    protected double radius = 0.3;

    protected int life = 60;
    protected int age;

    protected Bolt(Mob caster, Vec3 from, Vec3 velocity) {
        this.caster = caster;
        this.level = (ServerLevel) caster.level();
        this.position = from;
        this.velocity = velocity;
    }

    final void launch() {
        Spells.cast(caster, this);
    }

    @Override
    public final boolean tick() {
        age++;
        if (homing != null) {
            if (homing.level() == level && Effects.canAffect(homing)) {
                Vec3 wanted = homing.getBoundingBox().getCenter().subtract(position);
                velocity = Aim.turn(velocity, wanted, turn).normalize().scale(velocity.length());
            } else {
                homing = null;
            }
        }
        velocity = velocity.add(0, -gravity, 0);
        Vec3 to = position.add(velocity);
        HitResult block = level.clip(Aim.clip(position, to, caster));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        if (blocked) {
            to = block.getLocation();
        }

        LivingEntity victim = firstHit(position, to);
        Vec3 from = position;
        if (victim != null) {
            position = victim.getBoundingBox().inflate(radius).clip(from, to).orElse(from);
            trail(from, position);
            hit(victim);
            return false;
        }
        position = to;
        trail(from, to);
        if (blocked) {
            land();
            return false;
        }
        if (age >= life) {
            fade();
            return false;
        }
        return true;
    }

    @Nullable
    private LivingEntity firstHit(Vec3 from, Vec3 to) {
        LivingEntity first = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity foe : Foes.in(caster, new AABB(from, to).inflate(radius + 1))) {
            AABB box = foe.getBoundingBox().inflate(radius);
            double distance =
                    box.contains(from)
                            ? 0
                            : box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
            if (distance < nearest) {
                nearest = distance;
                first = foe;
            }
        }
        return first;
    }

    /** Draws it, every tick, between where it was and where it is. */
    protected abstract void trail(Vec3 from, Vec3 to);

    /** It touched a foe at {@link #position}. Use {@link Foes#hurt} for the damage. */
    protected abstract void hit(LivingEntity victim);

    /** It touched a block at {@link #position}. */
    protected void land() {
        fade();
    }

    /** Its time is up. */
    protected void fade() {}
}
