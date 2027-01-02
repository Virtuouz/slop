package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draw the solved limbs in player space. The server owns root motion. */
public final class StanceRenderer {
    private static final Map<LivingEntity, Playback> players = new WeakHashMap<>();

    private static final class Playback {
        final Footwork stride = new Footwork();
        float previousCrouch, crouch;
        float grip, previousGrip;
        Guard row;
        double entry, lastAction = -100;
        DartMotion.Pose retained;
        DartFrame last;
        DartMotion.Pose pose, source;
        double began, origin, lastClock, rideUntil;
        boolean landing, manual;
        double stabUntil;
        DartMotion.Pose watch, slow;
        double pullStart;
        double gather = Double.NaN;
        Vec3 remoteLanding;
        double landed;
        double holdUntil;
        DartFrame.Route route;
        DartFrame recovery;
        double catchTime, linkLead;
        Vec3 root, velocity = Vec3.ZERO;
        double cursor, sampled;
        DartMotion.Pose intermediate;
        double launch;
        DartFrame interval;
        float flight;

        // Teleport acknowledgements replace both vanilla positions during a pull.
        // Follow that step function with a critically damped visual root only.
        Vec3 follow(Vec3 goal, double clock, DartFrame frame, boolean local) {
            boolean attached = frame != null && frame.blow() == DartFrame.HOOK;
            double dt = Math.max(0, clock - lastClock);
            lastClock = clock;
            // The teleport and the ride packet can land on opposite sides of a
            // render call. Hold a discontinuity briefly until its route is known.
            if (!local || attached || !DartView.requested(Minecraft.getInstance().player))
                holdUntil = 0;
            else if (root != null && clock >= rideUntil && root.distanceTo(goal) > .45) {
                if (holdUntil == 0) holdUntil = clock + 1;
                if (clock < holdUntil) return root;
            }
            if (attached) {
                if (clock >= rideUntil || frame.age() == 1 && clock - pullStart > 2) {
                    pullStart = clock - frame.age() + 1;
                    if (frame.route() != null && frame.age() == 1) {
                        root = frame.route().start();
                        velocity = Vec3.ZERO;
                    }
                }
                rideUntil = clock + (local ? 6 : 11);
            }
            if (attached && frame.route() != null) {
                route = frame.route();
                remoteLanding = null;
                double t = clock - pullStart;
                // Smooth the change of speed around the front of the target.
                Vec3 wanted = Vec3.ZERO;
                boolean through = frame.time() > 21;
                for (int i = -4; i <= 4; i++)
                    wanted = wanted.add(route.at(t + i * .25, through).scale(1. / 9));
                if (root == null || dt > 2) root = goal;
                goal = wanted;
            } else {
                // A remote player's vanilla interpolation can still be several
                // teleports behind the last received ride interval.
                if (!local && !attached && route != null) {
                    remoteLanding = root;
                    landed = clock;
                }
                route = null;
                if (!local && !attached && remoteLanding != null) {
                    double t = Math.clamp((clock - landed - 3) / 4, 0, 1);
                    goal = remoteLanding.lerp(goal, t * t * (3 - 2 * t));
                }
            }
            if (root == null || clock >= rideUntil || dt > 2 || root.distanceTo(goal) > 5) {
                velocity = Vec3.ZERO;
                return root = goal;
            }
            // Let the spring catch up as the rider approaches the landing.
            double rate = route == null ? 1.5 : 2.5;
            var offset = root.subtract(goal);
            var drive = velocity.add(offset.scale(rate));
            double decay = Math.exp(-rate * dt);
            velocity = velocity.subtract(drive.scale(rate * dt)).scale(decay);
            var residual = offset.add(drive.scale(dt)).scale(decay);
            if (local && !attached && residual.length() > .48)
                residual = residual.normalize().scale(.48);
            return root = goal.add(residual);
        }

        DartMotion.Pose sample(
                AbstractClientPlayer player, DartFrame f, double clock, float partial) {
            boolean still = f.blow() == 0;
            boolean hook = f.blow() == DartFrame.HOOK;
            boolean changed = last == null || last.clip() != f.clip() || last.blow() != f.blow();
            if (changed) {
                boolean linked =
                        !still
                                && !hook
                                && last != null
                                && f.clip() == last.clip()
                                && (last.blow() > 0 && last.blow() + 1 == f.blow()
                                        || last.blow() == 0
                                                && clock - began < 2
                                                && recovery != null
                                                && recovery.blow() + 1 == f.blow()
                                                && recovery.clip() == f.clip());
                // Follow the sample clock through the catch, even when the idle packet
                // arrives between exposures or one render repeats a partial tick.
                catchTime = cursor + Math.max(0, clock - sampled);
                recovery = last;
                landing = last != null && last.blow() == DartFrame.HOOK;
                if (landing && last.clip() == DartMotion.STAB && last.time() >= 26)
                    stabUntil = clock + 6;
                if (!still) manual = f.clip() == DartMotion.IN && clock < stabUntil;
                source = pose;
                gather = Double.NaN;
                began = clock;
                // One continuous take across the whole chain, including the catch.
                if (linked) source = null;
                if (!still && !hook && f.clip() == DartMotion.SHORT) {
                    // A queued blow can follow a one-tick idle packet. Consume
                    // this extra time before contact, never over the next cuts.
                    linkLead = linked ? Math.clamp(Math.floor(clock) - origin - f.time(), 0, 1) : 0;
                    origin = Math.floor(clock) - f.time();
                } else if (!linked && !still && !hook)
                    origin =
                            Math.floor(clock) - Math.max(0, f.age() - 1) - f.clip().start(f.blow());
            }
            double age = clock - began;

            double time;
            if (still) time = f.extended() ? age % (20. / 3) : 3 - 3 * Math.cos(age * Math.PI / 18);
            else if (hook) {
                double end = Math.abs(f.time());
                double rate =
                        f.clip() == DartMotion.STAB && end > 21
                                ? 1.5
                                : Math.max(.5, Math.min(2.2, (end - 8) / Math.max(1, f.age())));

                time =
                        changed
                                ? end - rate * (1 - partial)
                                : Math.min(
                                        end, Math.max(cursor, cursor + rate * (clock - sampled)));
                if (f.route() != null) {
                    double ageNow = clock - pullStart;
                    int ticks = f.route().ticks();
                    time = 8 + 13 * Math.min(1, ageNow / ticks) + 1.5 * Math.max(0, ageNow - ticks);
                }
            } else {
                time = clock - origin;
                if (f.clip() == DartMotion.SHORT) {
                    int start = f.clip().start(f.blow()) + 1;
                    double interval = DartMotion.CONTACT[f.blow() - 1] - start;
                    time += linkLead * (1 - Footwork.ease((time - start) / interval));
                }
                // While waiting for confirmation of a hook, settle into the catch
                // instead of winding up a fresh throw. No movement or hit prediction.
                if (f.clip() == DartMotion.LONG) {
                    if (Double.isNaN(gather) && DartView.requested(player))
                        gather = Math.max(f.clip().start(f.blow()) + 4, time);
                    if (time > gather) {
                        double u = Math.min(2, time - gather);
                        double held = gather + u - u * u / 4;
                        double release = Math.clamp((time - gather - 4) / 4, 0, 1);
                        time = held + (time - held) * release * release * (3 - 2 * release);
                    }
                }
            }
            double dt = Math.max(0, clock - sampled);
            sampled = clock;
            cursor = time;
            // Age zero only announces a shot. Start playback on the first actual
            // interval and finish the preceding interval if the next arrives early.
            interval = f;
            if (changed || last.age() == 0) launch = clock - Math.max(0, f.age() - 1);
            double elapsed = clock - launch;
            if (!hook && !still && f.clip() != DartMotion.SHORT && f.age() > 0 && f.age() <= 8) {
                int step = Math.clamp((int) elapsed + 1, 1, 8);
                interval = DartView.interval(f, step);
                // Bridge only late packets. Use the server's heading, check walls and
                // stop at full extension. A received interval always takes precedence.
                for (int k = interval.age(); k < step && k + 2 >= step; k++) {
                    var old = interval.to();
                    var delta = old.subtract(interval.from());
                    var hand = DartShot.hand(player);
                    var next =
                            k < 3 && delta.length() >= 2.666
                                    ? old.add(delta)
                                    : old.lerp(hand, 1. / (8 - k));
                    next = DartShot.clip(player, hand, DartShot.clip(player, old, next));
                    interval =
                            new DartFrame(
                                    f.actor(),
                                    f.extended(),
                                    f.blow(),
                                    old,
                                    next,
                                    f.clip(),
                                    f.time(),
                                    k + 1);
                }
            }
            flight = (float) Math.clamp(elapsed - interval.age() + 1, 0, 1);
            var dest = f.clip().at(time);
            if (manual && !still) {
                // Match the authoritative swept cut throughout its contact tick.
                double u = Math.clamp(Math.max(14 - time, time - 15) / 3, 0, 1);
                var steps = DartMotion.MANUAL.at(DartMotion.manualTime(time));
                if (u >= 1) dest = steps;
                else {
                    var cut = dest.mix(steps, u * u * (3 - 2 * u));
                    var points = cut.points().clone();
                    for (int j : new int[] {0, 7, 8, 9, 10, 14, 15, 16, 17})
                        points[j] = steps.points()[j];
                    var q = cut.rotations().clone();
                    for (int j = 2; j < q.length; j++) q[j] = steps.rotations()[j];
                    dest = new DartMotion.Pose(points, q);
                }
            }
            if (still && f.extended() && time < 2) {
                double u = time / 2;
                dest = f.clip().at(time + 20. / 3).mix(dest, u * u * (3 - 2 * u));
            }
            if (still) {
                var guard = f.clip().at(0);
                var a = dest.points().clone();
                for (int arm : new int[] {4, 11}) {
                    var delta = guard.points()[arm].subtract(a[arm]);
                    for (int j = arm; j < arm + 3; j++) a[j] = a[j].add(delta);
                    for (int j = 19; j <= 42; j++) {
                        double t = Math.min(1, (j - 19) / 5.);
                        a[j] = a[j].add(delta.scale(arm == 4 ? t : 1 - t));
                    }
                    if (arm == 4) a[18] = a[18].add(delta);
                }
                for (int i : new int[] {0, 1, 2, 3, 7, 8, 9, 10, 14, 15, 16, 17})
                    a[i] = guard.points()[i];
                var q = guard.rotations().clone();
                q[0] =
                        new Quaternionf()
                                .rotationX((float) Math.toRadians(player.getViewXRot(partial)));
                dest = new DartMotion.Pose(a, q);
            }
            if (f.time() < 0) dest = dest.mirror();
            if (still && !manual && !landing && recovery != null && age < 5) {
                // Use the catch and follow-through between presses.
                var follow = recovery.clip().at(catchTime + age);
                dest = follow.mix(dest, Math.max(0, (age - 2) / 3));
            }
            if (still && manual && age < 6) {
                double u = Math.clamp(age / 5, 0, 1);
                dest =
                        DartMotion.MANUAL
                                .at(DartMotion.manualTime(catchTime + age))
                                .mix(dest, u * u * (3 - 2 * u));
            }
            if (still && landing) {
                var clip = recovery.clip();
                if (clip == DartMotion.STAB) {
                    if (age < 4) dest = clip.at(28).mix(dest, Math.max(0, (age - 1) / 3));
                } else if (age < 9) {
                    // Keep the brake, tuck or planted reel particular to this
                    // arrival. Ledge's server clock stops at the release.
                    double t = clip == DartMotion.LEDGE ? 27 : Math.abs(recovery.time());
                    var brake = clip.at(t + age * (clip == DartMotion.LEDGE ? 1.8 : 1));
                    if (recovery.time() < 0) brake = brake.mirror();
                    double u = Math.clamp((age - 4) / 5, 0, 1);
                    dest = brake.mix(dest, u * u * (3 - 2 * u));
                }
            }
            if (still && !landing && recovery != null && recovery.blow() > 0) source = null;
            double blend =
                    Math.min(1, age / (still || hook || f.clip() == DartMotion.LONG ? 4 : 3));
            blend = blend * blend * (3 - 2 * blend);
            var candidate = source == null || blend >= 1 ? dest : source.mix(dest, blend);
            // A pull compresses a longer drawn take. Filter rotations across its rate changes.
            if (pose != null && (hook || landing && still && age < 9)) {
                double alpha = 1 - Math.exp(-dt * (hook ? 1.42 : 1.45));
                intermediate = (intermediate == null ? pose : intermediate).mix(candidate, alpha);
                pose = pose.mix(intermediate, alpha);
                if (!hook && age > 6) pose = pose.mix(candidate, Math.min(1, (age - 6) / 3));
            } else {
                intermediate = null;
                pose = candidate;
            }
            last = f;
            // A tracker learns about the ride during the catch. Carry both arms
            // through that turn, without filtering the authoritative dart tip.
            if (f.clip() == DartMotion.LONG || hook || watch != null && age < 3) {
                double alpha = 1 - Math.exp(-dt * 2.15);
                slow = slow == null || dt > 2 ? pose : slow.mix(pose, alpha);
                watch = watch == null || dt > 2 ? pose : watch.mix(slow, alpha);
                if (f.clip() != DartMotion.LONG && !hook)
                    return watch.mix(pose, Math.min(1, age / 3));
                return watch;
            }
            watch = slow = null;
            return pose;
        }
    }

    private static ModelPart.Cube box(int u, int v, int width, int height, int depth) {
        return cube(u, v, width, height, depth, 0, 64, false);
    }

    private static ModelPart.Cube cube(
            int u,
            int v,
            int width,
            int height,
            int depth,
            float pad,
            int textureHeight,
            boolean mirror) {
        return new ModelPart.Cube(
                u,
                v,
                -width / 2f,
                0,
                -depth / 2f,
                width,
                height,
                depth,
                pad,
                pad,
                pad,
                mirror,
                64,
                textureHeight,
                EnumSet.allOf(Direction.class));
    }

    // Segment UVs continue down the original sleeve and trouser strips.
    private record Pair(
            ModelPart.Cube upper,
            ModelPart.Cube lower,
            int u,
            int v,
            float pad,
            int size,
            boolean mirror) {
        Pair(int u, int v, int width, float pad, int size, boolean mirror) {
            this(
                    cube(u, v, width, 6, 4, pad, size, mirror),
                    cube(u, v + 6, width, 6, 4, pad, size, mirror),
                    u,
                    v,
                    pad,
                    size,
                    mirror);
        }

        void draw(Skin skin, Vec3[] a, int i) {
            skin.limb(upper, a[i], a[i + 1]);
            skin.limb(lower, a[i + 1], a[i + 2]);
        }

        void leg(Skin skin, Vec3[] a, int i, Quaternionf boot) {
            LegSkin.draw(
                    skin.stack,
                    skin.out,
                    skin.light,
                    skin.color,
                    a,
                    i,
                    boot,
                    u,
                    v,
                    pad,
                    size,
                    mirror);
        }
    }

    private static final ModelPart.Cube HEAD = box(0, 0, 8, 8, 8),
            TORSO = box(16, 16, 8, 12, 4),
            HAT = cube(32, 0, 8, 8, 8, .5f, 64, false),
            JACKET = cube(16, 32, 8, 12, 4, .25f, 64, false),
            HELMET = cube(0, 0, 8, 8, 8, 1, 32, false),
            CHEST = cube(16, 16, 8, 12, 4, 1, 32, false),
            WAIST = cube(16, 16, 8, 12, 4, .5f, 32, false),
            CAPE = cube(0, 0, 10, 16, 1, 0, 32, false);
    private static final Pair[] ARM = new Pair[4],
            SLEEVE = new Pair[4],
            LEG = new Pair[2],
            PANTS = new Pair[2],
            PLATE = new Pair[2],
            GREAVE = new Pair[2],
            SHOE = new Pair[2];

    static {
        for (int k = 0; k < 2; k++) {
            boolean left = k == 1;
            LEG[k] = new Pair(left ? 16 : 0, left ? 48 : 16, 4, 0, 64, false);
            PANTS[k] = new Pair(0, left ? 48 : 32, 4, .25f, 64, false);
            PLATE[k] = new Pair(40, 16, 4, 1, 32, left);
            GREAVE[k] = new Pair(0, 16, 4, .5f, 32, left);
            SHOE[k] = new Pair(0, 16, 4, 1, 32, left);
            for (int slim = 0; slim <= 1; slim++) {
                ARM[k + 2 * slim] =
                        new Pair(left ? 32 : 40, left ? 48 : 16, 4 - slim, 0, 64, false);
                SLEEVE[k + 2 * slim] =
                        new Pair(left ? 48 : 40, left ? 48 : 32, 4 - slim, .25f, 64, false);
            }
        }
    }

    private record Skin(PoseStack stack, VertexConsumer out, int light, int color) {
        void part(ModelPart.Cube cube, Vec3 a, Quaternionf q, float length) {
            stack.pushPose();
            stack.translate(a.x, a.y, a.z);
            stack.mulPose(q);
            stack.scale(1, -length, -1);
            cube.compile(stack.last(), out, light, OverlayTexture.NO_OVERLAY, color);
            stack.popPose();
        }

        void limb(ModelPart.Cube cube, Vec3 a, Vec3 b) {
            segment(cube, a, b, .056);
        }

        void segment(ModelPart.Cube cube, Vec3 a, Vec3 b, double overlap) {
            var axis = b.subtract(a);
            part(
                    cube,
                    a,
                    new Quaternionf()
                            .rotationTo(0, -1, 0, (float) axis.x, (float) axis.y, (float) axis.z),
                    (float) (axis.length() + overlap) * 16 / 6);
        }
    }

    private static PoseStack.Pose pivot(
            PoseStack stack,
            Vec3 point,
            Quaternionf rotation,
            double scale,
            double x,
            double y,
            double z) {
        stack.pushPose();
        stack.translate(point.x, point.y, point.z);
        stack.mulPose(rotation);
        stack.scale(1, (float) -scale, -1);
        stack.translate(x / 16, y / 16, z / 16);
        var result = stack.last().copy();
        stack.popPose();
        return result;
    }

    /** Shell meshes use five bend levels and the vanilla shoulder pivot. */
    private static PoseStack.Pose[] bends(PoseStack stack, Vec3[] points, int i) {
        var upper = points[i + 1].subtract(points[i]);
        var lower = points[i + 2].subtract(points[i + 1]);
        var a =
                new Quaternionf()
                        .rotationTo(0, -1, 0, (float) upper.x, (float) upper.y, (float) upper.z);
        var b =
                new Quaternionf()
                        .rotationTo(0, -1, 0, (float) lower.x, (float) lower.y, (float) lower.z);
        var levels = new PoseStack.Pose[5];
        boolean arm = i == 4 || i == 11;
        for (int j = 0; j < 5; j++) {
            float t = j / 4f;
            double length = upper.length() * (1 - t) + lower.length() * t;
            levels[j] =
                    pivot(
                            stack,
                            points[i + 1],
                            new Quaternionf(a).slerp(b, t),
                            length * 16 / 6,
                            arm ? (i == 4 ? 1 : -1) : 0,
                            arm ? -4 : -6,
                            0);
        }
        return levels;
    }

    private static void armorPart(
            EquipmentSlot slot, Skin metal, Vec3 crown, Vec3[] a, Quaternionf[] q, float height) {
        if (slot == EquipmentSlot.HEAD) metal.part(HELMET, crown, q[0], 1);
        if (slot == EquipmentSlot.CHEST) metal.part(CHEST, a[1], q[1], height);
        if (slot == EquipmentSlot.LEGS) metal.part(WAIST, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            if (slot == EquipmentSlot.CHEST) PLATE[k].draw(metal, a, arm);
            if (slot == EquipmentSlot.LEGS) GREAVE[k].leg(metal, a, arm + 3, q[k + 3]);
            if (slot == EquipmentSlot.FEET) SHOE[k].leg(metal, a, arm + 3, q[k + 3]);
        }
    }

    static Vec3 camera(AbstractClientPlayer p, float partial) {
        var goal = p.getPosition(partial);
        if (!DartView.is(p.getMainHandItem())) return goal;
        var frame = DartView.of(p);
        return players.computeIfAbsent(p, k -> new Playback())
                .follow(goal, p.tickCount + (double) partial, frame, true);
    }

    private static Guard guard(AbstractClientPlayer p) {
        var item = p.getMainHandItem();
        if (DartView.is(item)) {
            var f = DartView.of(p);
            return f != null && f.extended() ? Guard.LONG : Guard.DART;
        }
        if (item.is(net.minecraft.world.item.Items.MACE)
                && p.getOffhandItem().isEmpty()
                && Movesets.of(p.registryAccess(), item)
                        .filter(m -> m.id().toString().equals("sketch:cut"))
                        .isPresent()) return Guard.HAMMER;
        if (item.is(net.minecraft.world.item.Items.NETHERITE_HOE)
                && p.getOffhandItem().isEmpty()
                && Movesets.of(p.registryAccess(), item)
                        .filter(m -> m.id().toString().equals("sketch:scythe"))
                        .isPresent()) return Guard.SCYTHE;
        if (!DartTrial.WIDE || item.isEmpty()) return null;
        return switch (net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(item.getItem())
                .toString()) {
            case "minecraft:iron_sword", "slop_weapons:sword" ->
                    p.getOffhandItem().is(net.minecraft.world.item.Items.SHIELD)
                            ? Guard.KNIGHT
                            : Guard.SWORD;
            case "minecraft:golden_sword", "slop_weapons:dagger" -> Guard.DAGGER;
            case "minecraft:blaze_rod", "slop_magic:staff" -> Guard.STAFF;
            case "minecraft:iron_axe", "slop_weapons:hammer", "slop_weapons:great_hammer" ->
                    Guard.HAMMER;
            case "minecraft:iron_hoe", "slop_weapons:scythe" -> Guard.SCYTHE;
            default -> null;
        };
    }

    // The combat solver works in player pixels, with +Y down and +Z behind.
    private static Vector3f point(Vec3 v) {
        return v.toVector3f().mul(1, -1, -1).mul(16 / .9375f).add(0, 24.016f, 0);
    }

    private static Quaternionf model(Quaternionf q) {
        return new Quaternionf(q.x, -q.y, -q.z, q.w);
    }

    private static Vector3f pole(Vec3[] points, int joint) {
        return point(points[joint])
                .sub(point(points[joint - 1]).lerp(point(points[joint + 1]), .5f))
                .normalize();
    }

    static Stance trialGuard(Player p, float partial) {
        var state = players.get(p);
        if (state == null
                || !(state.row == Guard.HAMMER
                                && p.getMainHandItem().is(net.minecraft.world.item.Items.MACE)
                        || state.row == Guard.SCYTHE
                                && p.getMainHandItem()
                                        .is(net.minecraft.world.item.Items.NETHERITE_HOE))
                || p.isPassenger()
                || p.isSwimming()
                || p.isFallFlying()) return null;
        float yaw = (float) -Math.toRadians(p.getViewYRot(partial));
        var pose =
                state.stride.draw(
                        p.getPosition(partial),
                        yaw,
                        (float) Math.toRadians(p.getViewXRot(partial)),
                        partial,
                        false,
                        p.tickCount + (double) partial,
                        null,
                        0);
        var a = pose.points();
        var q = pose.rotations();
        var blade = point(a[6]).sub(point(a[13])).normalize();
        float grip =
                state.row == Guard.SCYTHE
                        ? state.previousGrip + partial * (state.grip - state.previousGrip)
                        : 0;
        var main = point(a[6]).fma(2 * grip, blade);
        var off = point(a[13]).fma(-1.5F * grip, blade);
        if (state.row == Guard.SCYTHE) {
            main.y -= 2 * grip;
            blade = new Vector3f(main).sub(off).normalize();
        }
        var weapon = Stance.turned(blade, new Vector3f(0, -1, 0));
        var guard =
                new Stance(
                        point(a[0]),
                        model(q[2]),
                        model(q[1]),
                        model(q[0]),
                        new Stance.Hand(main, pole(a, 5), weapon),
                        new Stance.Hand(off, pole(a, 12), weapon),
                        new Stance.Foot(point(a[10]), pole(a, 8)),
                        new Stance.Foot(point(a[17]), pole(a, 15)));
        // The renderer also lowers a crouching player by an eighth of a block.
        // Cancel that instant translation and lower the trunk over the pickup.
        float crouch = state.previousCrouch + partial * (state.crouch - state.previousCrouch);
        float pixel = .9375F / 16;
        return guard.sunk(.095F * crouch / pixel).moved(0, p.isCrouching() ? -.125F / pixel : 0, 0);
    }

    static void tick(Minecraft game) {
        if (game.level == null || game.isPaused()) return;
        for (var p : game.level.players()) {
            var row = guard(p);
            if (row == null) {
                players.remove(p);
                continue;
            }
            var state = players.computeIfAbsent(p, k -> new Playback());
            state.row = row;
            state.previousCrouch = state.crouch;
            state.crouch = Math.clamp(state.crouch + (p.isCrouching() ? .33F : -.33F), 0, 1);
            state.previousGrip = state.grip;
            float target =
                    row == Guard.SCYTHE
                                    && io.github.virtuouz.slop.combat.ScytheGrip.wide(
                                            p.getMainHandItem())
                            ? 1
                            : 0;
            state.grip += Math.clamp(target - state.grip, -.2F, .2F);
            var frame = DartView.of(p);
            if (frame != null && frame.blow() != 0) {
                if (p.tickCount - state.lastAction > 3)
                    state.entry =
                            p.tickCount
                                    - Math.max(
                                            0,
                                            frame.age()
                                                    - (frame.clip() == DartMotion.SHORT ? 0 : 1));
                state.lastAction = p.tickCount + 1;
                if (frame.blow() == DartFrame.HOOK) state.stride.release();
            }
            state.stride.tick(
                    row,
                    p.position(),
                    -Math.toRadians(p.getViewYRot(1)),
                    p.isCrouching(),
                    at -> {
                        if (!p.onGround() && p.getId() > 0) return p.getY();
                        var top = new Vec3(at.x, p.getY() + .615, at.z);
                        var hit =
                                p.level()
                                        .clip(
                                                new net.minecraft.world.level.ClipContext(
                                                        top,
                                                        top.add(0, -1.8, 0),
                                                        net.minecraft.world.level.ClipContext.Block
                                                                .COLLIDER,
                                                        net.minecraft.world.level.ClipContext.Fluid
                                                                .NONE,
                                                        p));
                        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                                ? p.getY()
                                : hit.getLocation().y;
                    },
                    p.onGround());
        }
    }

    private static void held(
            AbstractClientPlayer p,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            Vec3[] a,
            Guard row,
            boolean off) {
        var item = off ? p.getOffhandItem() : p.getMainHandItem();
        if (item.isEmpty()) return;
        stack.pushPose();
        var hand = a[(off ^ (row == Guard.STAFF)) ? 13 : 6];
        stack.translate(hand.x, hand.y, hand.z);
        if (item.is(net.minecraft.world.item.Items.SHIELD)) {
            stack.mulPose(new Quaternionf().rotationY((float) Math.PI));
            stack.scale(.75f, .75f, .75f);
        } else {
            var dir =
                    row == Guard.HAMMER || row == Guard.SCYTHE
                            ? a[13].subtract(a[6]).normalize()
                            : new Vec3(0, .85, .5);
            stack.mulPose(
                    new Quaternionf()
                            .rotationTo(1, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z));
            stack.mulPose(new Quaternionf().rotationAxis(1.45f, .70710677f, .70710677f, 0));
            stack.translate(.25, .25, 0);
            stack.scale(.78f, .78f, .78f);
        }
        Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                        item,
                        net.minecraft.world.item.ItemDisplayContext.NONE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        stack,
                        buffers,
                        p.level(),
                        0);
        stack.popPose();
    }

    public static boolean render(
            LivingEntity entity,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (!DartTrial.ENABLED
                || !(entity instanceof AbstractClientPlayer p)
                || p.isFallFlying()
                || p.isSwimming()
                || p.isPassenger()
                || p.isInvisible()
                || !p.isAlive()) return false;
        var playback = players.get(p);
        if (playback == null || playback.row == null) return false;
        boolean dart = DartView.is(p.getMainHandItem());
        if (p.getMainHandItem().is(net.minecraft.world.item.Items.MACE)
                || p.getMainHandItem().is(net.minecraft.world.item.Items.NETHERITE_HOE))
            return false;
        if (!dart && (p.swinging || p.isUsingItem())) return false;
        var f = dart ? DartView.of(p) : null;
        if (f == null) f = new DartFrame(p.getId(), false, 0, Vec3.ZERO, Vec3.ZERO);
        double clock = p.tickCount + (double) partial;
        var actual = p.getPosition(partial);
        var root =
                dart
                        ? playback.follow(actual, clock, f, p == Minecraft.getInstance().player)
                        : actual;
        var shift = root.subtract(actual);
        float yaw = (float) -Math.toRadians(p.getViewYRot(partial));
        double age = Math.max(0, clock - playback.lastAction);
        DartMotion.Pose action = null;
        if (dart && (f.blow() != 0 || age < 8)) {
            action = playback.sample(p, f, clock, partial);
            if (f.blow() != 0) playback.retained = action;
        } else {
            playback.interval = f;
            playback.last = f;
            playback.pose = playback.source = playback.slow = playback.watch = null;
        }
        double weight =
                dart
                        ? Footwork.ease((clock - playback.entry) / 6) * (1 - Footwork.ease(age / 8))
                        : 0;
        if (weight > 0
                && f.clip() == DartMotion.SHORT
                && (f.blow() > 0
                        || playback.recovery != null
                                && playback.recovery.clip() == DartMotion.SHORT
                                && age < 8)) {
            double sample = f.blow() > 0 ? playback.cursor : playback.catchTime + age;
            action = Guard.cut(sample, DartMotion.SHORT.at(sample));
        } else if (f.blow() == 0
                && age < 8
                && playback.retained != null
                && !playback.landing
                && !playback.manual) action = playback.retained;
        var pose =
                playback.stride.draw(
                        root,
                        yaw,
                        (float) Math.toRadians(p.getViewXRot(partial)),
                        partial,
                        p.isCrouching(),
                        clock,
                        action,
                        weight);
        var q = pose.rotations();
        var a = pose.points();
        stack.pushPose();
        stack.translate(shift.x, shift.y, shift.z);
        stack.mulPose(new Quaternionf().rotationY(yaw));
        var skin =
                new Skin(
                        stack,
                        buffers.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture())),
                        light,
                        -1);
        var crown = a[3].add(new Vec3(q[0].transform(0, .49f, 0, new org.joml.Vector3f())));
        float height = (float) a[1].distanceTo(a[0]) / .75f;
        skin.part(HEAD, crown, q[0], 1);
        skin.part(TORSO, a[1], q[1], height);
        if (p.isModelPartShown(PlayerModelPart.HAT)) skin.part(HAT, crown, q[0], 1);
        if (p.isModelPartShown(PlayerModelPart.JACKET)) skin.part(JACKET, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            int model = k + (p.getSkin().model() == PlayerSkin.Model.SLIM ? 2 : 0);
            ARM[model].draw(skin, a, arm);
            LEG[k].leg(skin, a, arm + 3, q[k + 3]);
            if (p.isModelPartShown(
                    k == 0 ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE))
                SLEEVE[model].draw(skin, a, arm);
            if (p.isModelPartShown(
                    k == 0 ? PlayerModelPart.RIGHT_PANTS_LEG : PlayerModelPart.LEFT_PANTS_LEG))
                PANTS[k].leg(skin, a, arm + 3, q[k + 3]);
        }
        boolean shell = false;
        for (var slot :
                new EquipmentSlot[] {
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                }) {
            var item = p.getItemBySlot(slot);
            if (!(item.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot)
                continue;
            if (armor instanceof io.github.virtuouz.slop.armor.impl.shell.ShellArmor) {
                shell = true;
                continue;
            }
            for (var layer : armor.getMaterial().value().layers()) {
                var type = RenderType.armorCutoutNoCull(layer.texture(slot == EquipmentSlot.LEGS));
                int tint =
                        layer.dyeable()
                                ? 0xff000000 | DyedItemColor.getOrDefault(item, 0xa06540)
                                : -1;
                var metal =
                        new Skin(
                                stack,
                                ItemRenderer.getArmorFoilBuffer(buffers, type, item.hasFoil()),
                                light,
                                tint);
                armorPart(slot, metal, crown, a, q, height);
            }
            var trim = item.get(DataComponents.TRIM);
            if (trim != null) {
                var atlas =
                        Minecraft.getInstance()
                                .getModelManager()
                                .getAtlas(Sheets.ARMOR_TRIMS_SHEET);
                var sprite =
                        atlas.getSprite(
                                slot == EquipmentSlot.LEGS
                                        ? trim.innerTexture(armor.getMaterial())
                                        : trim.outerTexture(armor.getMaterial()));
                var sheet = Sheets.armorTrimsSheet(trim.pattern().value().decal());
                armorPart(
                        slot,
                        new Skin(stack, sprite.wrap(buffers.getBuffer(sheet)), light, -1),
                        crown,
                        a,
                        q,
                        height);
            }
        }
        if (shell)
            io.github.virtuouz.slop.armor.client.shell.ShellRenderer.segmented(
                    p,
                    stack,
                    buffers,
                    light,
                    pivot(stack, a[3], q[0], 1, 0, 0, 0),
                    pivot(stack, a[1], q[1], height, 0, 0, 0),
                    pivot(stack, a[1], q[1], height, 0, 11, -2),
                    pivot(stack, a[1], q[1], height, 0, 11, 2),
                    bends(stack, a, 4),
                    bends(stack, a, 11),
                    bends(stack, a, 7),
                    bends(stack, a, 14));
        var cape = p.getSkin().capeTexture();
        if (cape != null
                && p.isModelPartShown(PlayerModelPart.CAPE)
                && !p.getItemBySlot(EquipmentSlot.CHEST)
                        .is(net.minecraft.world.item.Items.ELYTRA)) {
            var cloth =
                    new Skin(
                            stack,
                            buffers.getBuffer(RenderType.entityCutoutNoCull(cape)),
                            light,
                            -1);
            var neck = a[1].add(new Vec3(q[1].transform(0, 0, -.24f, new org.joml.Vector3f())));
            float trail =
                    (float)
                            Math.min(
                                    .85,
                                    .18
                                            + playback.velocity.length()
                                            + p.getDeltaMovement().horizontalDistance());
            cloth.part(CAPE, neck, new Quaternionf(q[1]).rotateX(trail), 1);
        }
        if (!dart) {
            held(p, stack, buffers, light, a, playback.row, false);
            held(p, stack, buffers, light, a, playback.row, true);
        }
        stack.popPose();
        if (dart) RopeTrial.track(p, a, yaw, partial, playback.interval, root, playback.flight);
        else if (Film.busy() && p == Minecraft.getInstance().player)
            Trace.dart(p, root, a, yaw, partial, f, a, a[6]);
        if (Film.sampleDart() && (DuelClient.MOTION || p == Minecraft.getInstance().player))
            Trace.gait(q[1], playback.stride, playback.manual, playback.cursor);
        return true;
    }
}
