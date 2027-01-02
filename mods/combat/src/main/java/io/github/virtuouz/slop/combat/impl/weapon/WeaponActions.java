package io.github.virtuouz.slop.combat.impl.weapon;

import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Per-action state. Lifetimes and the clock belong to the server, never an input message. */
public final class WeaponActions {
    private WeaponActions() {}

    public static boolean pull(LivingEntity body, Vec3 point, double speed) {
        if (body.level().isClientSide()
                || !body.isAlive()
                || body.isPassenger()
                || !StaggerBars.usesKnockdown(body)
                || Immovable.is(body)
                || Harm.isBoss(body)
                || body instanceof Mob && (body.getBbWidth() > 1.4 || body.getBbHeight() > 2.5)
                || !(speed > 0 && speed <= 2)) return false;
        Vec3 delta = point.subtract(body.position());
        if (!Double.isFinite(delta.lengthSqr()) || delta.lengthSqr() < 1e-6) return false;
        body.setDeltaMovement(delta.normalize().scale(Math.min(speed, delta.length())));
        body.hurtMarked = true;
        return true;
    }

    /** Each visit owns a fresh instance. Release consumes the charge even if it misses. */
    public static final class Hold {
        private final long since;
        private final int full;
        private boolean released;

        public Hold(long since, int full) {
            if (full <= 0) throw new IllegalArgumentException("full charge ticks");
            this.since = since;
            this.full = full;
        }

        public double release(long now) {
            if (released || now < since) return 0;
            released = true;
            return Math.clamp((double) (now - since) / full, 0, 1);
        }
    }

    private record Guard(ItemStack weapon, Parry window, int duration, long expires) {}

    private static final Map<ServerPlayer, Guard> GUARDS = new WeakHashMap<>();

    /** Arm from a server rule. Both delays and durations are in server ticks. */
    public static void guard(ServerPlayer owner, int delay, int ticks, int counterTicks) {
        if (delay < 0 || ticks <= 0 || counterTicks <= 0)
            throw new IllegalArgumentException("guard");
        long start = owner.serverLevel().getGameTime() + delay;
        GUARDS.put(
                owner,
                new Guard(
                        owner.getMainHandItem(),
                        new Parry(start, start + ticks),
                        counterTicks,
                        start + ticks + counterTicks));
    }

    public static void cancelGuard(ServerPlayer owner) {
        GUARDS.remove(owner);
    }

    public static boolean guarding(ServerPlayer owner) {
        Guard guard = GUARDS.get(owner);
        if (guard == null) return false;
        if (guard.weapon != owner.getMainHandItem()
                || guard.weapon.isEmpty()
                || !owner.isAlive()
                || owner.serverLevel().getGameTime() >= guard.expires) {
            cancelGuard(owner);
            return false;
        }
        return true;
    }

    /** Called only after the ordinary facing, shield bypass and boss eligibility checks. */
    public static boolean catchHit(ServerPlayer owner, UUID source) {
        if (!guarding(owner)) return false;
        var guard = GUARDS.get(owner);
        return guard.window.catchHit(source, owner.serverLevel().getGameTime(), guard.duration);
    }

    public static boolean counter(ServerPlayer owner, UUID victim) {
        if (!guarding(owner)
                || !GUARDS.get(owner).window.counter(victim, owner.serverLevel().getGameTime()))
            return false;
        cancelGuard(owner);
        return true;
    }

    /** One successful catch grants one counter against its source. */
    public static final class Parry {
        private final long opens;
        private final long closes;
        private UUID source;
        private long until;

        public Parry(long opens, long closes) {
            if (closes <= opens) throw new IllegalArgumentException("empty parry");
            this.opens = opens;
            this.closes = closes;
        }

        public boolean catchHit(UUID attacker, long now, int duration) {
            if (source != null || now < opens || now >= closes || duration <= 0) return false;
            source = attacker;
            until = now + duration;
            return true;
        }

        public boolean counter(UUID victim, long now) {
            if (!victim.equals(source) || now < opens || now >= until) return false;
            until = now;
            return true;
        }
    }

    /** A moving catch point with independent victim sets for the two legs. */
    public static final class Flight {
        private final Set<UUID> out = new HashSet<>();
        private final Set<UUID> back = new HashSet<>();
        private boolean returning;

        public boolean hit(UUID victim) {
            return (returning ? back : out).add(victim);
        }

        public Vec3 home(Vec3 position, ServerPlayer owner, int ticksLeft) {
            returning = true;
            return position.lerp(owner.getEyePosition(), 1.0 / Math.max(1, ticksLeft));
        }
    }

    /** Parabolic slack for a span between two recorded sockets, in game coordinates. */
    public static Vec3 chain(Vec3 hand, Vec3 head, double length, double u) {
        double slack = Math.max(0, length * length - hand.distanceToSqr(head));
        return hand.lerp(head, u).add(0, -2 * Math.sqrt(slack) * u * (1 - u), 0);
    }
}
