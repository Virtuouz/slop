package io.github.virtuouz.slop.combat.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Sample both bent arms in the item layer. The line and its single head share one world pass. */
public final class DartLine {
    private DartLine() {}

    private record Hands(Vec3 reserve, Vec3 guide) {}

    public record Picture(Vec3 palm, Vec3 start, Vec3 end, Vec3 ring, Vec3 tip) {}

    private static final Map<Player, Hands> hands = new WeakHashMap<>();
    private static final Map<Player, Picture> pictures = new WeakHashMap<>();
    private static final Map<Player, Flight> flights = new WeakHashMap<>();

    public static boolean equipped(Player p) {
        return BuiltInRegistries.ITEM
                .getKey(p.getMainHandItem().getItem())
                .toString()
                .equals("slop_weapons:rope_dart");
    }

    public static Picture sample(Player p) {
        return pictures.get(p);
    }

    public static void capture(Player p, PlayerModel<?> model, PoseStack stack) {
        var right = palm(model.rightArm, -1, stack);
        var left = palm(model.leftArm, 1, stack);
        hands.put(
                p,
                p.getMainArm() == HumanoidArm.RIGHT
                        ? new Hands(left, right)
                        : new Hands(right, left));
    }

    private static Vec3 palm(ModelPart arm, int x, PoseStack stack) {
        stack.pushPose();
        arm.translateAndRotate(stack);
        var point = Bending.of(arm).move(new Vector3f(x, 9, 0)).div(16);
        stack.last().pose().transformPosition(point);
        stack.popPose();
        return Minecraft.getInstance()
                .gameRenderer
                .getMainCamera()
                .getPosition()
                .add(new Vec3(point));
    }

    private static final Map<String, Vec3> bites = new java.util.HashMap<>();

    public static boolean victim(
            net.minecraft.world.entity.LivingEntity mob,
            net.minecraft.client.model.HumanoidModel<?> model,
            PoseStack stack,
            float partial) {
        if (!(mob instanceof net.minecraft.world.entity.Mob)) return false;
        var shift = io.github.virtuouz.slop.combat.impl.weapon.BodyPose.sample(mob, partial);
        if (shift.y >= 0) return false;
        String key = "dart_bite/" + mob.getId();
        for (var player : mob.level().players()) {
            for (var cable : Cables.view(player)) {
                if (!cable.start().socket().equals(key)) continue;
                float load = (float) Math.clamp(-shift.y / 65, 0, 1);
                model.leftLeg.xRot *= 1 - load;
                model.rightLeg.xRot *= 1 - load;
                model.leftArm.xRot *= 1 - load;
                model.rightArm.xRot *= 1 - load;
                stack.pushPose();
                model.body.translateAndRotate(stack);
                var at = Bending.of(model.body).move(new Vector3f(0, 4, 0)).div(16);
                stack.last().pose().transformPosition(at);
                stack.popPose();
                bites.put(
                        key,
                        Minecraft.getInstance()
                                .gameRenderer
                                .getMainCamera()
                                .getPosition()
                                .add(new Vec3(at)));
                return true;
            }
        }
        return false;
    }

    static void finish() {
        bites.clear();
    }

    private static final class Flight {
        private Vec3 pin, previous, pickup;
        private double phase;

        Vec3 enter(Vec3 palm, Vec3 target, double tick, double weight) {
            if (previous == null || tick < phase - 1) pickup = previous;
            phase = tick;
            var guard = new Vec3(0, -.45, 0);
            double u = Math.clamp(tick / 3, 0, 1);
            var start = pickup == null ? guard : pickup;
            previous = start.lerp(guard.lerp(target, weight), u * u * (3 - 2 * u));
            return palm.add(previous);
        }

        private record Knot(double time, Vec3 point) {}

        private final java.util.ArrayDeque<Knot> path = new java.util.ArrayDeque<>();
        private double origin;
        private long latest;
        private double last;
        private double biteTime = Double.NaN;
        private Vec3 departing;
        private Vec3 tangent;
        private long first;
        private boolean returning;

        Vec3 point(Player p, float partial, Vec3 palm, Vec3 rest, boolean cast) {
            double now = p.tickCount + partial;
            for (var e : Cables.view(p)) {
                long age = p.level().getGameTime() - e.tick();
                var socket = e.start().socket();
                if (e.slot() != 0
                        || age > 3
                        || !(socket.equals("muzzle") || socket.startsWith("dart_bite/"))) continue;
                // Partial ticks wrap locally. A packet arriving at .66 must not make
                // the head run back to its previous position at the next integer.
                if (pin == null || returning || e.tick() - latest > 3) {
                    biteTime = Double.NaN;
                    first = e.tick();
                    latest = first - 1;
                    origin = now;
                    path.clear();
                    path.add(new Knot(now, rest.add(rest.subtract(palm).normalize().scale(.42))));
                    returning = false;
                }
                if (e.tick() > latest) {
                    latest = e.tick();
                    path.add(new Knot(origin + (latest - first) + 1, e.point()));
                }
                last = now;
                var left = path.getFirst();
                while (path.size() > 1) {
                    path.removeFirst();
                    if (path.getFirst().time() > now) {
                        path.addFirst(left);
                        break;
                    }
                    left = path.getFirst();
                }
                Vec3 head = left.point();
                if (path.size() > 1) {
                    var points = path.iterator();
                    points.next();
                    var right = points.next();
                    head =
                            head.lerp(
                                    right.point(),
                                    Math.clamp(
                                            (now - left.time()) / (right.time() - left.time()),
                                            0,
                                            1));
                }
                // Use the rendered chest, including the reel and client entity interpolation.
                var bite = bites.get(socket);
                if (bite != null) {
                    if (Double.isNaN(biteTime)) biteTime = now;
                    // Complete the last fraction of the incoming segment before loading the chest.
                    head = head.lerp(bite, Math.clamp((now - biteTime + .25) / .85, 0, 1));
                }
                // The contact is at the point of the iron. Stop the ring one shaft short.
                var axis = head.subtract(palm);
                pin = head.subtract(axis.normalize().scale(Math.min(.42, axis.length() * .55)));
                return pin;
            }
            if (pin == null) return rest;
            // Once a live bite replaces a baked cast, never resume that outgoing trajectory.
            if (!returning) {
                departing = pin.subtract(palm);
                var normal = departing.normalize();
                // Swing round the palm rather than passing straight through it.
                tangent = new Vec3(0, -1, 0).add(normal.scale(normal.y)).normalize();
                if (tangent.lengthSqr() < .5) tangent = new Vec3(1, 0, 0);
                returning = true;
            }
            double u = Math.clamp((now - last) / 5, 0, 1);
            double amount = u * u * (3 - 2 * u);
            var normal = departing.normalize();
            double turn = Math.acos(Math.clamp(-normal.y, -1, 1)) * amount * amount;
            var dir = normal.scale(Math.cos(turn)).add(tangent.scale(Math.sin(turn)));
            var position = palm.add(dir.scale(departing.length() * (1 - amount) + .45 * amount));
            if (u >= 1 && !cast) {
                pin = null;
                position = rest;
            }
            return position;
        }
    }

    private static Vec3 span(
            io.github.virtuouz.slop.combat.impl.move.Run run, Stand body, double tick) {
        var ring = run.track("chain_end").at(tick).place();
        var guide = run.track("chain_guide").at(tick).place();
        if (run.ask().mirrored()) {
            ring.x = -ring.x;
            guide.x = -guide.x;
        }
        double tilt = run.part().tilt(), shoulders = run.plan().graph().shoulders();
        return body.world(ring, tilt, shoulders).subtract(body.world(guide, tilt, shoulders));
    }

    // A straight chord interpolates poorly at the tightest part of the wrist circle.
    // Use the quadratic spline of the three quarter-tick directions there, preserving
    // payout exactly. Keep the original impact and flight samples at extended reach.
    private static Vec3 circle(
            io.github.virtuouz.slop.combat.impl.move.Run run, Stand body, double tick) {
        var delta = span(run, body, tick);
        double length = delta.length();
        if (length >= 1 || length < 1e-5) return delta;
        var a = span(run, body, Math.max(0, tick - .25)).normalize();
        var b = span(run, body, tick + .25).normalize();
        var unit = delta.normalize();
        var arc = a.add(b).add(unit.scale(2)).normalize();
        return unit.lerp(arc, Math.clamp((1 - length) / .45, 0, 1)).normalize().scale(length);
    }

    static boolean draw(WorldRenderContext ctx, Player p, float partial) {
        pictures.remove(p);
        var h = hands.remove(p);
        if (!equipped(p)) {
            flights.remove(p);
            return false;
        }
        if (h == null) return true;
        var origin = ctx.camera().getPosition();
        var a = h.guide();
        var rest = a.add(0, -.45, 0);
        var flight = flights.computeIfAbsent(p, k -> new Flight());
        var pose = MovePoses.rendered(p);
        boolean cast = false;
        if (pose != null
                && pose.run().track("chain_end") != null
                && pose.run().track("chain_guide") != null) {
            // A server visit can disappear before its last pictures. Use the run retained
            // by the pose, even while the next link is waiting for confirmation.
            var run = pose.run();
            var body =
                    new Stand(
                            p.getPosition(partial), p.getViewYRot(partial), p.getViewXRot(partial));
            // A restarted main can replace a missed cut before the old body fades.
            // Give its socket the same pickup time even if pose weight is still one.
            // The recovery picture may show keys belonging to the next visit.
            // Its open window is not confirmed yet. Sample only the current node's
            // time domain so a late confirmation cannot replay that span backwards.
            double start = run.part().from();
            double phase = start + run.tick(run.time(MovePoses.drawnTick(p) - start));
            rest = flight.enter(a, circle(run, body, phase), phase, pose.weight());
            cast =
                    switch (run.node()) {
                        case "pull", "ledge", "stab", "vault", "behind" -> true;
                        default -> false;
                    };
        } else flight.previous = null;
        var end = flight.point(p, partial, a, rest, cast);
        flight.previous = end.subtract(a);
        var dir = flight.previous.normalize();
        if (dir.lengthSqr() < .5) dir = new Vec3(0, -1, 0);
        var u =
                dir.cross(Math.abs(dir.y) < .95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                        .normalize();
        var v = dir.cross(u);
        var out = ctx.consumers().getBuffer(RenderType.lines());
        var matrix = ctx.matrixStack().last();
        var start = a.subtract(origin);
        var finish = end.subtract(origin);
        Chains.line(out, matrix, h.reserve().subtract(origin), start, 0xff593625);
        for (int i = 0; i < 32; i++) {
            double t = i * Math.PI / 8, next = t + Math.PI / 8;
            var centre = h.reserve().subtract(origin).add(0, -.08, i / 16 * .04);
            Chains.line(
                    out,
                    matrix,
                    centre.add(.105 * Math.cos(t), .17 * Math.sin(t), 0),
                    centre.add(.105 * Math.cos(next), .17 * Math.sin(next), 0),
                    0xff744831);
        }
        Chains.line(out, matrix, start, finish, 0xff472a1e);
        var ring = finish;
        var tip = ring.add(dir.scale(.42));
        for (int i = 0; i < 8; i++) {
            var radial = u.scale(Math.cos(i * Math.PI / 4)).add(v.scale(Math.sin(i * Math.PI / 4)));
            var offset = radial.scale(.012);
            Chains.line(
                    out,
                    matrix,
                    start.add(offset),
                    finish.add(offset),
                    i < 4 ? 0xffa07648 : 0xff573726);
            var base = ring.add(dir.scale(.09)).add(radial.scale(.042));
            Chains.line(out, matrix, ring, base, 0xffcc4322);
            Chains.line(out, matrix, base, tip, i < 4 ? 0xffe0e5eb : 0xff697587);
        }
        pictures.put(
                p,
                new Picture(
                        a,
                        origin.add(start),
                        origin.add(finish),
                        origin.add(ring),
                        origin.add(tip)));
        return true;
    }
}
