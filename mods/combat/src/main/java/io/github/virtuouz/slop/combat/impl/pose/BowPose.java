package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.body.BodyChannel;
import io.github.virtuouz.slop.combat.impl.body.Figure;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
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
    public record Hands(Vector3f grip, Vector3f draw, Vector3f back, Vector3f up, float width) {}

    public record Archer(Figure figure, Limb bow, Limb string, Hands hands) {}

    /** Both arms share the work. Keep the bow close until the other hand can reach the nock. */
    public Archer outside(int side, boolean slim, float yaw, float pitch, DrawnBow.Shape shape) {
        float tremor = .32f * shake;
        double[] p = BodyChannel.standing();
        p[BodyChannel.CHEST.at() + 1] = -12 - 29 * lift - 12 * pull - 4 * kick;
        p[BodyChannel.WAIST.at() + 1] = -24 * lift;
        p[BodyChannel.HIPS.at() + 1] = -.62 * lift;
        p[BodyChannel.HIPS.at() + 2] = .32 * lift;
        p[BodyChannel.FOOT.at() + 2] = 1.7 * lift;
        p[BodyChannel.OTHER_FOOT.at() + 2] = -1.7 * lift;
        Figure figure = Figure.of(p, side, slim, yaw, pitch, null);
        Quaternionf aim = new Quaternionf().rotationYXZ(yaw * lift, pitch * lift, 0);
        Vector3f grip =
                aim.transform(
                        new Vector3f(
                                -side * (5.7f - 3.7f * lift + tremor),
                                8 - 7.7f * lift - .5f * kick + tremor,
                                -5 - 9.2f * lift));
        Vector3f back = aim.transform(new Vector3f(side * (.86f - .52f * lift), 0, 1).normalize());
        Vector3f up = aim.transform(new Vector3f(-side * .12f, -1, 0));
        up.fma(-up.dot(back), back).normalize();
        float aside = slim ? .5f : 1;
        float width = 24;
        Vector3f offset =
                new Vector3f(back)
                        .mul(width * shape.string(pull))
                        .fma(width * shape.nockHeight(), up);
        Vector3f shoulder = figure.other().at();
        Vector3f way = new Vector3f(grip).add(offset).sub(shoulder);
        if (way.length() > 8.45f) grip.fma(reach * (8.45f / way.length() - 1), way);
        Limb main =
                Skeleton.arm(
                        figure.hand().at(),
                        grip.fma(-1, up),
                        new Vector3f(-side, 1, 0),
                        -side * aside);
        grip = Skeleton.fist(main, -side * aside).add(up);
        Vector3f draw = new Vector3f(grip).add(offset);
        draw.add(side * 1.5f * loose, loose, kick);
        draw.lerp(new Vector3f(6 * side, 10, -2), 1 - reach);
        Limb other =
                Skeleton.arm(
                        shoulder, draw, new Vector3f(side, .95f - .88f * lift, 1), side * aside);
        return new Archer(figure, main, other, new Hands(grip, draw, back, up, width));
    }

    public Hands own(int side, DrawnBow.Shape shape) {
        float sway = shake * .022f;
        Vector3f grip =
                new Vector3f(
                        side * (.55f - .08f * lift + sway),
                        -.48f + .175f * lift + .028f * kick + sway,
                        -.8f - .21f * lift - .035f * kick);
        Vector3f back = new Vector3f(-side * (.8f + .19f * lift), .04f, 1).normalize();
        Vector3f up = Weapon.square(new Vector3f(side * (.16f - .08f * lift), 1, 0), back);
        float width = 1.72f;
        Vector3f draw =
                new Vector3f(grip)
                        .fma(width * shape.string(pull), back)
                        .fma(width * shape.nockHeight(), up);
        draw.add(-side * .14f * loose, -.075f * loose, .11f * kick);
        draw.lerp(new Vector3f(-side * .46f, -.68f, -.45f), 1 - reach);
        return new Hands(grip, draw, back, up, width);
    }

    public OwnArm arm(Hands hands, int side, boolean slim, boolean bow) {
        // Hold below the shaft so the top of the blocky fist supports it.
        Vector3f fist =
                new Vector3f(bow ? hands.grip : hands.draw).fma(bow ? -.04f : -.055f, hands.up);
        Vector3f root =
                new Vector3f(
                        side * (bow ? .57f : -.6f), fist.y - (bow ? .21f : .24f), fist.z + .64f);
        return OwnArm.of(root, fist, hands.up, bow ? side : -side, slim);
    }
}
