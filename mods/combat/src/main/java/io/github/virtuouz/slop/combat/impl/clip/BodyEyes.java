package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A missing eye track borrows both arms, including the hand that lets go. */
public record BodyEyes(OwnHold main, OwnHold other) {
    public static BodyEyes sample(
            Clip clip,
            BladePath path,
            @Nullable Support support,
            double tick,
            boolean mirror,
            float length,
            float slope,
            float aspect) {
        var joints = Drawing.joints(clip, tick, mirror);
        int side = mirror ? -1 : 1;
        var shift = support == null ? new Vector3f() : Drawing.place(support, clip, tick, mirror);
        var main = hand(joints.main(), -side, shift, Graph.Side.MAIN, path, support, tick, mirror);
        var other = hand(joints.other(), side, shift, Graph.Side.OFF, path, support, tick, mirror);
        float slide = Drawing.slide(path.tracks().get("main_grip"), tick);
        return frame(main, other, side, slide, length, slope, aspect);
    }

    private static OwnHold hand(
            Limb limb,
            int aside,
            Vector3f shift,
            Graph.Side side,
            BladePath path,
            @Nullable Support support,
            double tick,
            boolean mirror) {
        var socket = support == null ? null : support.art().sockets().get(side);
        Track track = path.tracks().get(socket == null ? side.track() : socket.track());
        var elbow = eye(limb.point(new Vector3f(aside, 4, 0)), shift);
        Vector3f fist;
        Quaternionf turn;
        if (track == null) {
            fist = eye(Stance.hand(limb, aside, new Quaternionf()).fist(), shift);
            turn = limb.end().rotateLocalZ((float) Math.PI);
        } else {
            var at = track.at(tick);
            if ("main".equals(socket == null ? side.track() : socket.track())) {
                at.turn().rotateZ(Drawing.roll(path.tracks().get("main_roll"), tick));
            }
            Vector3d offset =
                    socket != null
                            ? socket.offset().at(tick).place()
                            : new Vector3d(
                                    0,
                                    0,
                                    side == Graph.Side.MAIN
                                            ? Drawing.slide(path.tracks().get("main_grip"), tick)
                                            : 0);
            fist = Drawing.seen(at.point(new Vec3(offset.x, offset.y, offset.z)), mirror);
            fist.y -= 1.62F;
            turn = Drawing.seen(at, mirror);
        }
        var along = new Vector3f(fist).sub(elbow);
        if (along.lengthSquared() < 1e-6F) along.set(0, 1, -1);
        return new OwnHold(fist, along.normalize(), turn);
    }

    private static Vector3f eye(Vector3f pixel, Vector3f shift) {
        return pixel.add(shift)
                .sub(0, 24, 0)
                .mul((float) Support.PIXEL)
                .mul(-1, -1, 1)
                .sub(0, 1.62F, 0);
    }

    // One translation for both arms and the whole implement. Leave a lane beside the
    // sight and fit a broad head even when the backswing goes behind the actual eyes.
    static BodyEyes frame(
            OwnHold main,
            OwnHold other,
            int side,
            float slide,
            float length,
            float slope,
            float aspect) {
        var head = new Vector3f(main.fist()).fma(.8F * length - slide, main.blade());
        float radius = .56F * length;
        float right = Math.max(1.38F * length, radius + .4F - side * head.x);
        float down = .54F * length;
        head.y -= down;
        float depth = Math.max(.9F * length, .65F);
        float vertical = .9F * slope;
        float horizontal = vertical * aspect;
        depth =
                Math.max(
                        depth,
                        head.z
                                + radius
                                + Math.max(
                                        (Math.abs(head.y) + radius) / vertical,
                                        (Math.abs(head.x + side * right) + radius) / horizontal));
        for (var hand : new OwnHold[] {main, other}) {
            var fist = hand.fist();
            depth =
                    Math.max(
                            depth,
                            fist.z
                                    + .25F
                                    + Math.max(
                                            Math.abs(fist.y - down) / vertical,
                                            Math.abs(fist.x + side * right) / horizontal));
        }
        main.fist().add(side * right, -down, -depth);
        other.fist().add(side * right, -down, -depth);
        return new BodyEyes(main, other);
    }
}
