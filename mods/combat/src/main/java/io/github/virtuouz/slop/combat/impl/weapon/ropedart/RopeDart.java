package io.github.virtuouz.slop.combat.impl.weapon.ropedart;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Action state belongs to this grip. Only a completed manual change sets the stance. */
public final class RopeDart implements WeaponRule {
    private static final AttachmentType<Grip> GRIP =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:rope_dart_grip"), b -> {});

    private static final class Grip {
        final WeaponSession session;
        boolean far;
        boolean changed;
        boolean spent;
        boolean latched;
        long lastPress = -100;
        long rushedUntil;
        Vec3 footing;
        long focusedUntil;
        Head head;
        Mob captive;
        int struck = -1;
        long closingUntil;
        Vec3 previous;
        Vec3 launch;
        Vec3 goal;

        Grip(ServerPlayer p) {
            session = WeaponSession.of(p);
        }
    }

    private static Grip grip(ServerPlayer p) {
        Grip g = p.getAttached(GRIP);
        if (g == null || !g.session.active()) {
            g = new Grip(p);
            p.setAttached(GRIP, g);
        }
        return g;
    }

    public String kind() {
        return "slop_combat:rope_dart";
    }

    private Branch route(String name, int cooldown) {
        return new Branch(ResourceLocation.parse(kind() + "/" + name), cooldown, true);
    }

    @Override
    public Choice choose(ServerPlayer p, Run run, Steering keys) {
        var g = grip(p);
        var eye = p.getEyePosition();
        var aim = Head.trace(p, eye, eye.add(p.getLookAngle().scale(8)), .13);
        boolean terrain = keys.along() != StepWay.BACK && aim.block() != null;
        return new Choice(
                g.far && run == null ? route("long", 0) : null,
                route(terrain ? "terrain" : "special", 25));
    }

    @Override
    public void pressed(ServerPlayer p, Run run, PressResult result) {
        var g = grip(p);
        long now = p.level().getGameTime();
        // An early second tug takes the tension out of the next cut.
        if (run != null && now - g.lastPress < 5) g.rushedUntil = now + 8;
        // A step between presses brings the next circle onto a narrow line.
        // Side contacts still stagger, but take only a glancing cut.
        if (g.footing != null && p.position().subtract(g.footing).horizontalDistance() > .55)
            g.focusedUntil = now + 40;
        g.footing = p.position();
        g.lastPress = now;
    }

    @Override
    public double force(ServerPlayer p, Run run, Entity victim) {
        var g = grip(p);
        long now = p.level().getGameTime();
        if (now < g.rushedUntil) return .48;
        if (!run.plan().id().getPath().endsWith("/main") || now >= g.focusedUntil) return .96;
        var aim = p.getLookAngle().multiply(1, 0, 1).normalize();
        var offset = victim.position().subtract(p.position());
        double miss = Math.abs(aim.cross(offset).y);
        double centre = Math.clamp((.8 - miss) / .6, 0, 1);
        // A braced target stops the head. On a passing cut reserve momentum for the sweep.
        boolean braced = victim instanceof Mob mob && WeaponSession.fixed(mob);
        return .18 + (braced ? 1.48 : 1.12) * centre;
    }

    @Override
    public String redirect(ServerPlayer p, Run run) {
        var g = grip(p);
        if (run.node().equals("switchout") && g.far && !g.changed) return "switchin";
        if (run.node().equals("switchin") && !g.far && !g.changed) return "switchout";
        if (run.node().equals("stab") && run.ask().held().across() == StepWay.RIGHT)
            return "behind";
        return null;
    }

    @Override
    public void hit(ServerPlayer p, Run run, Graph.Blow blow, Entity victim) {
        if (run.plan().id().getPath().endsWith("/long")) {
            var g = grip(p);
            g.struck = victim.getId();
            g.closingUntil = p.level().getGameTime() + 24;
        }
    }

    @Override
    public void entered(ServerPlayer p, Run run) {
        var g = grip(p);
        g.spent = g.changed = g.latched = false;
        g.head = null;
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact c, Entity target) {
        var g = grip(p);
        if (run.plan().id().getPath().endsWith("/long")) {
            if (g.spent || p.getEyePosition().distanceTo(c.place()) > 8.2) return Resolution.MISS;
            g.spent = true;
        }
        return Resolution.NORMAL;
    }

    private static void bite(ServerPlayer p, Grip g, Head.Contact c, boolean pull) {
        if (!g.head.attached()) return;
        if (pull) {
            if (c.body() instanceof Mob mob
                    && mob.getId() == g.struck
                    && p.level().getGameTime() <= g.closingUntil
                    && !WeaponSession.fixed(mob)
                    && g.session.hold(mob, 14, 0)) {
                g.struck = -1;
                g.captive = mob;
                BodyPose.reel(mob, 14);
                Vec3 delta = p.position().subtract(mob.position()).multiply(1, 0, 1);
                g.goal =
                        mob.position()
                                .add(
                                        delta.normalize()
                                                .scale(Math.clamp(delta.length() - 1.45, 0, 3)));
            } else g.head.release();
            return;
        }
        Vec3 pin = g.head.position();
        double length = pin.distanceTo(p.getEyePosition());
        if (length < .7 || length > 8.01) {
            g.head.release();
            return;
        }
        Vec3 lip = pin;
        if (c.block() != null
                && pin.y > c.block().getY() + .01
                && p.level().isEmptyBlock(c.block().above())
                && p.level().isEmptyBlock(c.block().above(2)))
            lip = c.block().getCenter().add(0, .5, 0);
        new Tether(p.level().getGameTime(), pin, lip, new Winch.Line(length, length, .20)).sync(p);
        g.previous = p.getEyePosition();
        g.latched = true;
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        var g = grip(p);
        long now = p.level().getGameTime();
        double t = run.tick(now);
        String n = run.node();
        if (n.equals("switchout") || n.equals("switchin")) {
            if (t >= (n.equals("switchout") ? 8 : 15)) {
                g.far = n.equals("switchout");
                g.changed = true;
            }
            return;
        }
        int hit =
                switch (n) {
                    case "ledge", "pull" -> 7;
                    case "stab", "behind", "vault" -> 9;
                    default -> -1;
                };
        if (hit < 0 || t < hit - 3) return;
        if (g.head == null) {
            g.launch = p.getEyePosition();
            g.goal = g.launch.add(p.getLookAngle().scale(8));
            g.head = new Head(p, g.launch);
        }
        if (!g.spent) {
            double fraction = Math.min(1, (t - hit + 3) / 3);
            var c = g.head.advance(g.launch.lerp(g.goal, fraction), .13, true);
            if (c.hit()) bite(p, g, c, n.equals("pull"));
            g.spent = c.hit() || fraction == 1;
        }
        if (g.captive != null && g.head.attached()) {
            if (g.captive.position().distanceTo(g.goal) < .2 || t >= 21) {
                g.session.release(g.captive);
                g.captive = null;
                g.head.release();
            } else g.session.drive(g.captive, g.goal, .35, 0, 0);
        }
        if (g.latched) {
            var line = Tether.of(p);
            if (line == null
                    || !g.head.attached()
                    || line.blocked(p)
                    || !line.line()
                            .valid(
                                    line.pin().distanceTo(p.getEyePosition()),
                                    g.previous.distanceTo(p.getEyePosition()),
                                    (int) (now - line.start()))) {
                Tether.clear(p);
                g.head.release();
                g.latched = false;
            }
            g.previous = p.getEyePosition();
        }
        Vec3 tip = g.head.position();
        var hand = p.getRopeHoldPosition(1);
        String socket = g.captive == null ? "muzzle" : "dart_bite/" + g.captive.getId();
        Cables.socket(
                p,
                0,
                socket,
                hand,
                tip,
                g.head.attached() || !g.spent ? (float) hand.distanceTo(tip) : 0);
    }

    @Override
    public void over(ServerPlayer p, Run run) {
        var g = p.getAttached(GRIP);
        if (g == null) return;
        if (g.captive != null) g.session.release(g.captive);
        g.captive = null;
        g.head = null;
        Tether.clear(p);
        Cables.socket(p, 0, "muzzle", p.position(), p.position(), 0);
    }
}
