package io.github.virtuouz.slop.combat.impl.weapon.chainsickle;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One live attachment per owner. The session arbitrates competing hooks. */
public final class ChainSickle implements WeaponRule {
    private static final class Catch {
        Mob mob;
        Head hook;
        Tether tow;
        Entity part;
        Vec3 origin, aim;

        final LivePass finish = new LivePass();
        final Set<UUID> struck = new HashSet<>();
        boolean anchored, forward, follow, caught;
        double gap;
        int premature;
        long attached;
    }

    private final Map<ServerPlayer, Catch> catches = new WeakHashMap<>();

    @Override
    public String kind() {
        return "slop_combat:chain_sickle";
    }

    private static double clock(ServerPlayer p, Run r) {
        return r.tick(p.getServer().getTickCount()) + r.part().from();
    }

    private static Vec3 point(ServerPlayer p, Run r, String track) {
        return r.world(track, Vec3.ZERO, Travel.stand(p), p.getServer().getTickCount());
    }

    @Override
    public void entered(ServerPlayer p, Run r) {
        if (r.part().from() == 0 || r.node().equals("release")) {
            clear(p);
            catches.put(p, new Catch());
        } else if (catches.containsKey(p)) {
            catches.get(p).struck.clear();
        }
    }

    @Override
    public Choice choose(ServerPlayer p, Run r, Steering keys) {
        var c = catches.get(p);
        if (r != null && c != null) c.forward = keys.along() == StepWay.FORWARD;
        return null;
    }

    @Override
    public void pressed(ServerPlayer p, Run r, PressResult result) {
        var c = catches.get(p);
        if (c != null && r != null && result == PressResult.DISCARDED && clock(p, r) < 12)
            c.premature++;
        if (r == null || c == null || !r.node().equals("reap_cut")) return;
        double t = clock(p, r);
        if (result != PressResult.DISCARDED && t >= 32 && t <= 36 && c.mob != null) c.follow = true;
    }

    @Override
    public double force(ServerPlayer p, Run run, Entity victim) {
        // At full extension a movable catch takes the force of the pull.
        if (run.node().equals("main")) {
            if (p.distanceTo(victim) < 1.96) return 1.70;
            return victim instanceof Mob mob && !WeaponSession.fixed(mob) ? 1.97 : .98;
        }
        return 1;
    }

    @Override
    public Resolution beforeHit(ServerPlayer p, Run r, Graph.Blow b, Contact at, Entity e) {
        var c = catches.get(p);
        // Repeated yanks before extension spend the cast without a catch.
        if (r.node().equals("main") && c != null && c.premature >= 2) return Resolution.MISS;
        if (r.node().equals("release") && b.contact().orElse(0.) > 50) return Resolution.MISS;
        if (r.node().equals("release") && b.contact().orElse(100.) < 20 && c != null && c.caught)
            return Resolution.MISS;
        // Reap freezes the actual sight ray on release. Head tests the path up to
        // each new position against terrain and entities, including moving targets.
        if (r.node().equals("reap_cut") && b.track().equals("flying")) {
            // Multipart bosses expose Entity hitboxes outside Head's living-body query.
            if (c == null || c.caught || !EnemyHitboxes.is(e)) return Resolution.MISS;
        }
        return Resolution.NORMAL;
    }

    @Override
    public void hit(ServerPlayer p, Run r, Graph.Blow b, Entity e) {
        if (!Set.of("main", "reap_cut", "release").contains(r.node())
                || b.contact().orElse(100.) > 48) return;
        var c = catches.computeIfAbsent(p, k -> new Catch());
        Entity owner = EnemyHitboxes.owner(e);
        if (owner != e && !c.caught && r.node().equals("reap_cut")) c.part = e;
        latch(p, c, owner);
    }

    private static void latch(ServerPlayer p, Catch c, Entity e) {
        if (c.caught) return;
        c.caught = true;
        c.attached = p.level().getGameTime();
        if (!(e instanceof Mob mob) || !mob.isAlive()) return;
        c.gap = p.distanceTo(mob);
        if (WeaponSession.fixed(mob) || mob.isBlocking()) {
            c.anchored = true;
            return;
        }
        if (WeaponSession.of(p).hold(mob, 110, 20)) {
            c.mob = mob;
            c.gap = p.distanceTo(mob);
        }
    }

    @Override
    public String redirect(ServerPlayer p, Run r) {
        var c = catches.get(p);
        if (c == null) return null;
        double t = clock(p, r);
        if (r.node().equals("main") && c.premature >= 2) return "spoiled";
        if (r.node().equals("reap_cut")) {
            if (t >= 20 && c.anchored) {
                double room = Math.max(0, c.gap - 1.45);
                return "tow_" + Math.clamp((int) (room / .505), 0, 10);
            }
            if (t >= 20 && c.mob == null) return "reap_miss";
            if (t >= 35)
                return c.follow && c.mob != null
                        ? (c.forward ? "reap_slam" : "reap_swing")
                        : "finish";
        }
        if (c.anchored && r.node().equals("double")) return "giant";
        if (c.anchored && r.node().equals("swing")) return "unwind";
        if (r.node().equals("swing") && c.forward) return "slam";
        return null;
    }

    private static void cast(ServerPlayer p, Catch c, double t) {
        if (c.hook == null) {
            c.origin = p.getEyePosition();
            c.aim = p.getLookAngle();
            c.hook = new Head(p, c.origin);
        }
        if (c.caught || c.hook.attached()) return;
        double reach = 7 * Math.min(1, (t - 10) / 9);
        Vec3 from = c.hook.position();
        var hit = c.hook.advance(c.origin.add(c.aim.scale(reach)), .21, true);
        // Head clips the ray against blocks and living bodies. Some bosses
        // own separate non-living hitboxes in front of that first contact.
        Vec3 end = hit.point();
        var parts = p.level().getEntities(p, new AABB(from, end).inflate(.21), EnemyHitboxes::is);
        Entity nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Entity part : parts) {
            var box = part.getBoundingBox().inflate(.21);
            Vec3 touch = box.contains(from) ? from : box.clip(from, end).orElse(null);
            if (touch != null && touch.distanceToSqr(from) < distance) {
                distance = touch.distanceToSqr(from);
                nearest = part;
            }
        }
        if (nearest != null
                && EnemyHitboxes.owner(nearest) instanceof Mob boss
                && WeaponSession.fixed(boss)) {
            c.caught = true;
            var prior = boss.getDeltaMovement();
            if (nearest.hurt(
                    p.damageSources().playerAttack(p),
                    (float) (.8 * p.getAttributeValue(Attributes.ATTACK_DAMAGE)))) {
                c.anchored = true;
                c.part = nearest;
                c.gap = p.distanceTo(boss);
                Stagger.add(boss, p, 36);
            }
            boss.setDeltaMovement(prior);
            return;
        }
        if (hit.body() == null) return;
        var body = hit.body();
        boolean anchor = body instanceof Mob && WeaponSession.fixed(body);
        var blade = new LivePass.Part("hook", 1, .21, anchor ? 2.10 : 1.93, 1);
        Vec3 prior = body.getDeltaMovement();
        boolean connected =
                new LivePass.Hit(body, blade, hit.point(), 1)
                        .apply(p, p.getAttributeValue(Attributes.ATTACK_DAMAGE), anchor ? 36 : 12);
        // Damage adds vanilla knockback before the hold decision. Preserve a
        // fixed target's own motion, even on the very first contact tick.
        if (anchor) body.setDeltaMovement(prior);
        if (connected) latch(p, c, body);
        else c.caught = true;
    }

    @Override
    public void tick(ServerPlayer p, Run r) {
        // Dropping the captive ends the hold. The independent blade pass
        // still runs even when the body has already struck a wall.
        if (r.node().equals("release") && clock(p, r) >= 95)
            catches.computeIfAbsent(p, key -> new Catch());
        var c = catches.get(p);
        if (c == null) return;
        double t = clock(p, r);
        String node = r.node();
        if (node.equals("reap_cut") && t >= 10 && t <= 20) cast(p, c, t);
        if (t >= 36) releaseTow(p, c);
        if (node.startsWith("tow_") && c.part != null && t < 36) {
            if (!c.part.isAlive() || !p.hasLineOfSight(c.part)) {
                clear(p);
                return;
            }
            c.hook = new Head(p, c.part.getBoundingBox().getCenter());
        }
        if (node.startsWith("tow_")
                && c.hook != null
                && (c.part != null || c.hook.attached())
                && t < 36) {
            var pin = c.hook.position();
            double radius = p.getEyePosition().distanceTo(pin);
            long now = p.level().getGameTime();
            if (c.tow == null) {
                if (radius < .65 || radius > 7 || Tether.of(p) != null) return;
                c.tow = new Tether(now, pin, pin, new Winch.Line(radius, 7, .15));
                c.tow.sync(p);
            }
            if (Tether.of(p) != c.tow
                    || c.tow.blocked(p)
                    || !c.tow.line().valid(radius, 0, (int) (now - c.tow.start()))) {
                clear(p);
                return;
            }
            var start = point(p, r, "wrist_l");
            Cables.socket(p, 0, "wrist_l", start, pin, (float) start.distanceTo(pin));
        }
        if (node.equals("release") && !c.caught && t >= 46 && t <= 48) {
            Vec3 current = point(p, r, "tip_l");
            Vec3 last =
                    r.world("tip_l", Vec3.ZERO, Travel.stand(p), p.getServer().getTickCount() - 1);
            var weight = new LivePass.Part("weight", 1, .23, .65, 1);
            for (var hit :
                    new LivePass()
                            .sweep(
                                    p,
                                    List.of(
                                            new LivePass.Segment(
                                                    weight, last, last, current, current)))) {
                if (hit.apply(p, p.getAttributeValue(Attributes.ATTACK_DAMAGE), 12)) {
                    latch(p, c, hit.body());
                    break;
                }
            }
        }
        // The final reverse cut sweeps the whole moving crook. Resolve it
        // on the same clock as the weight and slam, once per victim.
        if (node.equals("release") && t >= 96 && t <= 97) {
            var edge = new LivePass.Part("hook", 1, .18, 1.25, 1);
            var stand = Travel.stand(p);
            double now = p.getServer().getTickCount();
            var cut =
                    new LivePass.Segment(
                            edge,
                            r.world("blade", Vec3.ZERO, stand, now - 1),
                            r.world("tip", Vec3.ZERO, stand, now - 1),
                            r.world("blade", Vec3.ZERO, stand, now),
                            r.world("tip", Vec3.ZERO, stand, now));
            for (var hit : c.finish.sweep(p, List.of(cut))) {
                hit.apply(p, p.getAttributeValue(Attributes.ATTACK_DAMAGE), 12);
            }
        }
        if (c.mob == null) return;
        var m = c.mob;
        var s = WeaponSession.of(p);
        double end =
                switch (node) {
                    case "main", "wrap" -> 22;
                    case "swing" -> 62;
                    case "double" -> 92;
                    case "slam" -> 37;
                    case "release" -> 84;
                    case "reap_slam" -> 58;
                    case "reap_swing" -> 83;
                    case "reap_cut", "finish" -> 44;
                    default -> 0;
                };
        if (t >= end
                || !m.isAlive()
                || m.isInWater()
                || p.isInWater()
                || p.distanceTo(m) > 8
                || !p.hasLineOfSight(m)
                || WeaponSession.fixed(m)) {
            clear(p);
            return;
        }
        Vec3 hand = point(p, r, "wrist_l");
        Vec3 chest = m.position().add(0, m.getBbHeight() * .62, 0);
        Cables.socket(p, 1, "load_" + m.getId(), hand, chest, (float) hand.distanceTo(chest));
        if (r.track("enemy_chest") == null || node.equals("main") || node.equals("wrap")) return;
        Vec3 target = point(p, r, "enemy_chest");
        boolean overhead =
                node.equals("slam")
                        || node.equals("reap_slam")
                        || node.equals("release") && t >= 69;
        if (node.equals("reap_cut") || node.equals("finish") || node.equals("release") && t < 69) {
            double age = p.level().getGameTime() - c.attached;
            double u = Math.clamp(age / 13., 0, 1);
            double distance = c.gap + (Math.min(c.gap, 1.43) - c.gap) * u * u * (3 - 2 * u);
            Vec3 toward = m.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            target = p.position().add(toward.scale(distance));
        }
        if (overhead && t >= end - 4) BodyPose.prone(m, 6);
        else BodyPose.drag(m, 5);
        Vec3 goal =
                new Vec3(
                        target.x,
                        p.getY() + (overhead ? Math.max(0, target.y - p.getY() - 1.18) : 0),
                        target.z);
        var crossed = new LinkedHashSet<LivingEntity>();
        var impact = s.drive(m, goal, .87, 0, 16, crossed);
        var motion = impact.travel();
        if (motion.horizontalDistance() > .02) {
            // Positive local Z of the thrown clip points behind the actor.
            m.setYBodyRot((float) Math.toDegrees(Math.atan2(motion.x, -motion.z)));
        }
        if ((node.equals("slam") || node.equals("reap_slam") || node.equals("release"))
                && t >= end - 1
                && m.onGround()
                && c.struck.add(m.getUUID())) {
            var floor = new LivePass.Part("slam", 1, .4, 1.35, 1);
            new LivePass.Hit(m, floor, m.position(), 1)
                    .apply(p, p.getAttributeValue(Attributes.ATTACK_DAMAGE), 100);
        }
        for (var victim : crossed) {
            if (!c.struck.add(victim.getUUID())) continue;
            var body = new LivePass.Part("body", 1, .39, node.equals("reap_cut") ? .65 : 1.40, 1);
            new LivePass.Hit(victim, body, victim.position(), 1)
                    .apply(p, p.getAttributeValue(Attributes.ATTACK_DAMAGE), 20);
        }
        if (impact.wall()) clear(p);
    }

    private static void releaseTow(ServerPlayer p, Catch c) {
        if (c.tow != null && Tether.of(p) == c.tow) Tether.clear(p);
        c.tow = null;
    }

    private void clear(ServerPlayer p) {
        var c = catches.remove(p);
        if (c == null) return;
        releaseTow(p, c);
        if (c.mob != null) WeaponSession.of(p).release(c.mob);
        for (int i = 0; i < 2; i++) Cables.span(p, i, Vec3.ZERO, Vec3.ZERO, 0);
    }

    @Override
    public void over(ServerPlayer p, Run r) {
        clear(p);
    }
}
