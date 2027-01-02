package io.github.virtuouz.slop.combat.impl.weapon;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Server-only action state. A grip change invalidates every outstanding handle. */
public final class WeaponSession {
    private static final Map<ServerPlayer, WeaponSession> sessions = new IdentityHashMap<>();
    private static final Map<Mob, WeaponSession> held = new IdentityHashMap<>();
    private final ServerPlayer owner;
    private final Level level;
    private final ItemStack grip;
    private final Map<Mob, Long> pins = new IdentityHashMap<>();
    private final List<Cut> cuts = new ArrayList<>();
    private long expiry;
    private LivingEntity destination;
    private int steps;

    private WeaponSession(ServerPlayer player) {
        owner = player;
        level = owner.level();
        grip = owner.getMainHandItem();
    }

    public static WeaponSession of(ServerPlayer owner) {
        var previous = sessions.get(owner);
        if (previous != null && !previous.active()) previous.close();
        return sessions.computeIfAbsent(owner, WeaponSession::new);
    }

    public static void register() {
        ProjectileContact.register();
        ServerTickEvents.START_SERVER_TICK.register(
                server -> List.copyOf(sessions.values()).forEach(WeaponSession::tick));
        ServerLivingEntityEvents.AFTER_DEATH.register((body, source) -> {
            if (body instanceof Mob mob && nailed(mob)) {
                var owner = held.get(mob).owner;
                var away = mob.position().subtract(owner.position()).multiply(1, 0, 1).normalize();
                BodyPose.eject(mob, away.scale(.23).add(0, .42, 0));
            }
            boolean down =
                    io.github.virtuouz.slop.combat.impl.Knockdown.low(body)
                            || BodyPose.sample(body, 0).y < -75;
            remove(body);
            if (down && BodyPose.shared(body)) BodyPose.stayDown(body);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> remove(handler.player));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> List.copyOf(sessions.values()).forEach(WeaponSession::close));
    }

    private static void remove(LivingEntity body) {
        for (var s : List.copyOf(sessions.values())) {
            if (s.owner == body) s.close();
            else {
                if (body instanceof Mob mob) s.release(mob);
                s.cuts.removeIf(c -> c.victim == body);
                if (s.destination == body) s.destination = null;
            }
        }
    }

    public void close() {
        if (sessions.remove(owner, this)) Cables.clear(owner);
        List.copyOf(pins.keySet()).forEach(this::release);
        marks.forEach(mark -> States.take(mark.body, mark.id, owner));
        marks.clear();
        pins.clear();
        nails.clear();
        cuts.clear();
        destination = null;
    }

    public boolean active() {
        return sessions.get(owner) == this
                && valid(owner)
                && grip == owner.getMainHandItem()
                && !grip.isEmpty();
    }

    private boolean valid(LivingEntity body) {
        return body.level() == level && body.isAlive() && !body.isRemoved();
    }

    private void tick() {
        if (!active()) {
            close();
            return;
        }
        prune();
        marks.removeIf(mark -> {
            if (!valid(mark.body)) States.take(mark.body, mark.id, owner);
            return States.count(mark.body, mark.id, owner) == 0;
        });
        for (Mob mob : List.copyOf(pins.keySet())) {
            if (!valid(mob) || fixed(mob) || pins.get(mob) <= level.getGameTime()) release(mob);
            else {
                mob.getNavigation().stop();
                mob.setDeltaMovement(Vec3.ZERO);
            }
        }
        if (destination != null) {
            if (!valid(destination) || staggered(owner) || !owner.hasLineOfSight(destination))
                destination = null;
            else {
                Vec3 delta =
                        destination
                                .position()
                                .subtract(owner.position())
                                .multiply(1, 0, 1)
                                .scale(1.0 / steps);
                Vec3 travel = safe(delta);
                owner.move(MoverType.SELF, travel);
                if (--steps <= 0 || travel.distanceToSqr(delta) > 1e-6) destination = null;
            }
        }
    }

    public record Cut(
            LivingEntity victim, double damage, double stagger, Vec3 localPoint, long tick) {}

    private record Mark(LivingEntity body, ResourceLocation id) {}

    private final Set<Mark> marks = new HashSet<>();

    /** A per-giver state whose remaining duration is cancelled with the grip. */
    public int mark(LivingEntity victim, ResourceLocation id) {
        if (!active() || !valid(victim) || !Targets.sweptUp(owner, victim)) return 0;
        var kind =
                io.github.virtuouz.slop.combat.impl.ability.AbilityData.state(
                        owner.registryAccess(), id);
        if (kind.isEmpty() || !kind.get().perGiver()) return 0;
        int count = States.give(victim, id, owner, null, false);
        if (count > 0) marks.add(new Mark(victim, id));
        return count;
    }

    private void prune() {
        if (level.getGameTime() >= expiry) cuts.clear();
        else cuts.removeIf(c -> !valid(c.victim));
    }

    public List<Cut> bank() {
        prune();
        return active() ? List.copyOf(cuts) : List.of();
    }

    public void defer(
            LivingEntity victim,
            Vec3 contact,
            double damage,
            double stagger,
            int duration,
            int perVictim,
            int total) {
        if (!active() || !valid(victim) || !Targets.sweptUp(owner, victim)) return;
        if (duration <= 0 || perVictim <= 0 || total <= 0)
            throw new IllegalArgumentException("bank limits");
        prune();
        var local = cuts.stream().filter(c -> c.victim == victim).toList();
        for (int i = 0; i <= local.size() - perVictim; i++) cuts.remove(local.get(i));
        while (cuts.size() >= total) cuts.removeFirst();
        expiry = level.getGameTime() + duration;
        cuts.add(
                new Cut(
                        victim,
                        damage,
                        stagger,
                        contact.subtract(victim.position()),
                        level.getGameTime()));
    }

    public void forget(int oldest) {
        cuts.subList(0, Math.clamp(oldest, 0, cuts.size())).clear();
    }

    public int open(double extraPerCut) {
        Map<LivingEntity, List<Cut>> groups = new LinkedHashMap<>();
        for (var cut : bank())
            groups.computeIfAbsent(cut.victim, key -> new ArrayList<>()).add(cut);
        cuts.clear();
        int paid = 0;
        for (var group : groups.values()) {
            var victim = group.getFirst().victim;
            if (!Targets.sweptUp(owner, victim)) continue;
            double amount =
                    group.stream().mapToDouble(Cut::damage).sum()
                            * (1 + extraPerCut * (group.size() - 1));
            if (victim.hurt(owner.damageSources().playerAttack(owner), (float) amount)) {
                stagger(victim, group.stream().mapToDouble(Cut::stagger).max().orElse(0));
                paid++;
            }
        }
        return paid;
    }

    private void stagger(LivingEntity victim, double points) {
        if (points <= 0) return;
        if (victim instanceof Mob mob) Stagger.add(mob, owner, points);
        if (victim instanceof ServerPlayer player)
            Stagger.add(player, owner.damageSources().playerAttack(owner), points);
    }

    public static boolean staggered(LivingEntity body) {
        return StaggerBars.stunned(body) || StaggerBars.interrupted(body) || Knockdown.active(body);
    }

    public static boolean fixed(LivingEntity body) {
        return !(body instanceof Mob)
                || Immovable.is(body)
                || Harm.isBoss(body)
                || !StaggerBars.usesKnockdown(body)
                || body.isPassenger()
                || body.getBbHeight() > 2.5
                || body.getBbWidth() > 1.4;
    }

    public boolean hold(Mob body, int ticks, double fallback) {
        if (!active() || !valid(body) || ticks <= 0 || body.isAlliedTo(owner)) return false;
        if (fixed(body)) {
            stagger(body, fallback);
            return false;
        }
        var other = held.putIfAbsent(body, this);
        if (other != null && other != this) return false;
        pins.put(body, level.getGameTime() + ticks);
        return true;
    }

    public boolean nail(Mob body, int ticks, double fallback) {
        if (!staggered(body) || nailed(body) || !hold(body, ticks, fallback)) return false;
        Knockdown.endKneel(body);
        BodyPose.sink(body, .85, ticks);
        nails.add(body);
        return true;
    }

    private final Set<Mob> nails = new HashSet<>();

    public static boolean nailed(Mob body) {
        var s = held.get(body);
        return s != null
                && s.active()
                && s.nails.contains(body)
                && s.pins.get(body) > body.level().getGameTime();
    }

    public void release(Mob body) {
        if (pins.remove(body) != null) {
            io.github.virtuouz.slop.combat.impl.weapon.lance.Carry.detach(body);
            BodyPose.recover(body);
        }
        nails.remove(body);
        held.remove(body, this);
    }

    /**
     * Called once per server tick for each slot of the load, or with an orbit socket for a swing.
     */
    public record Impact(Vec3 travel, boolean wall, LivingEntity other) {}

    public Impact drive(Mob body, Vec3 goal, double speed, double damagePerSpeed, double fallback) {
        return drive(body, goal, speed, damagePerSpeed, fallback, null);
    }

    /** Collect everyone crossed by a swinging load. Walls still end the hold. */
    public Impact drive(
            Mob body,
            Vec3 goal,
            double speed,
            double damagePerSpeed,
            double fallback,
            java.util.Set<LivingEntity> crossed) {
        if (!active()
                || held.get(body) != this
                || fixed(body)
                || !valid(body)
                || nails.contains(body)
                || !(speed > 0 && speed <= 32)) return new Impact(Vec3.ZERO, false, null);
        Vec3 start = body.position();
        Vec3 path = goal.subtract(start);
        if (path.length() > speed) path = path.normalize().scale(speed);
        int count = Math.max(1, (int) Math.ceil(path.length() / .1));
        Vec3 step = path.scale(1.0 / count);
        boolean wall = false;
        LivingEntity other = null;
        for (int i = 0; i < count; i++) {
            var next = body.getBoundingBox().move(step);
            if (!level.noCollision(body, next)) {
                wall = true;
                break;
            }
            var contacts =
                    level.getEntitiesOfClass(
                            LivingEntity.class,
                            next,
                            e -> e != body && e != owner && e.isAlive() && !e.isSpectator());
            if (crossed != null) {
                for (var e : contacts) if (Targets.sweptUp(owner, e)) crossed.add(e);
            } else
                other = contacts.stream().min(Comparator.comparingInt(Entity::getId)).orElse(null);
            if (other != null) break;
            body.move(MoverType.SELF, step);
        }
        Vec3 travel = body.position().subtract(start);
        if (wall || other != null) {
            release(body);
            float damage = (float) (damagePerSpeed * path.length());
            if (damage > 0) body.hurt(owner.damageSources().playerAttack(owner), damage);
            if (other != null && Targets.sweptUp(owner, other)) {
                if (damage > 0) other.hurt(owner.damageSources().playerAttack(owner), damage);
                if (fixed(other)) stagger(other, fallback);
            }
        }
        return new Impact(travel, wall, other);
    }

    private Vec3 safe(Vec3 delta) {
        int n = Math.max(1, (int) Math.ceil(delta.length() / .1));
        for (int i = 1; i <= n; i++) {
            var box = owner.getBoundingBox().move(delta.scale((double) i / n));
            if (!level.noCollision(owner, box)
                    || !level.getBlockCollisions(owner, box.move(0, -.2, 0)).iterator().hasNext()
                    || !level.getEntitiesOfClass(
                                    LivingEntity.class,
                                    box,
                                    e -> e != owner && e.isAlive() && !e.isSpectator())
                            .isEmpty()) {
                return delta.scale((double) (i - 1) / n);
            }
        }
        return delta;
    }

    public boolean dash(double reach, int ticks, boolean start) {
        if (!active() || destination != null || !(reach > 0 && reach <= 64) || ticks <= 0)
            return false;
        var from = owner.getEyePosition();
        var aim = Head.trace(owner, from, from.add(owner.getLookAngle().scale(reach)), 0);
        var body = aim.body();
        if (body == null
                || !Targets.sweptUp(owner, body)
                || safe(body.position()
                                        .subtract(owner.position())
                                        .multiply(1, 0, 1)
                                        .scale(1.0 / ticks))
                                .lengthSqr()
                        < 1e-6) return false;
        if (start) {
            destination = body;
            steps = ticks;
        }
        return true;
    }
}
