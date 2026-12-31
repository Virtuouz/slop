package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** W06. World +X runs left across the field. All marks use the 30 Hz edit clock. */
final class FieldArrival {
    private static final int COAT = 0x141827;

    private static final class Figure {
        static final PlayerModel<Player> MODEL =
                new PlayerModel<>(
                        Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER),
                        false);
    }

    private final PlayerModel<Player> model = Figure.MODEL;
    private final WorldRenderContext context;
    private final int f;

    static void draw(WorldRenderContext context) {
        int index = Stage.frameOf("w06");
        if (index < 0) return;
        int frame = 497 + index;
        boolean clean = Stage.takeNamed("bare");
        var take = new FieldArrival(context, frame);
        take.hunter();
        if (!clean) {
            take.cloud();
            take.wash();
        }
    }

    private FieldArrival(WorldRenderContext context, int f) {
        this.context = context;
        this.f = f;
    }

    private static float rad(double d) {
        return (float) Math.toRadians(d);
    }

    private double between(int start, int end) {
        return Math.clamp((f - start) / (double) (end - start), 0, 1);
    }

    private double key(double... marks) {
        for (int i = 2; i < marks.length; i += 2) {
            if (f <= marks[i])
                return marks[i - 1]
                        + (marks[i + 1] - marks[i - 1])
                                * Math.clamp((f - marks[i - 2]) / (marks[i] - marks[i - 2]), 0, 1);
        }
        return marks[marks.length - 1];
    }

    private static Frame shift(
            Frame base, double x, double y, double z, double yaw, double pitch, double roll) {
        return new Frame(
                base.point((float) x, (float) y, (float) z),
                new Quaternionf(base.turn())
                        .rotateY(rad(yaw))
                        .rotateX(rad(pitch))
                        .rotateZ(rad(roll)));
    }

    private PoseStack pose(Frame base) {
        PoseStack pose = new PoseStack();
        Vec3 p = base.at().subtract(context.camera().getPosition());
        pose.translate(p.x, p.y, p.z);
        pose.mulPose(base.turn());
        return pose;
    }

    private void part(ModelPart part, PoseStack pose, String texture, int color) {
        part.setPos(0, 0, 0);
        part.render(
                pose,
                context.consumers()
                        .getBuffer(RenderType.entityCutoutNoCull(PropMesh.texture(texture))),
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                color | 0xff000000);
    }

    private void box(
            Frame pivot, double x, double y, double z, double w, double h, double d, int color) {
        PoseStack pose = pose(pivot);
        pose.translate(x, y + h / 2, z);
        pose.scale((float) (2 * w), (float) (2 * h), (float) (2 * d));
        part(model.head, pose, "grain", color);
    }

    private void prop(Frame grip, PropMesh mesh) {
        var stack = pose(grip);
        if (mesh != PropModels.GREAT) stack.scale(.78f, .78f, .78f);
        mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
    }

    private void link(Vec3 a, Vec3 b, double width, int color) {
        Vec3 v = b.subtract(a);
        Frame shaft =
                new Frame(
                        a.lerp(b, .5),
                        new Quaternionf()
                                .rotationTo(0, 1, 0, (float) v.x, (float) v.y, (float) v.z));
        box(shaft, 0, 0, 0, width, v.length() + .04, width, color);
    }

    private void arm(Frame chest, int side, Vec3 wrist, int color) {
        Vec3 a = chest.point(side * .35f, .62f, 0);
        Vec3 axis = wrist.subtract(a).normalize();
        Vec3 pole = chest.point(side * .5f, -.4f, -.3f).subtract(chest.at());
        Vec3 bend = pole.subtract(axis.scale(axis.dot(pole))).normalize();
        Vec3 elbow =
                a.lerp(wrist, .5)
                        .add(
                                bend.scale(
                                        Math.sqrt(
                                                Math.max(
                                                        .002, .115 - a.distanceToSqr(wrist) / 4))));
        link(a, elbow, .23, color);
        link(elbow, wrist, .21, color);
        box(new Frame(wrist, chest.turn()), 0, 0, 0, .2, .19, .2, color == COAT ? 0xb5acac : color);
    }

    private void shadow(Frame hip, double radius) {
        var fx = new FxDraw();
        fx.buffers = context.consumers();
        fx.eye = context.camera().getPosition();
        var out = fx.cover(PropMesh.texture("halo"));
        for (int i = 0; i < 4; i++) {
            int u = i == 1 || i == 2 ? 1 : 0, v = i < 2 ? 1 : 0;
            Vec3 at = hip.at();
            fx.cover(
                    out,
                    new Vec3(at.x + (u * 2 - 1) * radius, 80.009, at.z + (v * 2 - 1) * radius),
                    0x0a1826,
                    .59f,
                    u,
                    v);
        }
    }

    private void legs(Frame hip, double stride, double split, int color) {
        shadow(hip, .79);
        for (int side : new int[] {-1, 1}) {
            Vec3 a = hip.point(side * .13f, 0, 0);
            Vec3 foot =
                    hip.point(
                            (float) (side * split),
                            (float) (80.12 - hip.at().y + .09 * Math.max(0, side * stride)),
                            (float) (side * .33 * stride));
            float bend = (float) Math.sqrt(Math.max(.002, .112 - a.distanceToSqr(foot) / 4));
            Vec3 knee = a.lerp(foot, .5).add(hip.point(0, 0, bend).subtract(hip.at()));
            link(a, knee, .245, color);
            link(knee, foot, .235, color);
            box(new Frame(foot, hip.turn()), 0, -.015, .04, .24, .2, .32, color);
        }
    }

    private void hunter() {
        double lift = between(551, 557), recovery = between(512, 519);
        double step = Math.sin((f - 518) * .37) * (1 - lift);
        double x = key(497, -2, 516, -2, 521, -1.87, 529, -1.35, 535, -1.12, 545, -.86, 556, -.83);
        double z = key(497, -2, 516, -2, 521, -2.28, 529, -2.55, 535, -2.18, 545, -1.49, 556, -1);
        Frame hip =
                Frame.of(
                        new Vec3(x, 80.6 + .13 * recovery - .04 * Math.abs(step), z),
                        (float)
                                key(
                                        497, -44, 513, -44, 522, 56, 530, 58, 536, 4, 544, 2, 549,
                                        56, 557, 25));
        legs(
                hip,
                step * recovery + .94 * (1 - recovery) + .38 * lift,
                .32 - .155 * recovery + .06 * lift,
                COAT);
        Frame chest = shift(hip, 0, 0, 0, 0, 24 - 18 * recovery + 5 * lift, 0);
        Frame neck = shift(chest, 0, .75, 0, 0, 0, 0);
        PoseStack body = pose(neck);
        body.scale(1, -1, -1);
        part(model.body, body, "hunter", -1);
        PoseStack head = pose(shift(neck, 0, 0, 0, 0, -15 + 10 * recovery, 0));
        head.scale(1.08f, -1.07f, -1.08f);
        part(model.head, head, "hunter", 0x9cc3ff);
        prop(shift(chest, .08, .52, -.21, 0, 0, -138), PropModels.GOLD);
        prop(shift(chest, .155, .51, -.26, 0, 0, -148), PropModels.SEA);
        prop(shift(chest, 0, .39, -.33, 0, 0, -124), PropModels.QUIVER);

        // The blade goes through depth before sweeping past the lens.
        double az =
                key(
                        497, 80, 513, 80, 516, 17, 517, -103, 518, -144, 519, -179, 521, -213, 526,
                        -224, 529, -216, 532, -167, 544, -163, 546, -188, 549, -216, 551, -209, 555,
                        -86, 558, -25);
        double drop =
                key(
                        497, 105, 514, 105, 518, 102, 528, 104, 542, 101, 550, 104, 555, 81, 556,
                        96, 559, 150);
        double roll =
                key(497, 0, 517, 18, 521, 2, 529, 4, 533, 91, 544, 91, 547, 6, 555, 0, 559, 8);
        Vec3 wrist =
                chest.point(
                        (float) (-.25 - .17 * recovery + .36 * lift),
                        (float) (.19 - .14 * recovery + 1.06 * lift),
                        (float) (.46 - .44 * recovery + .42 * lift));
        Frame grip =
                new Frame(
                        wrist,
                        new Quaternionf().rotateY(rad(az)).rotateX(rad(drop)).rotateY(rad(roll)));
        prop(grip, PropModels.GREAT);
        arm(chest, -1, wrist, COAT);
        Vec3 free = chest.point(.38f, .04f, (float) (.08 - .16 * step));
        arm(chest, 1, free.lerp(grip.point(0, -.21875f, 0), Math.max(lift, 1 - recovery)), COAT);
    }

    // Incoming plate only. Leave the outgoing camera and title to the edit.
    private void wash() {
        if (f >= 517) return;
        var fx = new FxDraw();
        fx.buffers = context.consumers();
        var out = fx.cover(PropMesh.texture("halo"));
        Frame lens = new Frame(Vec3.ZERO, context.camera().rotation());
        double peak =
                between(497, 505) * key(507, 1, 510, .89, 512, .79, 513, .57, 516, .14, 517, 0);
        for (int x = -1; x < 1; x++) {
            for (int y = -1; y < 1; y++) {
                for (int i = 0; i < 4; i++) {
                    int u = x + (i == 1 || i == 2 ? 1 : 0), v = y + (i >= 2 ? 1 : 0);
                    float a = (float) (peak * (.77 + .18 * Math.abs(u) + .21 * Math.abs(v)));
                    fx.cover(out, lens.point(.036f * u, .063f * v, -.1f), 0xffffff, a, .5f, .5f);
                }
            }
        }
    }

    private void cloud() {
        var fx = new FxDraw();
        fx.buffers = context.consumers();
        fx.eye = context.camera().getPosition();
        var out = fx.cover(PropMesh.texture("halo"));
        // Always consume the same draws, even while a star is hidden.
        Random r = new Random(1071);
        for (int i = 0; i < 136; i++) {
            int start = i < 36 ? 492 : 530;
            double age =
                    between(
                            start,
                            start
                                    + (i < 36
                                            ? 39
                                            : i < 91 ? 10 + r.nextInt(15) : 33 + r.nextInt(55)));
            double x = r.nextGaussian(), z = r.nextGaussian(), y = r.nextDouble();
            if (f < start || age >= 1) continue;
            Frame p =
                    Frame.of(
                            new Vec3(
                                    (i < 36 ? -2.78 : -1.32) + x * (.31 + age * .2),
                                    (i < 36 ? 79.62 : 80.45) + y * 1.25 + age * 1.7,
                                    (i < 36 ? -1.37 : .12) + z * .44),
                            0);
            double w = (i < 36 ? .14 : .138) * (1 - age * .66);
            for (int j = 0; j < 2; j++) {
                float dx = (float) (w * (j == 0 ? 1.5 : .5)),
                        dy = (float) (w * (j == 0 ? .5 : 1.5));
                Frame star = new Frame(p.at(), context.camera().rotation());
                for (int k = 0; k < 4; k++)
                    fx.cover(
                            out,
                            star.point(k == 1 || k == 2 ? dx : -dx, k >= 2 ? dy : -dy, 0),
                            0xf2ffff,
                            1,
                            .5f,
                            .5f);
            }
        }
        if (f < 530)
            for (int i = 0; i < 16; i++) {
                double age = between(502 + i, 530);
                Frame fleck =
                        Frame.of(
                                new Vec3(
                                        -1.12 + r.nextGaussian() * .6,
                                        80.05 + .45 * Math.sin(age * Math.PI),
                                        -.28 + r.nextGaussian() * .5),
                                i * 13);
                box(fleck, 0, 0, 0, .046, .056, .06, 0x9f182e);
            }
        Frame loot = Frame.of(new Vec3(.32, 80.29 + .048 * Math.sin(f * .25), .15), f * 5);
        box(loot, 0, 0, 0, .24, .18, .08, 0x864327);
    }
}
