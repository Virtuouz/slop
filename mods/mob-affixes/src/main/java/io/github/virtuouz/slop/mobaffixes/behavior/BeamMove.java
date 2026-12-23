package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A beam that burns for a while and slowly follows its target. While it winds up, a thin line shows
 * where it will start. Blocks stop it.
 *
 * <p>Config values, each after the move's name: {@code windup_seconds}, {@code cooldown_seconds},
 * {@code min_range}, {@code range}, {@code seconds} it burns, {@code turn_degrees} a tick, {@code
 * damage} each time it hurts, which is at most twice a second, and {@code width} in blocks.
 */
abstract class BeamMove extends Move {
    private static final int LOCK_TICKS = 8;
    private static final int HURT_TICKS = 10;

    private final int tail;

    /**
     * @param tail ticks from the end of the beam to the end of the animation
     */
    BeamMove(String name, int tail) {
        super(name, 0);
        this.tail = tail;
    }

    /** Where it leaves the body. See {@link Aim#point}. */
    abstract Vec3 origin(Mob mob);

    /** Draws the line of the warning, every second tick. Keep it thin. */
    abstract void showAim(Attack attack, Vec3 from, Vec3 to, int tick);

    /** Draws the beam, every tick from the strike on. */
    abstract void show(Attack attack, Vec3 from, Vec3 to, int tick);

    /** It hurt someone. For effects such as fire. */
    void burned(Attack attack, LivingEntity victim) {}

    @Override
    boolean suits(Mob mob, LivingEntity target, Values values) {
        double distance = mob.distanceTo(target);
        return distance >= values.get(name() + "_min_range")
                && distance <= values.get(name() + "_range");
    }

    @Override
    void warn(Attack attack, int tick) {
        Vec3 from = origin(attack.mob);
        if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
            attack.aim = Aim.at(from, attack.target);
        }
        if (tick % 2 == 0) {
            showAim(attack, from, end(attack, from), tick);
        }
    }

    @Override
    boolean facesTarget(Attack attack, int tick) {
        return tick <= attack.windUp - LOCK_TICKS;
    }

    @Override
    void strike(Attack attack) {
        burn(attack, 0);
    }

    @Override
    int recovery(Attack attack) {
        return attack.ticks("seconds") + tail;
    }

    @Override
    void follow(Attack attack, int tick) {
        if (tick >= attack.ticks("seconds")) {
            return;
        }
        if (attack.reachable()) {
            Vec3 wanted = Aim.at(origin(attack.mob), attack.target);
            attack.aim = Aim.turn(attack.aim, wanted, attack.get("turn_degrees"));
        }
        faceAim(attack);
        burn(attack, tick);
    }

    private static void faceAim(Attack attack) {
        Mob mob = attack.mob;
        float yaw = (float) Math.toDegrees(Math.atan2(-attack.aim.x, attack.aim.z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    private void burn(Attack attack, int tick) {
        Mob mob = attack.mob;
        Vec3 from = origin(mob);
        Vec3 to = end(attack, from);
        show(attack, from, to, tick);
        double width = attack.get("width") / 2;
        for (LivingEntity victim : Foes.in(mob, new AABB(from, to).inflate(width + 1))) {
            AABB box = victim.getBoundingBox().inflate(width);
            if ((box.contains(from) || box.clip(from, to).isPresent())
                    && attack.mayHurt(victim, HURT_TICKS)
                    && Foes.hurt(mob, victim, attack.get("damage"), false)) {
                burned(attack, victim);
            }
        }
    }

    private Vec3 end(Attack attack, Vec3 from) {
        // A little further than it starts, so stepping back doesn't escape it.
        double reach = attack.get("range") * 1.25;
        return Aim.stop(attack.mob, from, from.add(attack.aim.scale(reach)));
    }
}
