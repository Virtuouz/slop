package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.FlightTrack.rad;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

final class FlightDrawing {
    private static final ResourceLocation SOLID =
            ResourceLocation.fromNamespaceAndPath("slop_testbed", "flight/solid");
    private static final int NIGHT = 0x100d21;
    private static final int INDIGO = 0x282042;
    private static final int BONE = 0xafa6d1;
    private final PlayerModel<Player> model;
    private final FlightTrack track;
    private final List<Vec3[]> springs;
    private final FxDraw fx = new FxDraw();
    private VertexConsumer solid;

    FlightDrawing(FlightTrack track) {
        this.track = track;
        springs = track.followers().stream().map(track::bake).toList();
        Minecraft game = Minecraft.getInstance();
        model = new PlayerModel<>(game.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        DynamicTexture texture = new DynamicTexture(1, 1, true);
        texture.getPixels().setPixelRGBA(0, 0, -1);
        texture.upload();
        game.getTextureManager().register(SOLID, texture);
    }

    void draw(WorldRenderContext context, Vec3 mark, double f) {
        fx.buffers = context.consumers();
        fx.eye = context.camera().getPosition().subtract(mark);
        solid = fx.buffers.getBuffer(RenderType.entitySolid(SOLID));
        figure(f);
        for (int i = 0; i < springs.size(); i++) {
            Vec3[] path = springs.get(i);
            int index = Math.min((int) (2 * f), path.length - 2);
            Vec3 at = path[index].lerp(path[index + 1], 2 * f - index);
            follower(track.followers().get(i), at, f);
        }
        var weapon = track.weapon(f);
        Frame shaft = new Frame(weapon.grip(), weapon.turn());
        box(shaft, 0, 0, 0, 3.05, .075, .075, NIGHT);
        for (int i = -7; i <= 7; i++) {
            if (i != 0) box(shaft, i * .194, 0, 0, .143, .088, .088, i % 3 == 0 ? BONE : 0xfaffff);
        }
        box(shaft, -1.48, 0, 0, .28, .14, .14, INDIGO);
        box(shaft, 1.46, 0, 0, .32, .21, .17, INDIGO);
        for (int i = 0; i < FlightTrack.Weapon.PIECES; i++) {
            Vec3 start = weapon.edge(i), end = weapon.edge(i + 1);
            double width = .18 - .012 * i;
            segment(start, end, width, .1, 0xf6ffff);
        }
        trail(f);
    }

    private void figure(double f) {
        var actor = track.actor(f);
        Frame chest = new Frame(actor.point(0, .75, 0), actor.turn());
        part(chest, model.body, NIGHT);
        Frame face = new Frame(chest.at(), new Quaternionf(actor.turn()).rotateX(rad(-14)));
        part(face, model.head, 0x17122c);
        for (int row = 0; row < 4; row++) {
            box(chest, 0, -.22 - row * .095, .134, .32 - row * .04, .04, .035, BONE);
        }
        for (int side : new int[] {-1, 1}) {
            boolean right = side < 0;
            box(face, .108 * side, .215, .26, .106, .056, .03, right ? 0xff245f : 0xf1ffff);
            Frame horn =
                    new Frame(
                            face.point(.19f * side, .44f, -.1f),
                            new Quaternionf(face.turn())
                                    .rotateZ(rad(-side * 18))
                                    .rotateX(rad(-18)));
            box(horn, 0, .1, 0, .11, .32, .13, NIGHT);
            box(horn, 0, .28, 0, .055, .15, .07, INDIGO);
            Frame arm = new Frame(actor.point(side * .3125, .625, 0), actor.arm(right));
            part(arm, right ? model.rightArm : model.leftArm, INDIGO);
            box(arm, side * .06, .035, 0, .34, .25, .35, NIGHT);
            box(arm, side * .03, -.44, 0, .28, .055, .28, BONE);
            Frame leg =
                    new Frame(
                            actor.point(side * .125, 0, 0),
                            new Quaternionf(actor.turn())
                                    .rotateZ(rad(9 * side))
                                    .rotateX(rad(right ? actor.knee() : actor.otherKnee())));
            part(leg, right ? model.rightLeg : model.leftLeg, INDIGO);
            box(leg, 0, -.36, .121, .16, .14, .035, BONE);
            box(leg, 0, -.65, .025, .27, .2, .32, NIGHT);
            box(leg, 0, -.58, .025, .28, .032, .33, BONE);
            // The back strips lag the waist, even during a stationary turn.
            Vec3 hem = actor.point(side * .19, .33, -.15);
            for (int i = 1; i <= 5; i++) {
                Vec3 next =
                        track.actor(Math.max(0, f - i * .59))
                                .point(
                                        side * (.19 + i * .05),
                                        .33 - i * .16,
                                        -.16 - i * .08 + .06 * Math.sin(f * .2 + i + side));
                segment(hem, next, .19, .08, i % 2 == 0 ? INDIGO : NIGHT);
                hem = next;
            }
        }
    }

    private void follower(FlightTrack.Follower plan, Vec3 at, double f) {
        double nod = Math.sin(f * .21 + plan.phase());
        double s = plan.size();
        Frame jaw =
                new Frame(
                        at,
                        new Quaternionf()
                                .rotationYXZ(
                                        rad(
                                                track.actor(Math.max(0, f - 3)).yaw()
                                                        - plan.side() * 13),
                                        rad(9 + nod * 14),
                                        rad(nod * 8)));
        box(jaw, 0, .12 * s, 0, s, .65 * s, s, NIGHT);
        box(jaw, 0, .33 * s, 0, s * 1.04, .28 * s, s * 1.04, INDIGO);
        box(jaw, 0, -.41 * s, .03 * s, .87 * s, .19 * s, .85 * s, INDIGO);
        for (int side : new int[] {-1, 1}) {
            box(jaw, side * .28 * s, -.25 * s, .4 * s, .1 * s, .16 * s, .12 * s, BONE);
            box(jaw, side * .22 * s, .01 * s, .51 * s, .17 * s, .04 * s, .03 * s, 0x796db5);
        }
    }

    private void trail(double f) {
        VertexConsumer out = fx.cover(SOLID);
        var tip = track.weapon(f);
        for (int i = 1; i <= 24; i++) {
            var prior = track.weapon(Math.max(0, f - i * .2));
            float alpha =
                    (float) Math.min(.72, prior.edge(5).distanceTo(tip.edge(5)) * 2)
                            * (1 - i / 25f);
            for (int j = 0; j < 10; j += 2) {
                int color = j == 0 ? 0xfff7ed : j % 4 == 0 ? 0x8195ff : 0x261956;
                fx.cover(out, tip.edge(j), color, alpha, 0, 0);
                fx.cover(out, tip.edge(j + 2), color, alpha, 0, 1);
                fx.cover(out, prior.edge(j + 2), color, alpha, 1, 1);
                fx.cover(out, prior.edge(j), color, alpha, 1, 0);
            }
            tip = prior;
        }
    }

    private void segment(Vec3 start, Vec3 end, double width, double depth, int color) {
        Vec3 d = end.subtract(start);
        if (d.lengthSqr() < 1e-9) return;
        Frame frame =
                new Frame(
                        start.lerp(end, .5),
                        new Quaternionf()
                                .rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z));
        box(frame, 0, 0, 0, width, d.length() + .035, depth, color);
    }

    private void part(Frame frame, ModelPart part, int color) {
        PoseStack pose = pose(frame);
        pose.scale(1, -1, -1);
        part.setPos(0, 0, 0);
        part.render(
                pose,
                solid,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                color | 0xff000000);
    }

    private PoseStack pose(Frame frame) {
        PoseStack pose = new PoseStack();
        Vec3 p = frame.at().subtract(fx.eye);
        pose.translate(p.x, p.y, p.z);
        pose.mulPose(frame.turn());
        return pose;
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
        PoseStack pose = pose(frame);
        pose.translate(x, y + h * .5, z);
        pose.scale((float) (2 * w), (float) (2 * h), (float) (2 * depth));
        model.head.render(
                pose,
                solid,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                color | 0xff000000);
    }
}
