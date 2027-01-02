package io.github.virtuouz.slop.combat.impl.weapon.harpoon;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** The stock never leaves the two hand sockets. Only the detachable ends fly. */
public final class Harpoon implements AirHooks.Rider {
    private record Opening(Mob victim, WeaponSession session, long until) {
        boolean expired(ServerPlayer owner) {
            if (session.active()
                    && victim.isAlive()
                    && owner.level().getGameTime() < until
                    && WeaponRule.held(owner) instanceof Harpoon
                    && !WeaponSession.staggered(owner)) return false;
            session.release(victim);
            return true;
        }
    }

    private static final Map<ServerPlayer, Opening> openings = new WeakHashMap<>();
    private final Map<ServerPlayer, Line> lines = new IdentityHashMap<>();

    public Harpoon() {
        // Holding stops navigation. Also stop a point-blank melee swing until the body can rise.
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(
                (body, source, amount) ->
                        !(source.getDirectEntity() instanceof Mob attacker)
                                || openings.values().stream().noneMatch(o -> o.victim == attacker));
        ServerTickEvents.END_SERVER_TICK.register(server ->
                openings.entrySet()
                        .removeIf(e ->
                                e.getKey().server == server && e.getValue().expired(e.getKey())));
        // A winch can continue after the last graph node. No active run is needed for recall.
        ServerTickEvents.END_SERVER_TICK.register(server ->
                lines.values().removeIf(line -> line.owner.server == server && line.advance()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> lines.keySet().removeIf(p -> p.server == server));
    }

    public String kind() {
        return "slop_combat:harpoon";
    }

    @Override
    public boolean canBegin(ServerPlayer p, ResourceLocation ability) {
        Line l = lines.get(p);
        return (p.onGround() || !AirHooks.trip(p).full()) && (l == null || l.anchorAvailable());
    }

    public void recast(ServerPlayer p) {
        if (lines.containsKey(p)) return;
        Line line = new Line(p);
        line.node = "hook";
        line.hook = line.fired = true;
        line.launchPoint = p.getEyePosition();
        line.direction = p.getLookAngle();
        line.gold = line.flying = new Head(p, line.launchPoint);
        lines.put(p, line);
        p.level()
                .playSound(
                        null,
                        p.blockPosition(),
                        SoundEvents.CROSSBOW_SHOOT,
                        SoundSource.PLAYERS,
                        1,
                        .85f);
    }

    @Override
    public void entered(ServerPlayer p, Run run) {
        Line line = lines.computeIfAbsent(p, Line::new);
        line.enter(run);
    }

    @Override
    public void pressed(ServerPlayer p, Run current, PressResult result) {
        Line line = lines.get(p);
        if (current == null
                || line == null
                || line.fired
                || line.action != current.action()
                || result != PressResult.DISCARDED
                || launch(line.node) == Integer.MAX_VALUE) return;
        // Repeatedly tripping the sear during the draw bleeds off spring tension.
        if (++line.early == 2)
            p.level()
                    .playSound(
                            null,
                            p.blockPosition(),
                            SoundEvents.CROSSBOW_LOADING_END.value(),
                            SoundSource.PLAYERS,
                            .6f,
                            .55f);
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        Line line = lines.get(p);
        if (line != null
                && line.action == run.action()
                && !line.fired
                && run.tick(p.server.getTickCount()) >= launch(run.node())) line.fire(run);
    }

    @Override
    public void over(ServerPlayer p, Run run) {
        Line l = lines.get(p);
        if (l != null && l.action == run.action() && p.server.getTickCount() + 1 < run.end())
            l.retract();
    }

    // A ranged shot needs clear space for the bolt to reach full force.
    // Against a boss, stay outside its longer striking distance.
    static double shotPower(double gap, boolean boss) {
        if (boss) return gap >= 4.6 ? 1.53 : 1.26;
        return gap >= 3 ? 1.56 : 1.36;
    }

    static int launch(String node) {
        return switch (node) {
            case "main", "slam" -> 7;
            case "release" -> 1;
            case "crouch", "back" -> 8;
            case "hook", "hookboss" -> 9;
            case "left" -> 10;
            case "blue" -> 11;
            case "jump" -> 12;
            case "right" -> 13;
            case "sprint" -> 25;
            default -> Integer.MAX_VALUE;
        };
    }

    private static final LivePass.Part POINT = new LivePass.Part("harpoon", 1, .09, 1, 1);

    enum Drive {
        STOP,
        WIND,
        STRAIN,
        BREAK
    }

    static Drive driveAt(int age, double distance, boolean clear, boolean movable, boolean spent) {
        if (!clear || distance > 10 || age > 60) return Drive.BREAK;
        if (age <= 5 || spent) return Drive.STOP;
        if (!movable) return Drive.STRAIN;
        return age <= 15 ? Drive.WIND : Drive.BREAK;
    }

    static double speed(double separation, boolean split, boolean water) {
        return Math.min(water ? .3 : .6, separation / (split ? 2 : 1));
    }

    static final class Line {
        final ServerPlayer owner;
        final WeaponSession session;
        Tether mount;
        Head gold, blue, flying;
        Mob first, second;
        String node;
        int seated, early, action, age, flight, returning, idle, lastStep;
        boolean fired, linked, charged, hook, reel, crashed, recall, suspended;
        Vec3 direction, lastPlant, launchPoint, landing;

        Line(ServerPlayer player) {
            owner = player;
            session = WeaponSession.of(player);
        }

        boolean anchorAvailable() {
            return returning == 0
                    && blue == null
                    && gold != null
                    && gold.attached()
                    && (first == null || WeaponSession.fixed(first));
        }

        void enter(Run run) {
            action = run.action();
            node = run.node();
            if (node.equals("main") && openings.containsKey(owner))
                owner.setAttached(AirHooks.FINISH, owner.level().getGameTime());
            early = 0;
            fired = false;
            if (returning > 0) {
                fired = true;
                return;
            }
            if (node.equals("recall")) {
                recall = true;
                if (crashed) retract();
            } else if (node.equals("hook") || node.equals("hookboss")) {
                hook = true;
                if (anchorAvailable()) {
                    fired = true;
                    age = 0;
                }
            } else if (node.equals("blue") || node.equals("sight") || node.equals("slam")) {
                if (gold == null || blue != null) {
                    fired = true;
                    retract();
                }
            } else if (gold != null) {
                fired = true;
                retract();
            }
        }

        void fire(Run run) {
            fired = true;
            boolean other = node.equals("blue") || node.equals("slam");
            if (other && (gold == null || !gold.attached() || first == null)) {
                retract();
                return;
            }
            charged = node.equals("slam");
            reel = node.equals("release");
            // Aim from the eye, but start at the exported socket. Trace the short
            // shoulder-to-tip span too, so a wall cannot be bypassed by the barrel.
            Vec3 eye = owner.getEyePosition();
            Opening opening = openings.get(owner);
            if (opening != null
                    && node.equals("main")
                    && owner.distanceTo(opening.victim) < 2
                    && owner.hasLineOfSight(opening.victim)
                    && owner.getLookAngle()
                                    .multiply(1, 0, 1)
                                    .normalize()
                                    .dot(
                                            opening.victim
                                                    .position()
                                                    .subtract(owner.position())
                                                    .multiply(1, 0, 1)
                                                    .normalize())
                            > .75) {
                openings.remove(owner);
                hit(opening.victim, 1.36, 12);
                if (!opening.victim.isAlive() && BodyPose.shared(opening.victim))
                    opening.victim.setAttached(AirHooks.FINISH, owner.level().getGameTime());
                owner.level()
                        .playSound(
                                null,
                                owner.blockPosition(),
                                SoundEvents.CROSSBOW_SHOOT,
                                SoundSource.PLAYERS,
                                1,
                                .65f);
                owner.setDeltaMovement(owner.getLookAngle().multiply(-.33, 0, -.33));
                owner.hurtMarked = true;
                session.release(opening.victim);
                retract();
                return;
            }
            var sight = Head.trace(owner, eye, eye.add(owner.getLookAngle().scale(12)), 0);
            Vec3 muzzle =
                    run.world(
                            "muzzle",
                            Vec3.ZERO,
                            new Stand(owner.position(), owner.getYRot(), owner.getXRot()),
                            run.time(launch(node)));
            Vec3 end = Head.trace(owner, eye, muzzle, 0).hit() ? eye : muzzle;
            if (sight.point().distanceTo(eye) < 1.4) end = eye;
            direction = sight.point().subtract(end).normalize();
            launchPoint = end;
            flying = new Head(owner, end);
            if (other) blue = flying;
            else gold = flying;
            flight = 0;
            owner.level()
                    .playSound(
                            null,
                            owner.blockPosition(),
                            SoundEvents.CROSSBOW_SHOOT,
                            SoundSource.PLAYERS,
                            1,
                            .75f);
        }

        boolean hit(LivingEntity body, double scale, double stagger) {
            if (io.github.virtuouz.slop.core.impl.gear.Harm.isBoss(body)) scale *= 1.28;
            // The line supplies the impulse. Keep existing momentum and gravity,
            // but don't add a second upward melee knockback to an attached mob.
            Vec3 before = body.getDeltaMovement();
            boolean attached = !WeaponSession.fixed(body) && body instanceof Mob;
            boolean hurt =
                    new LivePass.Hit(body, POINT, body.getBoundingBox().getCenter(), 0)
                            .apply(
                                    owner,
                                    owner.getAttributeValue(Attributes.ATTACK_DAMAGE) * scale,
                                    stagger);
            if (hurt && attached) body.setDeltaMovement(before);
            return hurt;
        }

        void fly() {
            var contact = flying.advance(flying.position().add(direction.scale(2)), .09, true);
            flight++;
            if (!contact.hit()) {
                if (flight >= 6) retract();
                return;
            }
            LivingEntity target = contact.body();
            if (target != null) {
                double power =
                        hook
                                ? .4
                                : blue != null
                                        ? .65
                                        : reel
                                                ? 1.2
                                                : shotPower(
                                                        owner.distanceTo(target),
                                                        io.github.virtuouz.slop.core.impl.gear.Harm
                                                                .isBoss(target));
                if (target == first
                        || !hit(target, early >= 2 ? power * .45 : power, early >= 2 ? 5 : 12)
                        || !(target instanceof Mob mob)
                        || !mob.isAlive()) {
                    retract();
                    return;
                }
                if (blue == null) first = mob;
                else second = mob;
            }
            if (hook && contact.block() != null) {
                Vec3 top = Vec3.atBottomCenterOf(contact.block().above());
                if (contact.point().y > contact.block().getY() + .01
                        && top.y > owner.getY()
                        && owner.level()
                                .noCollision(
                                        owner,
                                        owner.getBoundingBox()
                                                .move(top.subtract(owner.position()))))
                    landing = top;
            }
            flying = null;
            age = 0;
            if (hook && first != null && !WeaponSession.fixed(first)) retract();
            else if (blue != null) {
                linked = true;
                lastPlant = first.position();
            } else if (!hook && first == null) retract();
        }

        void release() {
            if (first != null && !openings.containsKey(owner)) session.release(first);
            if (second != null) session.release(second);
        }

        void retract() {
            if (returning != 0) return;
            release();
            returning = mount == null && !openings.containsKey(owner) ? 9 : 2;
            if (mount != null) Tether.clear(owner);
            flying = null;
        }

        void show(Head head, int slot) {
            if (head == null) return;
            Vec3 fallback = owner.getEyePosition().add(owner.getLookAngle()).add(0, -.3, 0);
            int body = returning == 0 && first != null && head.attached() ? first.getId() : 0;
            Cables.bind(
                    owner,
                    slot,
                    "muzzle",
                    fallback,
                    head.position(),
                    returning == 1 ? 0 : (float) Math.max(.1, fallback.distanceTo(head.position())),
                    0,
                    body,
                    returning == 0);
        }

        boolean advance() {
            if (!session.active() || owner.hasDisconnected()) {
                Tether.clear(owner);
                release();
                return true;
            }
            if (WeaponSession.staggered(owner)) retract();
            if (returning > 0) {
                if (gold != null) gold.recall(returning);
                if (blue != null) blue.recall(returning);
                show(gold, 0);
                show(blue, 1);
                return --returning == 0;
            }
            if (gold == null) return ++idle > 120 && !node.equals("special");
            if (gold != flying && !gold.attached()) retract();
            else if (flying != null) fly();
            else if (++age > (hook || reel ? Winch.TIME : 60)) retract();
            else if (linked) wind();
            else if (hook || reel) haul();
            else if (age > 7 && !Set.of("blue", "sight", "slam").contains(node)) {
                pierce();
                retract();
                returning = 5;
            }
            if (blue == null) show(gold, 0);
            else {
                gold.show(0, 0);
                Vec3 a = gold.position(), b = blue.position();
                Cables.bind(
                        owner,
                        1,
                        "",
                        a,
                        b,
                        (float) Math.max(.01, a.distanceTo(b)),
                        first == null ? 0 : first.getId(),
                        second == null ? 0 : second.getId(),
                        true);
            }
            return false;
        }

        void pierce() {
            if (first == null || !first.isAlive()) return;
            Vec3 from = gold.position();
            double remaining = Math.min(.75, 12 - from.distanceTo(launchPoint));
            if (remaining <= 0) return;
            Vec3 to = from.add(direction.scale(remaining));
            var pass = new LivePass();
            for (var hit :
                    pass.sweep(owner, List.of(new LivePass.Segment(POINT, from, from, from, to)))) {
                if (hit.body() != first) hit(hit.body(), 1, 12);
            }
            Vec3 stop =
                    owner.level()
                            .clip(
                                    new ClipContext(
                                            from,
                                            to,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            owner))
                            .getLocation();
            gold.release();
            gold = new Head(owner, stop);
        }

        void haul() {
            if (seated > 0) {
                if (--seated == 0) retract();
                return;
            }
            double speed = owner.isInWater() ? .3 : .6;
            if (first == null || WeaponSession.fixed(first)) {
                var point = gold.position();
                double distance = point.distanceTo(owner.getEyePosition());
                if (mount == null) {
                    if (distance < .68 || distance > 12) {
                        retract();
                        return;
                    }
                    var resource = ResourceLocation.parse("slop_combat:winch/harpoon.json");
                    try (var reader =
                            owner.server
                                    .getResourceManager()
                                    .getResourceOrThrow(resource)
                                    .openAsReader()) {
                        double extra =
                                com.google.gson.JsonParser.parseReader(reader)
                                        .getAsJsonObject()
                                        .get("extra")
                                        .getAsDouble();
                        mount =
                                new Tether(
                                        owner.level().getGameTime(),
                                        point,
                                        landing == null ? point : landing,
                                        new Winch.Line(distance, 12, extra));
                    } catch (java.io.IOException | RuntimeException invalid) {
                        retract();
                        return;
                    }
                    if (hook) AirHooks.latched(owner);
                    mount.sync(owner);
                } else {
                    if (Tether.of(owner) == null
                            || !mount.line().valid(distance, 0, age)
                            || distance < .68
                            || mount.blocked(owner)) {
                        retract();
                        return;
                    }
                    if (first != null) {
                        mount = new Tether(mount.start(), point, point, mount.line());
                        mount.sync(owner);
                    }
                }
            } else if (age > 19) {
                retract();
            } else if (first.distanceTo(owner) < 1.35) {
                if (age >= 10) {
                    hit(first, .65, 12);
                    release();
                    // Keep the bite through the three-tick prone blend and client interpolation.
                    seated = 6;
                    BodyPose.prone(first, 22);
                    if (session.hold(first, 22, 0))
                        openings.put(
                                owner,
                                new Opening(first, session, owner.level().getGameTime() + 22));
                } else if (!session.hold(first, 2, 0)) retract();
            } else if (!session.hold(first, 2, 0)) retract();
            else {
                facePull(first, owner.position(), age == 1);
                // An incoming hit can lift the hunter. Reel along the floor
                // even during that arc, never up to the hunter's airborne feet.
                Vec3 goal =
                        new Vec3(owner.getX(), Math.min(first.getY(), owner.getY()), owner.getZ());
                if (session.drive(first, goal, speed, 0, 0).wall()) retract();
            }
        }

        void facePull(Mob body, Vec3 target, boolean start) {
            Vec3 d = target.subtract(body.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            body.setYRot(yaw);
            body.setYBodyRot(yaw);
            body.setYHeadRot(yaw);
            if (start) BodyPose.reel(body, 12);
        }

        void wind() {
            Vec3 a = gold.position(), b = blue.position();
            boolean clear =
                    blue.attached()
                            && owner.level()
                                            .clip(
                                                    new ClipContext(
                                                            a,
                                                            b,
                                                            ClipContext.Block.COLLIDER,
                                                            ClipContext.Fluid.NONE,
                                                            owner))
                                            .getLocation()
                                            .distanceTo(b)
                                    <= .1;
            boolean moveA = !WeaponSession.fixed(first);
            boolean moveB = second != null && !WeaponSession.fixed(second);
            Drive mode = driveAt(age, a.distanceTo(b), clear, moveA || moveB, crashed);
            if (mode == Drive.BREAK) {
                retract();
                return;
            }
            if (suspended && moveA && !session.hold(first, 2, 0)) {
                retract();
                return;
            }
            if (mode == Drive.STOP) return;
            if (mode == Drive.STRAIN) {
                if (first.onGround()
                        && age - lastStep >= 10
                        && first.position().distanceTo(lastPlant) >= .55) {
                    lastPlant = first.position();
                    lastStep = age;
                    Stagger.add(first, owner, 12);
                    if (recall) retract();
                }
                return;
            }
            if (moveA && !session.hold(first, 2, 0) || moveB && !session.hold(second, 2, 0)) {
                retract();
                return;
            }
            if (moveA && drive(first, b, moveB)) return;
            if (moveB) drive(second, a, moveA);
        }

        boolean drive(Mob body, Vec3 target, boolean split) {
            Vec3 delta = target.subtract(body.getBoundingBox().getCenter());
            if (split) delta = delta.multiply(1, 0, 1);
            double speed = speed(delta.length(), split, body.isInWater());
            facePull(body, target, age == 6);
            var contact = session.drive(body, body.position().add(delta), speed, 0, 0);
            if (!contact.wall() && contact.other() == null) return false;
            double power = charged ? 1.65 : 1.25;
            hit(body, power, 20);
            if (contact.other() != null) hit(contact.other(), power, 20);
            suspended =
                    contact.wall()
                            && second == null
                            && target.y >= body.getBoundingBox().maxY - .1
                            && target.subtract(body.position()).horizontalDistance() < .5;
            crashed = true;
            release();
            if (!suspended) {
                BodyPose.prone(body, 8);
                if (contact.other() instanceof Mob other && (other == first || other == second))
                    BodyPose.prone(other, 8);
            }
            owner.level()
                    .playSound(
                            null,
                            body.blockPosition(),
                            SoundEvents.ANVIL_LAND,
                            SoundSource.PLAYERS,
                            .7f,
                            .7f);
            if (recall) retract();
            return true;
        }
    }
}
