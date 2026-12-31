package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** S12. Pose both wide players directly on the stage clock, including the frames across the cut. */
final class SkyBarrage {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private final ModelPart model =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private final boolean dressed;
    private final PropMesh cube = new PropMesh();
    private final PropMesh soot = new PropMesh();
    private final PropMesh mint = new PropMesh();
    private final PropMesh plates = new PropMesh();
    private final PropMesh flare = new PropMesh();
    private final PropMesh cape = new PropMesh();
    private PoseStack pose;
    private MultiBufferSource buffers;
    private int f;

    SkyBarrage(boolean dressed) {
        this.dressed = dressed;
        cube.box(0xb08b52, 0, 0, 0, 9, 9, 9);
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++) {
                int tint = (i + j) % 2 == 0 ? 0xfffff7cd : 0xdec28a;
                cube.box(tint, 3 * i, 3 * j, 0, 2.8, 2.8, 9.2);
                cube.box(tint, 0, 3 * i, 3 * j, 9.2, 2.8, 2.8);
                cube.box(tint, 3 * i, 0, 3 * j, 2.8, 9.2, 2.8);
            }
        cube.glow(0x9dffe5ac, 0, 0, 0, 15);
        soot.box(0x140b21, 0, 0, 0, 1.5, 1.5, 1.5);
        mint.box(0xffcffff2, 0, 0, 0, 1, 1, 1);
        mint.glow(0xdd78ffeb, 0, 0, 0, 5);
        for (int i = 0; i < 3; i++) {
            plates.box(0x171331, 0, 1 + i * 1.4, 0, 4.4, 1.48, 4.5);
            plates.box(0x494574, 0, 1.5 + i * 1.4, 0, 4.5, .32, 4.6);
        }
        flare.glow(0xffffedc5, 0, 0, 0, 25);
        cape.box(0x191335, 0, 8, 3, 10, 16, 1);
        cape.box(0x9e1846, 4, 8, 3.6, 2, 16, .4);
        cape.box(0x18afbf, -4, 8, 3.6, 2, 16, .4);
        cape.box(0xffedeeff, 0, 7, 3.7, 2, 8, .5);
        cape.box(0xffedeeff, 0, 5, 3.7, 6, 2, .5);
    }

    void draw(WorldRenderContext context, int frame) {
        f = frame;
        pose = context.matrixStack();
        buffers = context.consumers();
        Vec3 eye = context.camera().getPosition();
        push(new Vec3(-eye.x, (f >= 1074 && f < 1118 ? 110 : 80) - eye.y, -eye.z));
        knight();
        if ((f >= 1118 && f < 1183) || f == 1073) runner();
        for (int side : new int[] {-1, 1}) jaw(side);
        if (dressed && f >= 1118) for (var shot : SkyLanes.SHOTS) projectile(shot);
        pose.popPose();
    }

    private void push(Vec3 v) {
        pose.pushPose();
        pose.translate(v.x, v.y, v.z);
    }

    private void turn(double yaw, double pitch, double roll) {
        pose.mulPose(new Quaternionf().rotationYXZ(rad(yaw), rad(pitch), rad(roll)));
    }

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    private void prop(PropMesh mesh) {
        mesh.draw(pose, buffers, LIGHT);
    }

    private ModelPart skin(String part, boolean knight, double bend) {
        ModelPart limb = model.getChild(part);
        limb.setPos(0, 0, 0);
        Bending.set(limb, new Bend(rad(bend), part.endsWith("arm") ? 4 : 6, 0));
        var layer = RenderType.entityCutoutNoCull(PropMesh.texture(knight ? "knight" : "runner"));
        limb.render(pose, buffers.getBuffer(layer), LIGHT, OverlayTexture.NO_OVERLAY);
        return limb;
    }

    private double ease(int start, int end) {
        return SkyLanes.ease(f, start, end);
    }

    private void knight() {
        double draw = ease(1076, 1090), seat = ease(1082, 1099), bow = ease(1089, 1106);
        double twist = ease(1118, 1167), open = ease(1160, 1178), load = ease(1173, 1185);
        double dip = ease(1181, 1192);
        push(
                new Vec3(
                        -.4 * load,
                        f == 1073
                                ? .71
                                : 4.27
                                        + .19 * draw
                                        - .23 * seat
                                        + .07 * Math.sin((f - 1074) * .14)
                                        - 2.6 * dip,
                        2.9 * dip));
        pose.scale(.9375f, -.9375f, -.9375f);
        double facing = -22 - 35 * draw + 9 * bow + 74 * twist + 45 * load;
        turn(facing, 0, 0);
        for (int side : new int[] {-1, 1}) {
            pose.pushPose();
            pose.translate(side * .126, 0, 0);
            double up = side < 0 ? draw : seat;
            turn(-side * 9, -9 - 109 * up + 23 * bow + 122 * open + 48 * load, -side * 6);
            skin(
                    side < 0 ? "right_leg" : "left_leg",
                    true,
                    16 + 32 * up + 28 * bow + side * 12 - 54 * open);
            prop(plates);
            pose.popPose();
        }
        double lean = 9 - 25 * draw + 38 * bow - 23 * open + 72 * load;
        turn(-14 * seat + 32 * twist, lean, 5 + 9 * twist - 35 * load);
        pose.translate(0, -.75, 0);
        skin("body", true, 0);
        prop(PropModels.MAIL);
        pose.pushPose();
        turn(12 * bow, -lean * .53 + 12 + 10 * bow, 0);
        skin("head", true, 0);
        prop(PropModels.MASK);
        pose.popPose();
        pose.pushPose();
        pose.translate(.32, .125, 0);
        turn(12, -18 - 55 * draw + 38 * bow + 45 * open, -14);
        skin("left_arm", true, -15 - 52 * seat + 51 * open);
        pose.popPose();

        // Keep the hook in the camera plane while the shoulder turns under it.
        pose.translate(-.32, .125, 0);
        double arm = 24 + 8 * draw - 7 * bow - 151 * load;
        double elbow = -19 - 21 * seat + 13 * open;
        turn(0, arm, 3);
        var right = skin("right_arm", true, elbow);
        Bending.follow(right, pose);
        pose.translate(-.06, .53, 0);
        var grip =
                new Quaternionf()
                        .rotationY(rad(facing))
                        .rotateYXZ(
                                rad(-14 * seat + 32 * twist),
                                rad(lean),
                                rad(5 + 9 * twist - 35 * load))
                        .rotateX(rad(arm))
                        .rotateZ(rad(3))
                        .rotateX(rad(elbow));
        pose.mulPose(grip.invert());
        turn(
                -8 + 14 * draw - 26 * twist,
                28 * (1 - ease(1117, 1118)),
                52 + 34 * draw + 9 * seat + 8 * twist + 148 * ease(1168, 1184));
        pose.translate(0, -.16, 0);
        pose.scale(1.03f, .91f, .88f);
        prop(PropModels.SCYTHE);
        if (dressed) {
            for (int x = -9; x <= 15; x++) {
                double y = 21 - (int) (x * x / 19.0) - .5 * Math.max(1, 6 - Math.abs(x) / 3);
                pose.pushPose();
                pose.translate(x / 16., y / 16., -.082);
                light(0, .058, 0xeeffffff, 0xe6ffffff);
                light(.058, .21, 0x29deeaff, 0x00deeaff);
                pose.popPose();
            }
            pose.translate(0, -.98, -.06);
            light(0, .09 + .10 * seat, 0xffeaffff, 0x00dfffff);
        }
        pose.popPose();
    }

    private void runner() {
        double step = ease(1118, 1126) * (1 - ease(1177, 1184));
        double beat = (f - 1120) * Math.PI / 8;
        Vec3 feet = f == 1073 ? new Vec3(0, 0, .85) : SkyLanes.runner(f);
        push(feet.add(0, .687 - .047 * step * Math.abs(Math.sin(beat)), 0));
        pose.scale(-.9375f, -.9375f, .9375f);
        turn(Math.toDegrees(SkyLanes.orbit(f)) - 10 + 23 * step, 0, 0);
        for (int side : new int[] {-1, 1}) {
            double swing = side * Math.sin(beat) * step;
            pose.pushPose();
            pose.translate(side * .123, 0, 0);
            turn(0, -12 + 14 * swing, -side * (6 + 9 * step) + 16 * swing);
            skin(
                    side < 0 ? "right_leg" : "left_leg",
                    false,
                    19 + 24 * Math.max(0, side * Math.cos(beat)) * step);
            pose.popPose();
        }
        turn(-18 * step, f == 1073 ? 78 : 7 + 8 * step, 10 * step);
        pose.translate(0, -.75, 0);
        skin("body", false, 0);
        pose.pushPose();
        turn(-8, -15, 0);
        skin("head", false, 0);
        pose.popPose();
        pose.pushPose();
        turn(0, 14 + 9 * step, 8 * step);
        prop(cape);
        pose.popPose();
        for (int side : new int[] {-1, 1}) {
            pose.pushPose();
            pose.translate(.32 * side, .125, 0);
            turn(0, 5 + 10 * step + side * 9 * Math.sin(beat), -side * 11);
            var arm = skin(side < 0 ? "right_arm" : "left_arm", false, -26);
            Bending.follow(arm, pose);
            pose.translate(.06 * side, .53, 0);
            turn(-14, 16, 66 + side * 6);
            prop(PropModels.ARC);
            if (dressed) {
                pose.translate(.24, 1.5, 0);
                light(0, .18, 0xffedffff, 0x00beffff);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private void jaw(int side) {
        Vec3 p = SkyLanes.mouth(f, side);
        Vec3 aim = SkyLanes.target(f, side).subtract(p);
        push(p);
        pose.pushPose();
        double ready = ease(1097, 1118);
        double pitch = Math.atan2(-aim.y, aim.horizontalDistance());
        double rear = side > 0 ? ease(1081, 1097) * (1 - ready) : 0;
        turn(
                Math.toDegrees(Math.atan2(aim.x, aim.z)) * ready + side * 25 * (1 - ready),
                Math.toDegrees(pitch) * ready - 46 * rear + 26 * (1 - ready),
                side * 12 * (1 - ready));
        pose.scale(1.06f, -1.06f, -1.06f);
        prop(PropModels.JAWS);
        if (dressed) {
            pose.translate(0, .17, -.32);
            pose.scale(1.42f, .42f, 1);
            light(0, .105 * (1 - ease(1172, 1179)), 0xffffffff, 0xeeffffff);
            if (f >= 1118) {
                pose.scale(.62f, 2.8f, 1);
                light(0, .74 * (1 - ease(1172, 1179)), 0xef88fff9, 0x0088fff9);
            }
        }
        pose.popPose();
        pose.popPose();
        if (!dressed || f < 1118) return;
        push(SkyLanes.mouth(Math.min(f, SkyLanes.BREAK), side));
        turn(-Math.toDegrees(SkyLanes.orbit(f)), 0, 0);
        double decay = ease(SkyLanes.BREAK, SkyLanes.GONE);
        for (int i = 0; i < 120; i++) {
            double a = i * 2.4 + side * f * .065;
            double r = 1 + .13 * Math.sin(17 * i + .3 * f) + .28 * decay;
            if (i < 90 * (1 - decay))
                dot(soot, r, a, .1 * Math.sin(i), .55 + .6 * Math.cos(i) * Math.cos(i));
            if (i % 6 == 0 && i < 120 * (1 - ease(1179, 1191))) dot(mint, r, a, .1, .62);
        }
        pose.popPose();
    }

    private void dot(PropMesh mesh, double r, double angle, double z, double size) {
        push(new Vec3(r * Math.cos(angle), r * Math.sin(angle), z));
        float s = (float) size;
        pose.scale(s, s, s);
        prop(mesh);
        pose.popPose();
    }

    private void projectile(SkyLanes.Shot shot) {
        if (f < shot.release() || f >= shot.expiry()) return;
        int age = f - shot.impact();
        push(age < 0 ? shot.at(f) : shot.end());
        if (age < 0) {
            turn(f * 13 * shot.side(), age * 16, age * 7);
            pose.scale(.82f, .82f, .82f);
            prop(cube);
            for (int i : new int[] {-1, 1}) {
                pose.pushPose();
                pose.translate(0, 0, .3 * i);
                light(0, .29, 0xfffffadc, 0x55ffe9ab);
                pose.popPose();
            }
        } else {
            turn(-Math.toDegrees(SkyLanes.orbit(f)), 0, 0);
            pose.pushPose();
            pose.translate(0, -.09, 0);
            turn(0, 90, 0);
            light(0, 2.48, 0x96ffce89, 0x00ffce89);
            pose.popPose();
            pose.translate(0, .025 + .022 * age, 0);
            prop(flare);
            double r = .18 + .057 * age;
            double width = .23 - .019 * age;
            turn(0, 0, shot.side() * age * 11);
            light(
                    Math.max(0, r - width),
                    r,
                    0xffffffff,
                    0xfffffff7,
                    Math.min(r - width, 1.12 * width));
            light(r, r + .19, 0x8bfffedd, 0x00fffcdd);
        }
        pose.popPose();
    }

    // A feathered annulus. The inner edge slides off centre as the impact opens.
    private void light(double inner, double outer, int inside, int outside) {
        light(inner, outer, inside, outside, 0);
    }

    private void light(double inner, double outer, int inside, int outside, double shift) {
        var out = buffers.getBuffer(RenderType.lightning());
        var matrix = pose.last().pose();
        // The jaws and blade can expose either side of the luminous face.
        for (int side = 1; side >= -1; side -= 2) {
            for (int i = 0; i < 36; i++) {
                for (int corner = 0; corner < 4; corner++) {
                    boolean rim = corner == 1 || corner == 2;
                    double a = side * (i + (corner >= 2 ? 1 : 0)) * Math.PI / 18;
                    double r = rim ? outer : inner;
                    double offset = rim ? 0 : Math.max(0, shift);
                    out.addVertex(
                                    matrix,
                                    (float) (r * Math.cos(a) + offset),
                                    (float) (r * Math.sin(a)),
                                    0)
                            .setColor(rim ? outside : inside);
                }
            }
        }
    }
}
