package io.github.virtuouz.slop.vigils.client.fire;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.core.client.look.LookClock;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.client.Drawing;
import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.fire.Stance;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.VigilEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What moves at a campfire: flames, coals, sparks and smoke, and the keeper while it stirs. */
public final class FireRenderer implements BlockEntityRenderer<VigilEntity> {
    private static final ResourceLocation STONE = SlopVigils.id("textures/block/campfire.png");
    private static final int STONE_WIDTH = 256;
    private static final int STONE_HEIGHT = 128;
    // Farther away nobody can tell a spark from a pixel.
    private static final double CLOSE = 32;
    private static final int FARTHEST = 96;
    private static final float PIXEL = 0.625F / 16;
    // Where the tongues stand beside each other, and how far before the fire's middle.
    private static final float[] ASIDE = {0, -0.3F, 0.3F, 0.04F};
    private static final float[] BEFORE = {0.6F, 1.4F, 1.9F, 2.4F};
    private static final int WIDEST = 11;

    private static final int[] SPARKS = {0xFFFFD98A, 0xFFFF9A3C, 0xFFE0561A};
    private static final float SPARK_LIFE = 1.7F;
    private static final float SMOKE_LIFE = 3.4F;

    @Override
    public void render(
            VigilEntity vigil,
            float partialTick,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        BlockState state = vigil.getBlockState();
        if (!state.is(Vigil.BLOCK) || vigil.getLevel() == null) {
            return;
        }
        BlockPos pos = vigil.getBlockPos();
        Stance stance = state.getValue(Vigil.STANCE);
        boolean moving = state.getValue(Vigil.MOVING);
        float done =
                moving
                        ? Math.clamp(
                                (vigil.getLevel().getGameTime() - vigil.since() + partialTick)
                                        / Stance.MOVES,
                                0,
                                1)
                        : 1;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vector3f from =
                new Vector3f(
                        (float) (eye.x - pos.getX() - 0.5),
                        (float) (eye.y - pos.getY()),
                        (float) (eye.z - pos.getZ() - 0.5));
        float turned = turn(state.getValue(Vigil.FACING));
        stack.pushPose();
        stack.translate(0.5, 0, 0.5);
        stack.mulPose(Axis.YP.rotation(turned));
        draw(
                stack,
                buffers,
                light,
                moving ? vigil.from() : stance,
                stance,
                done,
                moving,
                // As the keeper sees it.
                from.rotateY(-turned),
                (int) (pos.asLong() * 31 >>> 7 & 1023),
                1 + ClientJourneys.flare(pos),
                eye.distanceToSqr(Vec3.atCenterOf(pos)) < CLOSE * CLOSE);
        stack.popPose();
    }

    @Override
    public int getViewDistance() {
        return FARTHEST;
    }

    /** How far the keeper is turned that looks north, as the art does, if it isn't. */
    public static float turn(Direction facing) {
        return (float) Math.toRadians(180 - facing.toYRot());
    }

    private static float power(Stance stance) {
        return switch (stance) {
            case OPEN -> FlamePicture.POWERS[0];
            case CLOSED -> FlamePicture.POWERS[1];
            case OUT -> 0;
        };
    }

    /**
     * Draws one, with its floor's middle where the stack is.
     *
     * @param body whether the keeper too, which else is a part of the land
     * @param eye where the viewer is
     * @param seed so that no two burn alike
     * @param flare how much stronger than usual it burns
     * @param close whether sparks and smoke are worth it
     */
    static void draw(
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            Stance from,
            Stance to,
            float done,
            boolean body,
            Vector3f eye,
            int seed,
            float flare,
            boolean close) {
        Matrix4f[] limbs = Keeper.get().limbs(from, to, done);
        if (body) {
            VertexConsumer stone = buffers.getBuffer(RenderType.entityCutoutNoCull(STONE));
            for (Keeper.Face face : Keeper.get().faces) {
                body(stone, stack.last(), face, limbs[face.limb()], from, to, done, light);
            }
        }
        float power = Noise.mix(power(from), power(to), done);
        if (power <= 0.02F && !close) {
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(FlamePicture.get()));
        PoseStack.Pose pose = stack.last();
        if (power > 0.02F) {
            boolean open = power > 0.7F;
            for (Keeper.Face face : Keeper.get().faces) {
                if (face.embers() != null) {
                    coals(out, pose, face, limbs[face.limb()], open ? 0 : 1);
                }
            }
            flames(out, pose, eye, power * flare, open ? 0 : 1, seed);
        }
        if (close) {
            double time = LookClock.millis() / 1000 % 10000 + seed * 0.37;
            if (power > 0.02F) {
                sparks(out, pose, eye, power * flare, time, seed);
            }
            smoke(
                    buffers.getBuffer(RenderType.entityTranslucent(FlamePicture.get())),
                    pose,
                    eye,
                    power,
                    time,
                    seed,
                    light);
        }
    }

    private static void body(
            VertexConsumer out,
            PoseStack.Pose pose,
            Keeper.Face face,
            Matrix4f limb,
            Stance from,
            Stance to,
            float done,
            int light) {
        Vector3f at = new Vector3f();
        for (int i = 0; i < 4; i++) {
            corner(face, limb, i, at);
            int color =
                    Noise.mixColor(
                            face.colors()[from.ordinal()][i], face.colors()[to.ordinal()][i], done);
            Drawing.corner(
                    out,
                    pose,
                    at.x,
                    at.y,
                    at.z,
                    0xFF000000 | color,
                    face.uv()[i * 2] / STONE_WIDTH,
                    face.uv()[i * 2 + 1] / STONE_HEIGHT,
                    light);
        }
    }

    private static void corner(Keeper.Face face, Matrix4f limb, int i, Vector3f at) {
        at.set(face.corners()[i * 3], face.corners()[i * 3 + 1], face.corners()[i * 3 + 2]);
        limb.transformPosition(at);
    }

    /** They lie a hair over the ash that is a part of the land. */
    private static void coals(
            VertexConsumer out, PoseStack.Pose pose, Keeper.Face face, Matrix4f limb, int power) {
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        corner(face, limb, 0, a);
        corner(face, limb, 1, b);
        corner(face, limb, 2, c);
        Vector3f over = b.sub(a).cross(c.sub(a)).normalize(0.004F);
        Vector3f at = new Vector3f();
        for (int i = 0; i < 4; i++) {
            corner(face, limb, i, at);
            Drawing.corner(
                    out,
                    pose,
                    at.x + over.x,
                    at.y + over.y,
                    at.z + over.z,
                    0xFFFFFFFF,
                    (FlamePicture.COALS_X + face.embers()[i * 2]) / FlamePicture.WIDTH,
                    (face.embers()[i * 2 + 1] + power * FlamePicture.COALS_HEIGHT)
                            / FlamePicture.HEIGHT,
                    Drawing.BRIGHT);
        }
    }

    private static void flames(
            VertexConsumer out,
            PoseStack.Pose pose,
            Vector3f eye,
            float power,
            int picture,
            int seed) {
        Vector3f foot = Keeper.get().fire;
        float dx = eye.x - foot.x;
        float dz = eye.z - foot.z;
        float far = Math.max(0.01F, (float) Math.hypot(dx, dz));
        dx /= far;
        dz /= far;
        int row = seed % FlamePicture.VARIANTS * FlamePicture.CELL_HEIGHT;
        for (int i = 0; i < FlamePicture.TONGUES; i++) {
            float painted = FlamePicture.POWERS[picture];
            int wide = FlamePicture.width(i, painted);
            int high = FlamePicture.height(i, painted);
            float half = wide * PIXEL / 2 * (0.55F + 0.45F * power) / (0.55F + 0.45F * painted);
            float tall = high * PIXEL * (0.3F + 0.7F * power) / (0.3F + 0.7F * painted);
            float aside = ASIDE[i] * WIDEST * PIXEL * (0.55F + 0.45F * power);
            float before = BEFORE[i] / 16;
            float x = foot.x + dz * aside + dx * before;
            float z = foot.z - dx * aside + dz * before;
            float y = foot.y - PIXEL;
            float left = (float) FlamePicture.cellX(i, picture) / FlamePicture.WIDTH;
            float right = left + (float) wide / FlamePicture.WIDTH;
            float top = (float) row / FlamePicture.HEIGHT;
            float bottom = top + (float) high / FlamePicture.HEIGHT;
            float sx = dz * half;
            float sz = -dx * half;
            int white = 0xFFFFFFFF;
            int bright = Drawing.BRIGHT;
            Drawing.corner(out, pose, x - sx, y, z - sz, white, left, bottom, bright);
            Drawing.corner(out, pose, x + sx, y, z + sz, white, right, bottom, bright);
            Drawing.corner(out, pose, x + sx, y + tall, z + sz, white, right, top, bright);
            Drawing.corner(out, pose, x - sx, y + tall, z - sz, white, left, top, bright);
        }
    }

    private static void sparks(
            VertexConsumer out,
            PoseStack.Pose pose,
            Vector3f eye,
            float power,
            double time,
            int seed) {
        Vector3f foot = Keeper.get().fire;
        Vector3f right = new Vector3f();
        Vector3f up = new Vector3f();
        facing(eye, foot, right, up);
        int count = Math.round(4 + 9 * power);
        for (int i = 0; i < count; i++) {
            double life = time / SPARK_LIFE + (double) i / count;
            int turn = (int) Math.floor(life);
            float age = (float) (life - turn);
            float a = Noise.at(i, turn, seed);
            float b = Noise.at(i, turn, seed + 1);
            float x = foot.x + ((a - 0.5F) * 6 + (float) Math.sin(age * 7 + i) * 2 * age) / 16;
            float z = foot.z + ((b - 0.5F) * 6 + (float) Math.cos(age * 6 + i) * 2 * age) / 16;
            float y = foot.y + (2 + (20 + 16 * power) * age * (0.6F + 0.6F * b)) / 16;
            float half = PIXEL * 0.45F * (1 - age * age);
            Drawing.square(
                    out,
                    pose,
                    x,
                    y,
                    z,
                    right,
                    up,
                    half,
                    SPARKS[Math.min(2, (int) (age * 3))],
                    FlamePicture.WHITE_U,
                    FlamePicture.WHITE_V,
                    Drawing.BRIGHT);
        }
    }

    private static void smoke(
            VertexConsumer out,
            PoseStack.Pose pose,
            Vector3f eye,
            float power,
            double time,
            int seed,
            int light) {
        boolean burns = power > 0.05F;
        Vector3f foot = new Vector3f(Keeper.get().fire);
        foot.y += burns ? 14 * PIXEL * 0.75F * power : 0;
        Vector3f right = new Vector3f();
        Vector3f up = new Vector3f();
        facing(eye, foot, right, up);
        int count = burns ? 9 : 14;
        for (int i = 0; i < count; i++) {
            double life = time / SMOKE_LIFE + (double) i / count;
            int turn = (int) Math.floor(life);
            float age = (float) (life - turn);
            float a = Noise.at(i, turn, seed + 5);
            float b = Noise.at(i, turn, seed + 6);
            float drift = burns ? 5 : 3;
            float x =
                    foot.x
                            + ((a - 0.5F) * 2
                                            + (float) Math.sin(age * 5 + i * 0.7 + time * 0.4)
                                                    * drift
                                                    * age
                                                    * 0.6F
                                            + drift * age * age)
                                    / 16;
            float z = foot.z + ((b - 0.5F) * 2 + (float) Math.cos(age * 4 + i) * 2 * age) / 16;
            float y = foot.y + (burns ? 34 : 40) * (float) Math.pow(age, 0.85) / 16;
            float half = (burns ? 1 : 0.8F) * (0.6F + age * 1.3F) * (0.7F + a * 0.6F) / 16;
            float strong = 0.3F * Math.min(1, age * 7) * (1 - age) * (0.7F + 0.5F * b);
            Drawing.square(
                    out,
                    pose,
                    x,
                    y,
                    z,
                    right,
                    up,
                    half,
                    Math.round(strong * 255) << 24 | 0x8A8688,
                    FlamePicture.WHITE_U,
                    FlamePicture.WHITE_V,
                    light);
        }
    }

    /** Which way is right and up for an eye that looks at a point. */
    private static void facing(Vector3f eye, Vector3f at, Vector3f right, Vector3f up) {
        Vector3f back = new Vector3f(eye).sub(at).normalize();
        right.set(back.z, 0, -back.x);
        if (right.lengthSquared() < 0.0001F) {
            right.set(1, 0, 0);
        }
        right.normalize();
        up.set(back).cross(right);
    }
}
