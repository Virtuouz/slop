package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.vigils.client.Drawing;
import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.client.fire.FireRenderer;
import io.github.virtuouz.slop.vigils.client.fire.FlamePicture;
import io.github.virtuouz.slop.vigils.client.fire.Keeper;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Stone climbs from the feet while the traveler bows, until it breaks into flakes that fly into the
 * fire. Arriving is the same the other way around.
 */
final class AshPicture implements JourneyPicture {
    // In ticks: how long the flakes fly, when the body is whole, when the stone has fallen off.
    // Pieces this high, in pixels, would be large squares right before the traveler's own eyes.
    private static final float BEFORE_EYES = 15;
    // How far the ash may close in a fight.
    private static final double FIGHT_VEIL = 0.2;
    private static final double FLIES = 18;
    private static final double WHOLE = 14;
    private static final double FALLS_FROM = 19;
    private static final double FALLS_TO = 48;
    private static final double FLASH = 6;
    // The stone has to be past the top of the hood at the end.
    private static final double TOP = 1.1;

    private static final int[] HOT = {0xFFD973, 0xFF8C2E, 0xD94514};
    private static final int[] GREY = {0x6B665E, 0x4D4745, 0x8C8578};
    private static final List<Flake> FLAKES = flakes();

    /** A piece of the body: where it is, in pixels from the soles, and two numbers by chance. */
    private record Flake(float x, float y, float z, float a, float b) {}

    private @Nullable StoneSkin skin;

    private static List<Flake> flakes() {
        List<Flake> all = new ArrayList<>();
        // Width, height and depth, and the left, lower, front corner of each part of the body.
        int[][] parts = {
            {8, 8, 8, -4, 24, -4},
            {8, 12, 4, -4, 12, -2},
            {4, 12, 4, 4, 12, -2},
            {4, 12, 4, -8, 12, -2},
            {4, 12, 4, 0, 0, -2},
            {4, 12, 4, -4, 0, -2}
        };
        for (int p = 0; p < parts.length; p++) {
            int[] part = parts[p];
            for (int i = 0; i < part[0] * part[1]; i++) {
                all.add(
                        new Flake(
                                part[3] + Noise.at(i, p, 1) * part[0],
                                part[4] + Noise.at(i, p, 2) * part[1],
                                part[5] + Noise.at(i, p, 3) * part[2],
                                Noise.at(i, p, 4),
                                Noise.at(i, p, 5)));
            }
        }
        return List.copyOf(all);
    }

    /** How much of the way back to flesh is done on arriving. */
    private static float thaws(Showing now) {
        return Noise.step(FALLS_FROM, FALLS_TO, now.age());
    }

    /** How high the stone is. */
    private static double front(Showing now) {
        return switch (now.stage()) {
            case CAME -> TOP * (1 - thaws(now));
            case LEFT -> TOP;
            default -> TOP * now.done();
        };
    }

    private static float bows(Showing now) {
        double done = now.stage() == Stage.CAME ? 1 - thaws(now) : now.done();
        return Noise.step(0, 0.81, done);
    }

    /** In a fight the traveler's own arms stay low, as they would hide the enemy. */
    private static float ownBow(Showing now) {
        return bows(now) * (1 - 0.9F * now.fight());
    }

    @Override
    public boolean hides(Showing now) {
        return now.stage() == Stage.CAME && now.age() < WHOLE;
    }

    @Override
    public boolean holds(Showing now) {
        return false;
    }

    @Override
    public void pose(Showing now, PlayerModel<?> model) {
        float by = bows(now);
        // Straight ahead, else the hood would look away from its robe.
        model.head.yRot *= 1 - by;
        model.head.xRot = Noise.mix(model.head.xRot, radians(30), by);
        arm(model.rightArm, by, 62, -27);
        arm(model.leftArm, by, 62, 27);
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
            leg.xRot *= 1 - by;
        }
        RestPicture.follow(model);
    }

    private static void arm(ModelPart arm, float by, float lifted, float inward) {
        arm.xRot = Noise.mix(arm.xRot, -radians(lifted), by);
        arm.yRot = Noise.mix(arm.yRot, 0, by);
        arm.zRot = Noise.mix(arm.zRot, radians(inward), by);
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private StoneSkin skin(Showing now, AbstractClientPlayer player) {
        if (skin == null) {
            skin = new StoneSkin(player);
        }
        skin.paint(front(now), (int) ClientJourneys.now());
        return skin;
    }

    @Override
    public void over(
            Showing now,
            AbstractClientPlayer player,
            PlayerModel<?> model,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (front(now) <= 0) {
            return;
        }
        StoneSkin stone = skin(now, player);
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0);
        model.renderToBuffer(
                stack,
                buffers.getBuffer(RenderType.entityCutoutNoCull(stone.skinId)),
                light,
                overlay);
        Robe.draw(
                model,
                stack,
                buffers.getBuffer(RenderType.entityCutoutNoCull(stone.robeId)),
                light,
                false);
    }

    @Override
    public boolean arms(
            Showing now,
            AbstractClientPlayer player,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (hides(now)) {
            return true;
        }
        PlayerRenderer renderer =
                (PlayerRenderer)
                        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        float by = ownBow(now);
        stack.pushPose();
        // Looks down on the arms, as if the head were bowed.
        stack.mulPose(Axis.XP.rotationDegrees(20 + 15 * by));
        stack.scale(-1, -1, 1);
        // The eye is 28.4 pixels above the soles and a little before the neck.
        stack.translate(0, 0.275, 3.6 / 16);
        ownArm(model.rightArm, model.rightSleeve, by, -1);
        ownArm(model.leftArm, model.leftSleeve, by, 1);
        VertexConsumer flesh =
                buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        arms(model, stack, flesh, light);
        if (front(now) > 0) {
            StoneSkin stone = skin(now, player);
            arms(
                    model,
                    stack,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(stone.skinId)),
                    light);
            Robe.draw(
                    model,
                    stack,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(stone.robeId)),
                    light,
                    true);
        }
        stack.popPose();
        return true;
    }

    private static void ownArm(ModelPart arm, ModelPart sleeve, float by, int side) {
        arm.resetPose();
        arm.visible = true;
        arm.x += side * 0.6F * -1;
        arm.y -= 2.6F;
        arm.z -= 2;
        arm.xRot = -radians(60 + 16 * by);
        arm.zRot = side * radians(6 + 20 * by);
        sleeve.copyFrom(arm);
        sleeve.visible = true;
    }

    private static void arms(PlayerModel<?> model, PoseStack stack, VertexConsumer out, int light) {
        for (ModelPart part :
                new ModelPart[] {
                    model.rightArm, model.rightSleeve, model.leftArm, model.leftSleeve
                }) {
            part.render(stack, out, light, OverlayTexture.NO_OVERLAY);
        }
    }

    @Override
    public float view(Showing now) {
        return 1 - 0.2F * ownBow(now);
    }

    // The traveler's own view

    @Override
    public void veil(Showing now, GuiGraphics graphics) {
        double closed;
        if (now.stage() == Stage.CAME) {
            closed = 1 - Noise.step(11, 38, now.age());
        } else {
            closed = Math.pow(Math.clamp((now.done() - 0.15) / 0.85, 0, 1), 1.25) * 0.96;
            // Whoever is being hit sees by whom, until the very last second.
            double last = now.goes() ? 1 - Noise.step(0, 20, now.left()) : 0;
            double most = FIGHT_VEIL + (0.96 - FIGHT_VEIL) * last;
            closed -= Math.max(0, closed - most) * now.fight();
        }
        AshVeil.draw(graphics, closed);
        double hit = now.sinceHit();
        if (hit < FLASH) {
            boolean calm = Minecraft.getInstance().options.hideLightningFlash().get();
            int strong = (int) ((calm ? 40 : 70) * (1 - hit / FLASH));
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), strong << 24 | 0x96140A);
        }
    }

    @Override
    public void close(Showing now) {
        if (skin != null) {
            StoneSkin old = skin;
            skin = null;
            RenderSystem.recordRenderCall(old::close);
        }
    }

    @Override
    public int lasts(Showing now) {
        return (int) (now.stage() == Stage.CAME ? FALLS_TO : FLIES);
    }

    @Override
    public float flare(Showing now) {
        double age = now.age();
        return switch (now.stage()) {
            case LEFT -> age < FLIES ? 0.6F * (float) Math.sin(age / FLIES * Math.PI) : 0;
            case CAME -> 0.55F * (1 - Noise.step(0, WHOLE, age));
            default -> 0;
        };
    }

    // What flies around

    @Override
    public void around(
            Showing now,
            PoseStack stack,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            boolean own,
            int light) {
        PoseStack.Pose pose = stack.last();
        double age = now.age();
        if (now.stage() == Stage.LEFT && age < FLIES) {
            fly(now, pose, out, right, up, (float) (age / FLIES), light);
        } else if (now.stage() == Stage.CAME && age < WHOLE + 2 && !own) {
            fly(now, pose, out, right, up, (float) Math.max(0, 1 - age / WHOLE), light);
        }
        double front = front(now);
        boolean falls = now.stage() == Stage.CAME && age > FALLS_FROM;
        boolean stopped = now.stage() == Stage.STOPPED;
        if (front > 0.02 && front < 1.04 && !hides(now)) {
            crumbs(now, pose, out, right, up, front, falls || stopped ? 40 : 14, own, light);
        }
        if (now.sinceHit() < 22) {
            burst(now, pose, out, right, up, (float) now.sinceHit() / 20, own, light);
        }
    }

    /** By 0 the pieces are the body, by 1 they are in the fire. */
    private static void fly(
            Showing now,
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            float by,
            int light) {
        Vector3f fire = fire(now);
        double turned = Math.toRadians(180 - now.yaw());
        float sin = (float) Math.sin(turned);
        float cos = (float) Math.cos(turned);
        for (int i = 0; i < FLAKES.size(); i++) {
            Flake flake = FLAKES.get(i);
            float way = Math.clamp(by * 1.7F - flake.a * 0.7F, 0, 1);
            if (way >= 1) {
                continue;
            }
            float soft = way * way * (3 - 2 * way);
            float whirl = 6.28F * flake.a + way * 5;
            float swing = (float) Math.sin(way * Math.PI) / 16;
            float x = (flake.x * cos + flake.z * sin) / 17;
            float z = (flake.z * cos - flake.x * sin) / 17;
            boolean hot = flake.b < 0.12F + way * 0.4F;
            Drawing.square(
                    out,
                    pose,
                    Noise.mix(x, fire.x, soft) + (float) Math.cos(whirl) * 7 * swing,
                    Noise.mix(flake.y / 17, fire.y + 0.2F, soft) + swing * (8 + 12 * flake.b),
                    Noise.mix(z, fire.z, soft) + (float) Math.sin(whirl) * 7 * swing,
                    right,
                    up,
                    (0.55F + flake.a * 0.75F) * (1.15F - way * 0.6F) / 32,
                    0xFF000000 | (hot ? HOT : GREY)[i % 3],
                    FlamePicture.WHITE_U,
                    FlamePicture.WHITE_V,
                    hot ? Drawing.BRIGHT : light);
        }
    }

    /** Where the flame is, seen from where the player stands. */
    private static Vector3f fire(Showing now) {
        Vec3 way = now.focus().subtract(now.at());
        Vector3f fire = way.toVector3f();
        BlockState state = now.level.getBlockState(BlockPos.containing(now.focus()));
        if (state.is(Vigil.BLOCK)) {
            fire.add(
                    new Vector3f(Keeper.get().fire)
                            .rotateY(FireRenderer.turn(state.getValue(Vigil.FACING))));
        }
        return fire;
    }

    /** Small pieces that break off where the stone ends. */
    private static void crumbs(
            Showing now,
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            double front,
            int count,
            boolean own,
            int light) {
        double time = ClientJourneys.now() / 20;
        for (int i = 0; i < count; i++) {
            double life = time / 0.9 + (double) i / count;
            int turn = (int) Math.floor(life);
            float age = (float) (life - turn) * 0.9F;
            double way = Noise.at(i, turn, 1) * 6.28;
            float far = (3.5F + Noise.at(i, turn, 2) * 2 + age * 7) / 16;
            float high =
                    (float) Math.min(front, 1) * 33
                            + 1
                            + 8 * age * Noise.at(i, turn, 3)
                            - 55 * age * age;
            if (own && high > BEFORE_EYES) {
                continue;
            }
            boolean hot = Noise.at(i, turn, 4) < 0.4F && age < 0.5F;
            Drawing.square(
                    out,
                    pose,
                    (float) Math.cos(way) * far,
                    Math.max(0.3F, high) / 16,
                    (float) Math.sin(way) * far * 0.8F,
                    right,
                    up,
                    (0.5F + Noise.at(i, turn, 5) * 0.7F) / 32,
                    0xFF000000 | (hot ? HOT : GREY)[i % 3],
                    FlamePicture.WHITE_U,
                    FlamePicture.WHITE_V,
                    hot ? Drawing.BRIGHT : light);
        }
    }

    /** A blow knocks stone off. */
    private static void burst(
            Showing now,
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            float age,
            boolean own,
            int light) {
        for (int i = 0; i < 70; i++) {
            double way = Noise.at(i, 7, 1) * 6.28;
            float far = (3 + 20 * (0.4F + Noise.at(i, 7, 2)) * age) / 16;
            float high = 20 + 20 * (0.5F + Noise.at(i, 7, 3) * 1.3F) * age - 60 * age * age;
            if (own && high > BEFORE_EYES && far < 1) {
                continue;
            }
            boolean hot = Noise.at(i, 7, 4) < 0.45F;
            float half = (0.6F + Noise.at(i, 7, 5) * 0.9F) * Math.clamp(2.2F - age * 2, 0, 1) / 32;
            Drawing.square(
                    out,
                    pose,
                    (float) Math.cos(way) * far,
                    Math.max(0.25F, high) / 16,
                    (float) Math.sin(way) * far,
                    right,
                    up,
                    half,
                    0xFF000000 | (hot ? HOT : GREY)[i % 3],
                    FlamePicture.WHITE_U,
                    FlamePicture.WHITE_V,
                    hot ? Drawing.BRIGHT : light);
        }
    }
}
