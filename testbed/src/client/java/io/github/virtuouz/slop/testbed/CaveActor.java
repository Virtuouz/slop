package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.core.client.look.Facets;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Broad head and short coat on the same solved joints as the other directed bipeds. */
final class CaveActor {
    private static final int HIDE = 0xaa5842;
    private static final int COAT = 0x271d22;
    private static final int GOLD = 0xe1902f;
    private final Facets faces;

    private CaveActor(WorldRenderContext context) {
        faces = new Facets(context.consumers(), context.matrixStack().last(), Vec3.ZERO);
    }

    static void draw(WorldRenderContext context, Vec3 mark, float yaw, CavePose pose) {
        var stack = context.matrixStack();
        stack.pushPose();
        var offset = mark.subtract(context.camera().getPosition());
        stack.translate(offset.x, offset.y + 1.5, offset.z);
        stack.mulPose(new Quaternionf().rotationY(yaw));
        stack.translate(pose.right(), pose.lift(), -pose.back());
        stack.scale(1f / 16, -1f / 16, -1f / 16);
        var hips = pose.body().hips();
        stack.translate(hips.x, hips.y, hips.z);
        stack.mulPose(new Quaternionf().rotationX((float) pose.pitch()));
        stack.translate(-hips.x, -hips.y, -hips.z);
        new CaveActor(context).figure(pose.body());
        gear(context, pose.body().main(), pose.body().other());
        stack.popPose();
    }

    private void figure(Stance.Solved body) {
        var chest = new Limb(body.neck(), body.chest(), body.waist());
        for (int i = 0; i < 12; i += 2) box(chest, 0, i + 1, 0, 8, 2, 4, i == 8 ? 0x553329 : COAT);
        box(chest, 0, 9, -2.25, 3, 3, .6, GOLD);
        box(chest, 0, 9, -2.6, 1.6, 1.6, .3, 0x42232b);
        box(chest, 0, 12, 0, 9, 2, 5, 0x392329);
        box(chest, 0, 2, -2, 2, 4, .5, 0x583038);
        var head = new Limb(body.neck(), body.head(), Bend.NONE);
        box(head, 0, -4, 0, 10, 8, 8, HIDE);
        box(head, 0, -2, -5, 5, 3, 2, 0x874035);
        box(head, 0, -6, -4, 8, 1, .6, 0x70382c);
        for (int side : new int[] {-1, 1}) {
            box(head, side * 2.6, -4.5, -4, .95, 1, .5, 0x281418);
            box(head, side, -2, -6, .85, 1, .3, 0x532323);
            box(head, side * 2.65, -1.7, -5.4, .85, 2.5, 1, 0xe3ba84);
            var ear =
                    new Limb(
                            head.point(new Vector3f(5 * side, -6, 0)),
                            new Quaternionf(head.turn()).rotateZ(-side * .55f),
                            Bend.NONE);
            box(ear, 0, 2, 0, 2.2, 5, 2, 0x934636);
            box(ear, 0, 2, -1, 1, 3, .3, 0x612d2c);
            Limb leg = side < 0 ? body.mainLeg() : body.otherLeg();
            box(leg, 0, 2.5, 0, 4, 5, 4, COAT);
            box(leg, 0, 7, 0, 3.8, 4, 3.8, HIDE);
            box(leg, 0, 10.5, 0, 4, 3, 4, 0x301d21);
            box(leg, 0, 9, 0, 4.1, 1, 4.1, 0x583129);
            Limb arm = side < 0 ? body.main() : body.other();
            box(arm, side, 0, 0, 4.5, 4, 4.5, 0x41252a);
            box(arm, side, 3, 0, 4, 3, 4, HIDE);
            box(arm, side, 6, 0, 3.8, 4, 3.8, HIDE);
            box(arm, side, 9, 0, 4, 2, 4, 0x502c26);
        }
    }

    // The blade follows the palm, but the heavy cuff stays behind the wrist hinge.
    private static void gear(WorldRenderContext context, Limb main, Limb other) {
        mount(
                context,
                SocketKit.Part.GOLD,
                Skeleton.fist(main, -1),
                main.end().rotateX((float) Math.PI / 2));
        mount(
                context,
                SocketKit.Part.BRACER,
                other.point(new Vector3f(1, 6, 0)),
                new Quaternionf(other.turn()).rotateX(other.bend().angle()));
    }

    private static void mount(
            WorldRenderContext context, SocketKit.Part part, Vector3f point, Quaternionf turn) {
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(point.x, point.y, point.z);
        stack.mulPose(turn);
        stack.scale(16, 16, 16);
        SocketModels.draw(
                part,
                stack,
                context.consumers(),
                net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        stack.popPose();
    }

    private static Vec3 corner(Limb joint, double x, double y, double z) {
        var v = joint.point(new Vector3f((float) x, (float) y, (float) z));
        return new Vec3(v.x, v.y, v.z);
    }

    private static Facets.Section ring(
            Limb joint, double x, double y, double z, double w, double d) {
        return new Facets.Section(
                corner(joint, x - w, y, z - d),
                corner(joint, x + w, y, z - d),
                corner(joint, x + w, y, z + d),
                corner(joint, x - w, y, z + d));
    }

    private void box(
            Limb joint, double x, double y, double z, double w, double h, double d, int rgb) {
        var top = ring(joint, x, y - h / 2, z, w / 2, d / 2);
        var base = ring(joint, x, y + h / 2, z, w / 2, d / 2);
        faces.join(top, base, Facets.shade(rgb, .82));
        faces.cap(top, rgb);
        faces.cap(base, Facets.shade(rgb, .48));
    }

    // A foreground occluder for checking the three fittings before the lead's take is available.
    private void lead(double frame) {
        double u = Math.clamp((frame - (frame < 1600 ? 1500 : 1604)) / 5, 0, 1);
        double v = Math.clamp((frame - (frame < 1600 ? 1515 : 1622)) / 6, 0, 1);
        float lean = (float) (.30 * u - .30 * v);
        var root =
                new Limb(new Vector3f(-2, 13, -16), new Quaternionf().rotationZ(lean), Bend.NONE);
        box(root, 0, -5, 0, 8, 11, 4, 0x170f18);
        var head =
                new Limb(
                        root.point(new Vector3f(0, -13, 0)),
                        new Quaternionf().rotationZ(lean * .5f),
                        Bend.NONE);
        box(head, 0, 0, 0, 8, 8, 8, 0x82666a);
        for (int i = -1; i <= 1; i += 2) {
            box(head, i * 3, -4, 0, 1.5, 1.8, 3, 0x987777);
            var leg =
                    new Limb(
                            new Vector3f(-2 + i * 2, 13, -16),
                            new Quaternionf().rotationZ(-i * .24f),
                            Bend.NONE);
            box(leg, 0, 5.5, 0, 4, 11, 4, 0x120e14);
        }
        var pack =
                new Limb(
                        root.point(new Vector3f(0, -3, -3)),
                        new Quaternionf().rotationZ(.85f),
                        Bend.NONE);
        box(pack, 0, 0, 0, 3, 16, 2, 0x85381e);
        box(pack, 0, 6, 0, 3.4, 1, 2.4, 0x34222a);
        box(pack, 3, 3, 1, 2, 13, 1, 0x165459);
        var sheath =
                new Limb(
                        new Vector3f(-4, 10, -19),
                        new Quaternionf().rotationZ((float) (.1 + 1.27 * u - .81 * v)),
                        Bend.NONE);
        box(sheath, 0, 5, 0, 1.2, 16, 1, 0x26181e);
        for (int i = 0; i < 13; i += 2) box(sheath, 0, i, -.55, .5, .5, .3, 0xe6c6ae);
        var palm = new Vector3f((float) (-6 + 5 * u + 6 * v), (float) (10 - 8 * u + 6 * v), -22);
        var arm =
                Limb.reach(
                        root.point(new Vector3f(4, -8, 0)),
                        palm,
                        9,
                        4,
                        true,
                        new Vector3f(1, 1, 0),
                        0);
        box(arm, 0, 1, 0, 4, 6, 4, 0x211a1c);
        box(arm, 0, 6, 0, 4, 5, 4, 0x866765);
        var sword =
                new Limb(
                        Skeleton.fist(arm, 0),
                        new Quaternionf().rotationZ((float) (-2.45 + 1.86 * u + 1.1 * v)),
                        Bend.NONE);
        box(sword, 0, 0, 0, 6, 1, 1, 0x3c2521);
        box(sword, 2, 0, 0, .8, 3, 2, 0x46312a);
        box(sword, 15, 0, 0, 30, .35, .38, 0xe2cbc2);
    }

    static void preview(WorldRenderContext context, double frame) {
        if (context.consumers() == null || frame >= 1636) return;
        draw(context, new Vec3(0, -60, 0), 0, CavePose.sample(frame));
        if (frame < 1500) return;
        var stack = context.matrixStack();
        stack.pushPose();
        var eye = context.camera().getPosition();
        stack.translate(-eye.x, -58.5 - eye.y, -eye.z);
        stack.scale(1f / 16, -1f / 16, -1f / 16);
        new CaveActor(context).lead(frame);
        stack.popPose();
    }
}
