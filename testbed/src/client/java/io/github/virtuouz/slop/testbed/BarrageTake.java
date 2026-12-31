package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.Barrage.ease;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Disposable stand for the mouth tracks. No entities, blocks or light levels are changed. */
final class BarrageTake {
    private static final Vec3 MARK = new Vec3(0, -60, 0);
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath("slop_testbed", "barrage/white");
    private static final int INK = 0x160e28;
    private static final int EDGE = 0x413256;
    private static BarrageTake stand;
    private final PlayerModel<Player> model;
    private final FxDraw fx = new FxDraw();
    private VertexConsumer out;
    private int start;
    private boolean dressed;

    private BarrageTake() {
        Minecraft game = Minecraft.getInstance();
        model = new PlayerModel<>(game.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        model.young = false;
        DynamicTexture texture = new DynamicTexture(1, 1, true);
        texture.getPixels().setPixelRGBA(0, 0, -1);
        texture.upload();
        game.getTextureManager().register(WHITE, texture);
    }

    static void start(String line) {
        if (stand == null) stand = new BarrageTake();
        String[] parts = line.split(" ");
        stand.start = Integer.parseInt(parts[1]);
        stand.dressed = parts[2].equals("dressed");
    }

    static boolean active() {
        return stand != null && stand.start > 0;
    }

    static void stop() {
        if (stand != null) stand.start = 0;
    }

    static Film.View view(int frame) {
        double f = stand.start + frame * .5;
        double x = Barrage.step(f);
        return new Film.View(
                MARK.add((f < 1000 ? 1.28 : 1.58) + x * 1.46, 2.2, f < 1000 ? 4.55 : 5.35),
                MARK.add(.54 - .54 * ease(f, 1118, 1145), f < 1000 ? .7 : 2.15, -7));
    }

    static void draw(WorldRenderContext context) {
        if (active()) stand.paint(context, stand.start + Film.captureFrame() * .5);
    }

    private void paint(WorldRenderContext context, double f) {
        fx.buffers = context.consumers();
        fx.world = context.world();
        fx.eye = context.camera().getPosition().subtract(MARK);
        out = fx.cover(WHITE);
        backdrop();
        out = fx.buffers.getBuffer(RenderType.entitySolid(WHITE));
        player(f, false);
        player(f, true);
        out = fx.cover(WHITE);
        for (int side = -1; side <= 1; side += 2) {
            var jaw = Barrage.jaw(f, side, Barrage.follow(f, side));
            head(jaw);
            if (dressed && f >= 1118) hoop(f, side);
        }
        for (var shot : Barrage.STREAM) {
            if (f < shot.release() || f >= shot.hit() + 9) continue;
            if (f < shot.hit()) cube(shot, f);
            if (!dressed) continue;
            double age = f - shot.hit();
            if (age >= -5) spill(shot.to(), age);
            if (age >= 0) impact(shot.to(), age);
        }
    }

    private void player(double f, boolean high) {
        boolean seated = high && f >= 1000;
        double stride = high || f < 1000 ? 0 : Math.sin(f * .43);
        Vec3 at =
                high
                        ? new Vec3(0, (seated ? 3.23 : .08) + .06 * Math.sin(f * .19), -7)
                        : new Vec3(Barrage.step(f), .04 * Math.abs(stride), 0);
        float yaw = high ? (float) (seated ? .55 * Math.sin(f * .09) : 0) : 2.65f;
        PoseStack pose = new PoseStack();
        Vec3 eye = at.subtract(fx.eye);
        pose.translate(eye.x, eye.y + 1.5, eye.z);
        pose.mulPose(new Quaternionf().rotationY(yaw));
        pose.scale(1, -1, -1);
        model.rightLeg.xRot = seated ? -1.3f : (float) stride * .36f;
        model.leftLeg.xRot = seated ? -.91f : -model.rightLeg.xRot;
        model.rightArm.xRot = high ? -.65f : .34f;
        model.leftArm.xRot = seated ? -1.1f : .24f;
        model.head.xRot = high ? .25f : -.24f;
        model.renderToBuffer(
                pose,
                out,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                high ? 0xff39274e : 0xff332655);
        out = fx.cover(WHITE);
        Frame body = Frame.of(at, -(float) Math.toDegrees(yaw));
        box(body, 0, 1.72, 0, .57, .47, .57, high ? INK : 0x641477);
        if (high) {
            for (int i = -7; i <= 7; i++)
                box(body, i * .18, .96, .5, .18, .06, .065, i % 2 == 0 ? EDGE : 0xf6ffff);
            for (int i = 0; i < 12; i++) {
                double a = i * .18;
                box(
                        body,
                        -1.32 + .85 * (1 - Math.cos(a)),
                        .96 - .86 * Math.sin(a),
                        .5,
                        .18,
                        .17,
                        .08,
                        0xf6ffff);
            }
        } else {
            box(body, 0, 1, -.25, .46, .67, .09, 0x166077);
            Frame sword = new Frame(body.point(.36f, .83f, 0), new Quaternionf().rotateZ(-.65f));
            box(sword, .51, 0, 0, 1.56, .072, .07, 0x9adeff);
        }
        out = fx.buffers.getBuffer(RenderType.entitySolid(WHITE));
    }

    private void head(Barrage.Jaw jaw) {
        Vec3 aim = jaw.target().subtract(jaw.pivot());
        Frame skull =
                new Frame(
                        jaw.pivot(),
                        new Quaternionf()
                                .rotationYXZ(
                                        (float) Math.atan2(aim.x, aim.z),
                                        (float) Math.atan2(-aim.y, aim.horizontalDistance()),
                                        0));
        box(skull, 0, .15, 0, .73, .49, .72, INK);
        box(skull, 0, .36, 0, .79, .13, .76, EDGE);
        Frame hinge =
                new Frame(
                        skull.point(0, -.09f, -.29f),
                        new Quaternionf(skull.turn()).rotateX((float) Math.toRadians(jaw.hinge())));
        box(hinge, 0, -.07, .33, .67, .17, .7, INK);
        box(hinge, 0, .015, .36, .51, .04, .56, 0xb79bda);
        for (int s = -1; s <= 1; s += 2) {
            box(skull, .19 * s, .1, .37, .1, .045, .04, 0x8166bd);
            box(skull, .24 * s, -.14, .31, .09, .17, .1, 0xecdbff);
            box(hinge, .19 * s, .06, .61, .09, .13, .09, 0xfffaff);
        }
    }

    private void cube(Barrage.Shot shot, double f) {
        float t = (float) (f - shot.release());
        Frame frame =
                new Frame(
                        shot.position(f),
                        new Quaternionf()
                                .rotationXYZ(
                                        t * .21f,
                                        (float) shot.release() + t * .14f,
                                        t * .09f * shot.side()));
        box(frame, 0, 0, 0, .54, .54, .54, 0xa88a60);
        for (int axis = 0; axis < 3; axis++) {
            Quaternionf turn = new Quaternionf(frame.turn());
            if (axis == 1) turn.rotateY(1.571f);
            if (axis == 2) turn.rotateX(1.571f);
            Frame face = new Frame(frame.at(), turn);
            for (int s = -1; s <= 1; s += 2) {
                int gold = axis == 2 ? 0xe3bd83 : 0xfff5c9;
                for (int i = -1; i <= 1; i++) {
                    box(face, i * .13, i * .17, s * .274, .25, .115, .014, gold);
                    box(face, -i * .19, i * .17, s * .275, .09, .08, .014, gold);
                }
            }
        }
    }

    private void hoop(double f, int side) {
        Vec3 center = Barrage.jaw(1155, side, Vec3.ZERO).pivot();
        double breakUp = ease(f, 1171, 1184);
        for (int i = 0; i < 155; i++) {
            double a = i * 2.4 + side * f * .065;
            double r = 1 + .18 * Math.sin(i * 71 + f * .13) + breakUp * .32;
            boolean mint = i % 5 == 0;
            double size = (mint ? .06 : .115) * (1 - breakUp);
            if (size <= 0) break;
            Vec3 p = center.add(r * Math.cos(a), r * Math.sin(a), .24 * Math.sin(i * 33));
            box(Frame.of(p, 0), 0, 0, 0, size, size, size, mint ? 0x8cffe8 : INK);
        }
        for (int i = 1; i <= 6; i++) {
            disc(center.add(0, 0, .63), .1 * i, 0, 0, 0xafffed, (float) (1 - breakUp) * .56f / i);
        }
        for (int i = 0; i < 18; i++) {
            double t = (i * .618 + f * .07) % 1;
            Vec3 p = center.add(-side * t * .91, .17 * Math.sin(i * 5), .48);
            disc(p, .16 * (1 - t), 0, 0, 0xb2ffea, (float) (1 - breakUp) * .64f);
        }
    }

    private void impact(Vec3 end, double age) {
        for (int i = 0; i < 3; i++) {
            double t = (age - i) / 7;
            if (t < 0 || t >= 1) continue;
            double radius = (.22 + .49 * Math.sqrt(t)) * (1 - .28 * i);
            Vec3 p = end.add(.52 * Math.sin(i * 4), t * .33 - i * .09, i * .15);
            disc(
                    p,
                    radius,
                    radius * ease(t, .035, .86),
                    t * t * 2.4,
                    0xfffdf5,
                    (float) (1 - ease(t, .7, 1)));
        }
    }

    private void disc(Vec3 p, double radius, double inner, double gap, int rgb, float alpha) {
        Vec3 right = new Vec3(0, 1, 0).cross(fx.eye.subtract(p)).normalize();
        for (int i = 0; i < 28; i++) {
            double a = gap + (Math.PI - gap) * i / 14, b = gap + (Math.PI - gap) * (i + 1) / 14;
            Vec3 u = right.scale(Math.sin(a)).add(0, -Math.cos(a), 0);
            Vec3 v = right.scale(Math.sin(b)).add(0, -Math.cos(b), 0);
            quad(
                    p.add(u.scale(inner)),
                    p.add(v.scale(inner)),
                    p.add(v.scale(radius)),
                    p.add(u.scale(radius)),
                    rgb,
                    alpha);
        }
    }

    private void spill(Vec3 p, double age) {
        double pulse = ease(age, -5, 0) * (1 - ease(age, 0, 8));
        for (int x = (int) Math.floor(p.x) - 2; x <= p.x + 2; x++) {
            for (int z = -1; z <= 3; z++) {
                BlockPos below = BlockPos.containing(MARK.add(x, -1, z));
                if (!fx.world.getBlockState(below).isCollisionShapeFullBlock(fx.world, below)
                        || !fx.world.getBlockState(below.above()).isAir()) continue;
                for (int i = 0; i < 16; i++) {
                    double a = x + i % 4 * .25, b = z + i / 4 * .25;
                    double d = Math.hypot(a + .125 - p.x, b + .125 - p.z);
                    if (d < 2.4)
                        tile(a, b, .25, .012, 0xffdfab, (float) (.81 * pulse * (1 - d / 2.4)));
                }
            }
        }
    }

    private void backdrop() {
        Frame wall = Frame.of(new Vec3(0, 0, -22), 0);
        box(wall, 0, 6, 0, 68, 36, .1, 0x663479);
        for (int i = 0; i < 68; i++) {
            double x = i - 34;
            int glow = (int) (27 + 24 * Math.sin(x * .57));
            int top = 0x773c8b + glow * 0x010101;
            Vec3 p = new Vec3(x, 0, -21.8);
            fx.cover(out, p, 0x482f61, 1, 0, 0);
            fx.cover(out, p.add(1, 0, 0), 0x482f61, 1, 1, 0);
            fx.cover(out, p.add(1, 19, 0), top, 1, 1, 1);
            fx.cover(out, p.add(0, 19, 0), top, 1, 0, 1);
        }
        for (int i = -8; i <= 8; i++) box(wall, i * 3.6, 8, 2, .95, 24, 1, 0x492f64);
        for (int x = -14; x < 14; x++) {
            for (int z = -22; z < 5; z++) {
                int c = (x + z) % 2 == 0 ? 0x644980 : 0x523969;
                tile(x, z, .984, .005, Math.abs(x) % 6 == 2 ? 0x977eb0 : c, 1);
            }
        }
    }

    private void tile(double x, double z, double w, double y, int color, float alpha) {
        Vec3 p = new Vec3(x, y, z);
        quad(p, p.add(w, 0, 0), p.add(w, 0, w), p.add(0, 0, w), color, alpha);
    }

    private void box(
            Frame frame,
            double x,
            double y,
            double z,
            double w,
            double h,
            double depth,
            int color) {
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++)
            v[i] =
                    frame.point(
                            (float) (x + ((i & 1) - .5) * w),
                            (float) (y + ((i >> 1 & 1) - .5) * h),
                            (float) (z + ((i >> 2) - .5) * depth));
        for (int i = 1; i <= 4; i *= 2) {
            int j = i == 4 ? 1 : i * 2, k = 7 - i - j;
            quad(v[0], v[j], v[j + k], v[k], color, 1);
            quad(v[i], v[i + j], v[7], v[i + k], color, 1);
        }
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, float alpha) {
        fx.cover(out, a, color, alpha, 0, 0);
        fx.cover(out, b, color, alpha, 0, 1);
        fx.cover(out, c, color, alpha, 1, 1);
        fx.cover(out, d, color, alpha, 1, 0);
    }
}
