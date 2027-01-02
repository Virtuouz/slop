package io.github.virtuouz.slop.combat.impl.weapon.flail;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** Only the shared input clock can carry a pull across a node boundary. */
public final class Flail implements WeaponRule {
    private static final class Swing {
        int gain;
        boolean spoiled, queued, detour, spent;
        Mob captive, thrown;
        Vec3 anchor;
        final Set<UUID> swept = new HashSet<>();
    }

    private final Map<WeaponSession, Swing> swings = new WeakHashMap<>();

    public String kind() {
        return "slop_combat:flail";
    }

    private Swing state(ServerPlayer player) {
        return swings.computeIfAbsent(WeaponSession.of(player), key -> new Swing());
    }

    public void pressed(ServerPlayer player, Run run, PressResult result) {
        if (run == null || !run.plan().id().getPath().equals("flail/main")) return;
        var s = state(player);
        if (result == PressResult.DISCARDED || s.queued) {
            s.spoiled = true;
            s.gain = 0;
        } else {
            s.queued = true;
        }
    }

    public void entered(ServerPlayer player, Run run) {
        var s = state(player);
        String name = run.node();
        boolean follows = name.startsWith("main") || name.startsWith("left");
        boolean linked = s.queued && follows && !name.endsWith("0") && !s.spoiled;
        s.spent = false;
        s.detour = s.spoiled && follows;
        s.gain = linked ? Math.min(4, s.gain + 1) : 0;
        s.queued = false;
        s.spoiled = false;
    }

    public String redirect(ServerPlayer p, Run run) {
        var s = state(p);
        if (!s.detour) return null;
        s.detour = false;
        String node = run.node();
        return "right" + node.charAt(node.length() - 1);
    }

    public double force(ServerPlayer player, Run run, Entity victim) {
        var s = state(player);
        // A second body meets the glancing run-out of the same swing.
        if (s.spent) return .22;
        if (s.spoiled) return .54;
        // As the iron crosses the sight line the player can put their weight
        // behind it. An off-centre catch spends some of that force turning it.
        double power = 1 + .105 * s.gain;
        if (!run.plan().id().getPath().equals("flail/main")
                || !(victim instanceof Mob mob)
                || WeaponSession.fixed(mob)) return power;
        Vec3 offset = mob.position().subtract(player.position());
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        double side = Math.abs(offset.cross(forward).y) - mob.getBbWidth() / 2;
        // Starting from rest costs force. A long uninterrupted run earns
        // it back as the chain straightens, especially on the final fall.
        double momentum = .90 + .07 * s.gain;
        // Giving ground unloads the chain. Only forward or planted catches
        // can transfer all of the swing into the target.
        Vec3 travel = player.position().subtract(player.xo, player.yo, player.zo);
        momentum *= 1 - .25 * Math.clamp(-travel.dot(forward) / .18, 0, 1);
        if (!run.node().startsWith("main")) momentum *= .88;
        return power * momentum * (1 - .22 * Math.clamp(side / .5, 0, 1));
    }

    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity target) {
        var s = state(player);
        int gain = s.spent ? 0 : s.gain;
        if (run.plan().id().getPath().equals("flail/main")) s.spent = true;
        if (gain > 0 && target instanceof Mob mob) Stagger.add(mob, player, 2 * gain);
    }

    public static boolean eligible(Mob mob) {
        if (!mob.isAlive()) return false;
        if (Harm.isBoss(mob) || Immovable.is(mob)) return true;
        return Knockdown.active(mob) && !WeaponSession.fixed(mob);
    }

    private Mob target(ServerPlayer p) {
        return p
                .level()
                .getEntitiesOfClass(
                        Mob.class,
                        p.getBoundingBox().inflate(3),
                        m ->
                                eligible(m)
                                        && Targets.sweptUp(p, m)
                                        && p.hasLineOfSight(m)
                                        && p.distanceToSqr(m) <= 9
                                        && m.position()
                                                        .subtract(p.position())
                                                        .normalize()
                                                        .dot(p.getLookAngle())
                                                > .5)
                .stream()
                .min(Comparator.comparingDouble(p::distanceToSqr))
                .orElse(null);
    }

    public boolean canBegin(ServerPlayer p, ResourceLocation id) {
        return target(p) != null;
    }

    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact contact, Entity e) {
        if (!run.node().equals("hook")) return Resolution.NORMAL;
        if (!(e instanceof Mob mob) || !eligible(mob) || !Targets.sweptUp(p, mob))
            return Resolution.MISS;
        var s = state(p);
        if (s.captive != null) return Resolution.MISS;
        if (WeaponSession.fixed(mob)) {
            var box = mob.getBoundingBox();
            Vec3 from = p.getEyePosition();
            Vec3 impact = contact == null ? box.getCenter() : contact.place();
            Vec3 through = impact.add(impact.subtract(from).normalize().scale(.25));
            var surface = box.clip(from, through).or(() -> box.clip(from, box.getCenter()));
            s.anchor = surface.orElse(impact).subtract(mob.position());
            Stagger.add(mob, p, 35);
        } else {
            if (!WeaponSession.of(p).hold(mob, 26, 0)) return Resolution.MISS;
            Knockdown.endKneel(mob);
            BodyPose.reel(mob, 25);
        }
        s.captive = mob;
        return Resolution.STORED;
    }

    @Override
    public float incoming(
            ServerPlayer owner, net.minecraft.world.damagesource.DamageSource source, float loss) {
        var swing = swings.get(WeaponSession.of(owner));
        if (swing != null
                && swing.captive != null
                && source.getDirectEntity() == swing.captive
                && !WeaponSession.fixed(swing.captive)) return 0;
        return loss;
    }

    private void sweep(ServerPlayer p, Swing s, LivingEntity other) {
        if (other instanceof Mob m
                && m != s.captive
                && m != s.thrown
                && Targets.sweptUp(p, m)
                && s.swept.add(m.getUUID())) Stagger.add(m, p, 28);
    }

    public void tick(ServerPlayer p, Run run) {
        if (!run.node().equals("hook")) return;
        var session = WeaponSession.of(p);
        var s = state(p);
        var m = s.captive;
        if (m == null) {
            if (s.thrown != null && s.thrown.isAlive())
                for (var other :
                        p.level()
                                .getEntitiesOfClass(
                                        Mob.class,
                                        s.thrown
                                                .getBoundingBox()
                                                .expandTowards(s.thrown.getDeltaMovement())))
                    sweep(p, s, other);
            return;
        }
        double now = p.server.getTickCount();
        double age = run.tick(now);
        if (!m.isAlive() || m.level() != p.level() || !p.hasLineOfSight(m)) {
            over(p, run);
            return;
        }
        var stand = new Stand(p.position(), p.getYRot(), p.getXRot());
        var eye = run.world("eye", Vec3.ZERO, stand, now);
        var tip = run.world("tip", Vec3.ZERO, stand, now);
        var centre = s.anchor == null ? m.getBoundingBox().getCenter() : m.position().add(s.anchor);
        Cables.socket(p, 0, "eye", eye, centre, (float) eye.distanceTo(centre));
        if (WeaponSession.fixed(m)) {
            if (age >= 14) over(p, run);
            return;
        }
        if (age >= 29.5) {
            // Integrate the turn into the launch. The mob's own physics
            // won't carry the ejection velocity until the next server tick.
            Vec3 velocity = p.getLookAngle().scale(.98).add(0, .24, 0);
            Vec3 tangent = tip.add(0, -.65, 0).subtract(m.position());
            var last = session.drive(m, m.position().add(tangent.lerp(velocity, .65)), 1.1, 0, 0);
            if (last.other() != null) sweep(p, s, last.other());
            if (last.wall() || last.other() != null) {
                over(p, run);
                return;
            }
            session.release(m);
            BodyPose.eject(m, velocity);
            s.thrown = m;
            s.captive = null;
            Cables.socket(p, 0, "eye", eye, centre, 0);
            return;
        }
        var goal = new Vec3(tip.x, Math.max(p.getY(), tip.y - .65), tip.z);
        var impact = session.drive(m, goal, 1.4, 0, 0);
        if (impact.other() != null) {
            sweep(p, s, impact.other());
            if (!session.hold(m, Math.max(1, 31 - (int) age), 0)) over(p, run);
        } else if (impact.wall()) over(p, run);
    }

    public void over(ServerPlayer p, Run run) {
        var session = WeaponSession.of(p);
        var s = swings.remove(session);
        if (s != null && s.captive != null) {
            session.release(s.captive);
            Cables.socket(p, 0, "eye", p.position(), p.position(), 0);
        }
    }
}
