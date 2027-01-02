package io.github.virtuouz.slop.combat.impl.weapon;

import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** A model displacement, never a teleport. X = height, Y = pitch in degrees, Z = knee weight. */
public final class BodyPose {
    private record Transition(long start, int blend, int duration, Vec3 from, Vec3 to) {}

    private static final AttachmentType<Transition> POSE =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:body_pose"),
                    b ->
                            b.syncWith(
                                    StreamCodec.composite(
                                            ByteBufCodecs.VAR_LONG,
                                            Transition::start,
                                            ByteBufCodecs.VAR_INT,
                                            Transition::blend,
                                            ByteBufCodecs.VAR_INT,
                                            Transition::duration,
                                            ByteBufCodecs.fromCodec(Vec3.CODEC),
                                            Transition::from,
                                            ByteBufCodecs.fromCodec(Vec3.CODEC),
                                            Transition::to,
                                            Transition::new),
                                    AttachmentSyncPredicate.all()));

    public static boolean driving(LivingEntity body) {
        var pose = body.getAttached(POSE);
        return pose != null
                && pose.to.z > 0
                && pose.to.y < 0
                && body.level().getGameTime() < pose.start + pose.duration;
    }

    public static void carry(Mob body, double lift, double pitch, int ticks) {
        set(body, new Vec3(lift, pitch, 1), 3, ticks);
    }

    public static Vec3 sample(LivingEntity body, float partial) {
        var t = body.getAttached(POSE);
        if (t == null) return Vec3.ZERO;
        double age = body.level().getGameTime() - t.start + partial;
        if (age >= t.duration + t.blend) return Vec3.ZERO;
        return t.from.lerp(t.to, ease(age / t.blend)).scale(1 - ease((age - t.duration) / t.blend));
    }

    private static double ease(double f) {
        f = Math.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static void set(Mob mob, Vec3 target, int blend, int duration) {
        if (mob.level().isClientSide || WeaponSession.fixed(mob)) return;
        mob.setAttached(
                POSE,
                new Transition(mob.level().getGameTime(), blend, duration, sample(mob, 0), target));
    }

    /** Negative knee weight selects the trailing limbs of the thrown reaction. */
    public static void drag(Mob mob, int ticks) {
        set(mob, new Vec3(0, 0, -1), 2, ticks);
    }

    public static void kneel(Mob mob) {
        set(mob, new Vec3(-.375, 0, 1), 4, 40);
    }

    public static void sink(Mob mob, double depth, int ticks) {
        set(mob, new Vec3(-depth, 0, 0), 3, ticks);
    }

    public static void reel(Mob mob, int ticks) {
        set(mob, new Vec3(.12, -65, 0), 3, ticks);
    }

    public static void prone(Mob mob, int ticks) {
        set(mob, new Vec3(-.64, -90, 0), 3, ticks);
    }

    public static void recover(Mob mob) {
        if (mob.hasAttached(POSE)) set(mob, Vec3.ZERO, 4, 4);
    }

    private static final java.util.Map<Mob, Vec3> flights = new java.util.WeakHashMap<>();

    private static final java.util.Map<Mob, Integer> resting = new java.util.WeakHashMap<>();

    public static boolean shared(LivingEntity mob) {
        return mob instanceof net.minecraft.world.entity.monster.Zombie
                || mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton;
    }

    private static final Vec3 FLAT = new Vec3(0, -90, 0);

    // The terminal pose can reach the client before its first death tick. Applying
    // the living pivot to it would turn the corpse over and lift it by half a body.
    public static boolean renderDeath(LivingEntity body) {
        if (!shared(body)) return false;
        if (body.deathTime > 0) return true;
        var pose = body.getAttached(POSE);
        return pose != null && FLAT.equals(pose.from) && FLAT.equals(pose.to);
    }

    static void stayDown(LivingEntity body) {
        body.setAttached(POSE, new Transition(body.level().getGameTime(), 1, 100, FLAT, FLAT));
    }

    public static float deathProgress(LivingEntity body, float partial) {
        if (sample(body, partial).y < -75) return 1;
        return Math.clamp((body.deathTime + partial - 1) / 10, 0, 1);
    }

    public static boolean retain(Mob mob) {
        if (!resting.containsKey(mob)) return false;
        if (mob.onGround() && !flights.containsKey(mob))
            resting.compute(mob, (k, ticks) -> ticks + 1);
        if (resting.get(mob) >= 15 || mob.deathTime >= 80) {
            resting.remove(mob);
            return false;
        }
        return true;
    }

    /** Vanilla stops driving a dead mob. Move the remaining arc through normal wall collision. */
    public static void fall(Mob mob) {
        Vec3 velocity = flights.remove(mob);
        if (velocity == null || mob.isAlive() || mob.deathTime > 17) return;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.move(net.minecraft.world.entity.MoverType.SELF, velocity);
        if (!mob.onGround() || velocity.y > 0)
            flights.put(mob, velocity.add(0, -.08, 0).scale(.96));
    }

    public static void eject(Mob mob, Vec3 velocity) {
        if (mob.level().isClientSide || WeaponSession.fixed(mob)) return;
        recover(mob);
        if (!mob.isAlive()) {
            flights.put(mob, velocity);
            resting.put(mob, 0);
        }
        mob.setDeltaMovement(velocity);
        mob.hurtMarked = true;
    }
}
