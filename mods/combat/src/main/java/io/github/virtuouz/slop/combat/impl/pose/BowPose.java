package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.body.BodyChannel;
import io.github.virtuouz.slop.combat.impl.body.Figure;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The archer steps into the bow, braces, then opens the chest past the string as it flies. */
public record BowPose(float lift, float reach, float pull, float kick, float shake, float loose) {
    public static BowPose at(float ticks, int full, int shakeAfter, float since, float last) {
        float tail = 1 - ease((since - 2) / 14);
        float gather = ease(ticks / 5);
        float lift = ease(ticks / 8);
        float draw = DrawnBow.pull(ticks, full);
        float old = DrawnBow.pull(last, full);
        float kick = (float) Math.sin(Math.PI * ease(since / 6)) * old;
        float shake = tremor(ticks, shakeAfter) + (1 - ease(since / 3)) * tremor(last, shakeAfter);
        // A new draw meets the returning hand before it has time to fall.
        return new BowPose(
                lift + (1 - lift) * tail * ease(last / 8),
                gather + (1 - gather) * tail * ease(last / 5),
                draw + (1 - gather) * old * tail,
                kick,
                shake,
                (1 - gather) * ease(since / 2) * tail);
    }

    private static float tremor(float ticks, int after) {
        return ease((ticks - after) / 6) * (float) Math.sin(2.6 * ticks);
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** x in the bow's picture points back toward the archer. */
    public record Hands(Vector3f grip, Vector3f draw, Vector3f back, Vector3f up, float width) {
        public Matrix4f model() {
            var axes = new Matrix3f(back, up, new Vector3f(back).cross(up));
            return new Matrix4f()
                    .translation(grip)
                    .rotate(new Quaternionf().setFromNormalized(axes))
                    .scale(width);
        }

        /** Shift the first few feet of flight from the hand projection to the world projection. */
        public Vector3f flight(Vector3f arrow, float projection) {
            float depth = -arrow.z;
            float blend = 1 - ease((depth - 1) / 4);
            // Carry the tail clear of the bow hand on the first frame of flight.
            float start = depth + .78f;
            Vector3f shaft = new Vector3f(draw).fma((-start - draw.z) / back.z, back);
            float scale = (float) (1 / Math.tan(Math.toRadians(35))) / projection;
            return shaft.mul(scale, scale, 1).sub(arrow).mul(blend);
        }
    }

    public record Archer(Figure figure, Limb bow, Limb string, Hands hands) {}

    /** Both arms share the work. Keep the bow close until the other hand can reach the nock. */
    public Archer outside(int side, boolean slim, float yaw, float pitch, DrawnBow.Shape shape) {
        return outside(side, slim, yaw, pitch, shape, false);
    }

    public Archer outside(
            int mainHand,
            boolean slim,
            float yaw,
            float pitch,
            DrawnBow.Shape shape,
            boolean transfer) {
        // Figure leads with the shoulder on the side of the weapon.
        int side = -mainHand;
        float tremor = .32f * shake;
        double[] p = BodyChannel.standing();
        // The chest turns with the aim, so the neck limit for a standing body does not apply.
        p[BodyChannel.LOOK.at()] = 0;
        p[BodyChannel.HEAD.at()] = Math.toDegrees(pitch);
        p[BodyChannel.HEAD.at() + 1] = side * Math.toDegrees(yaw);
        float turn = yaw * lift;
        float tilt = pitch * lift;
        float level = (float) Math.cos(tilt);
        // Follow the head with the shoulders. Unwind the same turn at the waist.
        double follow = side * Math.toDegrees(turn) + (1 - level) * (41 + 24 * pull);
        p[BodyChannel.CHEST.at() + 1] = follow - 12 - 29 * lift - 24 * pull - 4 * kick;
        p[BodyChannel.WAIST.at() + 1] = follow - 24 * lift;
        p[BodyChannel.HIPS.at() + 1] = -.62 * lift;
        p[BodyChannel.HIPS.at() + 2] = .32 * lift;
        p[BodyChannel.FOOT.at() + 2] = 1.7 * lift;
        p[BodyChannel.OTHER_FOOT.at() + 2] = -1.7 * lift;
        Figure figure = Figure.of(p, side, slim, yaw, pitch, null);
        Quaternionf aim = new Quaternionf().rotationYXZ(turn, tilt, 0);
        Vector3f back = aim.transform(new Vector3f(side * .86f * (1 - lift), 0, 1).normalize());
        Vector3f up = aim.transform(new Vector3f(side * .195f, -1, 0));
        up.fma(-up.dot(back), back).normalize();
        float aside = slim ? .5f : 1;
        float width = 22.5f;
        Vector3f offset =
                new Vector3f(back)
                        .mul(width * shape.string(pull))
                        .fma(width * shape.nockHeight(), up);
        Vector3f shoulder = figure.other().at();
        // The two arms constrain the same point, one by the grip and one by the string.
        Vector3f a = new Vector3f(figure.hand().at()).add(up);
        Vector3f b = new Vector3f(shoulder).sub(offset);
        Vector3f middle = new Vector3f(a).lerp(b, .5f);
        // Draw to the string-side cheek. Keep both hands within reach on steep shots.
        Vector3f way =
                new Vector3f(
                                side
                                        * ((.9f + 4.2f * (float) Math.pow(level, 12)) * level
                                                + tremor),
                                -level * (2.0f - 4 * (float) Math.sin(tilt) + .5f * kick - tremor),
                                -8)
                        .rotateY(turn);
        float how =
                Math.min(limit(way, middle, a, 8.45f + .5f * pull), limit(way, middle, b, 8.45f));
        Vector3f grip = new Vector3f(-side * 5.7f, 8, -5).lerp(middle.fma(how, way), reach);
        // If the support hand was busy, meet in front of the chest before nocking.
        float take = take();
        Vector3f support = new Vector3f(grip);
        if (transfer && reach < 1) {
            Vector3f meeting = new Vector3f(0, 5, -4.5f);
            grip = new Vector3f(side * 5.7f, 8, -5).lerp(meeting, take).lerp(grip, nocking());
            // Lower the other item to the hip before reaching across.
            support =
                    new Vector3f(-side * 6, 8, -3)
                            .lerp(new Vector3f(-side * 5, 10, 1), ease(take / .4f))
                            .lerp(grip, ease((take - .4f) / .6f));
        }
        Limb forward =
                Limb.reach(
                        figure.hand().at(),
                        support.fma(-1, up),
                        Skeleton.ARM,
                        4,
                        true,
                        new Vector3f(-side, 1, 0).rotateY(turn),
                        -side * aside);
        if (!transfer || take == 1) grip = Skeleton.fist(forward, -side * aside).add(up);
        Vector3f draw = new Vector3f(grip).add(offset);
        draw.add(side * 1.5f * loose, loose, kick);
        // Make room beneath the drawing fist for the other hand to close on the grip.
        if (transfer) draw.lerp(new Vector3f(grip).fma(-gripHeight(true), up), 1 - nocking());
        else draw.lerp(new Vector3f(6 * side, 10, -2), 1 - reach);
        Limb drawing =
                Skeleton.arm(
                        shoulder,
                        draw,
                        new Vector3f(side, .95f - .86f * lift, .5f).rotateY(turn),
                        side * aside);
        if (transfer && take < 1)
            grip = Skeleton.fist(drawing, side * aside).fma(gripHeight(true), up);
        return new Archer(figure, forward, drawing, new Hands(grip, draw, back, up, width));
    }

    /** Fraction of the way from the midpoint to the edge of one arm's reach. */
    private static float limit(Vector3f way, Vector3f middle, Vector3f center, float lengthLimit) {
        Vector3f from = new Vector3f(middle).sub(center);
        float dot = from.dot(way);
        float length = way.lengthSquared();
        float left = lengthLimit * lengthLimit - from.lengthSquared();
        return Math.min(1, ((float) Math.sqrt(dot * dot + length * left) - dot) / length);
    }

    public Hands own(int side, DrawnBow.Shape shape) {
        return own(side, shape, 0);
    }

    public Hands own(int side, DrawnBow.Shape shape, float step) {
        return own(side, shape, step, false);
    }

    /** How far the support hand has come to take the grip during a handoff. */
    public float take() {
        float left = Math.max(0, 1 - reach / .68f);
        return 1 - left * left;
    }

    /** The drawing fist slides up to let the support fist take the lower part of the grip. */
    public float gripHeight(boolean passing) {
        return passing ? 1 - 3 * take() : 1;
    }

    private float nocking() {
        return ease((reach - .68f) / .32f);
    }

    /** In the camera, side is the drawing hand. A step moves the nock, never the sight. */
    public Hands own(int side, DrawnBow.Shape shape, float step, boolean transfer) {
        // Carry the upper tip below the sight before lifting it past the target.
        float low = 1 - lift;
        float across = 1 - low * low * low;
        float rise = Math.max(0, (lift - .16f) / .84f);
        rise *= .68f + .32f * rise;
        float sway = .004f * shake;
        Vector3f nock =
                new Vector3f(
                        side * (-.31f + .57f * across + sway) + .012f * step,
                        -.95f + .77f * rise + .016f * kick - .013f * shake,
                        -1.03f + .23f * lift + .355f * pull);
        float cant = .34f - .075f * lift;
        if (transfer) {
            nock.x += side * (.72f * (1 - across));
            nock.y += .55f * (1 - rise);
        } else {
            cant -= .63f * (1 - ease(lift / .16f));
            float lower = Math.max(0, 1 - lift / .106f);
            nock.y += .16f * lower * lower;
        }
        // Sight the nock on a point twenty blocks ahead as the bow rises.
        Vector3f back = new Vector3f(nock).add(side * .32f * (1 - lift), 0, 20).normalize();
        Vector3f up = Weapon.square(new Vector3f(side * cant, 1, 0), back);
        float width = 1.8f;
        Vector3f grip =
                new Vector3f(nock)
                        .fma(-width * shape.string(pull), back)
                        .fma(-width * shape.nockHeight(), up);
        Vector3f draw = new Vector3f(nock);
        draw.add(side * .14f * loose, -.075f * loose, .11f * kick);
        if (transfer) draw.lerp(grip, 1 - nocking());
        else draw.lerp(new Vector3f(side * .54f, -.62f, -.63f), 1 - reach);
        return new Hands(grip, draw, back, up, width);
    }

    public OwnArm arm(Hands hands, int side, boolean slim, boolean bow) {
        return arm(hands, side, slim, bow, false);
    }

    public OwnArm arm(Hands hands, int side, boolean slim, boolean bow, boolean transfer) {
        // Start at the contact on the inside of the fist. Place the block around it,
        // then run the arm back to its own side of the picture.
        int hand = bow ? -side : side;
        Vector3f along =
                new Vector3f(-hand * (bow ? .64f : .49f), bow ? .21f : .22f, bow ? -.74f : -.84f)
                        .normalize();
        Vector3f thumb = Weapon.square(bow ? new Vector3f(-hand * .32f, 1, 0) : hands.up, along);
        Vector3f across = new Vector3f(along).cross(thumb);
        Vector3f fist =
                new Vector3f(bow ? hands.grip : hands.draw)
                        .fma(bow ? -.099f : -.065f, along)
                        .fma(bow ? -.052f : -.081f, thumb)
                        .fma(hand * (slim ? .071f : .096f), across);
        if (transfer && bow) fist.lerp(new Vector3f(-side * .14f, -.98f, -1.1f), 1 - take());
        return OwnArm.of(new Vector3f(fist).sub(along), fist, thumb, hand, slim);
    }
}
