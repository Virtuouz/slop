package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.vigils.client.Drawing;
import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.client.fire.FlamePicture;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import io.github.virtuouz.slop.vigils.obol.Obol;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Black water opens below the traveler, who holds up the coin and sinks into it. In the water one
 * sees the ferryman come closer. Arriving is the same the other way around.
 */
final class WaterPicture implements JourneyPicture {
    // How deep the body goes, in pixels: up to the coin.
    private static final float DEEPEST = 38;
    private static final float EYES = 26;
    // The eyes never come closer to the ground than this, else they would see through it.
    private static final float LOWEST = 3;
    // From here on the traveler sees what is below.
    private static final float UNDER = EYES - 1.2F;
    // How far the eyes sink in a fight.
    private static final float IN_A_FIGHT = 7;
    // In ticks, after arriving.
    private static final double HIDDEN = 3;
    private static final double RISEN = 36;
    private static final double LOWERS_ARM = 52;
    private static final int COMES = 66;
    private static final int GOES = 22;
    private static final double FLASH = 6;
    private static final double CALMS = 10;
    // Drops this high would be large squares right before the traveler's own eyes.
    private static final float BEFORE_EYES = 15;
    private static final int[] DROPS = {0x576B8F, 0x33405C, 0x99B3DB};
    private static final float COIN = 0.36F;
    // How much smaller the coin is in one's own view, where it is close to the eye.
    private static final float OWN = 0.7F;

    private final ItemStack coin = new ItemStack(Obol.ITEM);
    private @Nullable Pool pool;
    // From 0 to 1: whether the view has to stay clear, as in a fight or while one waits.
    private float clear;
    private double clearedAt = -1;

    // How far it is

    private static float up(Showing now) {
        return Noise.step(HIDDEN, RISEN, now.age());
    }

    /** How deep the body is, in pixels. */
    private static float deep(Showing now) {
        return switch (now.stage()) {
            case CAME -> DEEPEST * (1 - up(now));
            case LEFT -> DEEPEST;
            default -> DEEPEST * (float) Math.pow(now.done(), 0.92);
        };
    }

    /** How far the coin is held up. */
    private static float lifts(Showing now) {
        return now.stage() == Stage.CAME
                ? 1 - Noise.step(RISEN, LOWERS_ARM, now.age())
                : Noise.step(0, 0.14, now.done());
    }

    private static float opens(Showing now) {
        return switch (now.stage()) {
            case CAME ->
                    Noise.step(-1, 4, now.age()) * (1 - Noise.step(COMES - 14, COMES, now.age()));
            case LEFT -> 1 - Noise.step(6, GOES - 2, now.age());
            default -> Noise.step(0, 0.11, now.done());
        };
    }

    /** How far the traveler's own eyes have sunk, in pixels. */
    private float eyes(Showing now) {
        float deep = deep(now);
        if (!now.goes()) {
            return deep;
        }
        double time = ClientJourneys.now();
        float wanted = now.isFighting() || now.waits() ? 1 : 0;
        if (clearedAt < 0) {
            clear = wanted;
        } else {
            float most = (float) ((time - clearedAt) / CALMS);
            clear += Math.clamp(wanted - clear, -most, most);
        }
        clearedAt = time;
        // Whoever is being hit sees by whom, until the very last second.
        float last = 1 - Noise.step(0, 20, now.left());
        float shallow = Noise.mix(Math.min(deep, IN_A_FIGHT), DEEPEST, last);
        return Noise.mix(deep, shallow, clear);
    }

    // The body

    @Override
    public boolean hides(Showing now) {
        return now.stage() == Stage.CAME && now.age() < HIDDEN;
    }

    @Override
    public boolean holds(Showing now) {
        return false;
    }

    @Override
    public float sinks(Showing now, Vec3 at) {
        // Whoever walks away at once doesn't do it below the ground.
        double away = now.stage() == Stage.CAME ? at.distanceTo(now.at()) : 0;
        return deep(now) / 16 * (1 - Noise.step(0.4, 1.2, away));
    }

    @Override
    public void pose(Showing now, PlayerModel<?> model) {
        float by = lifts(now);
        float sways = (float) Math.sin(ClientJourneys.now() * 0.1) * 3;
        turn(model.rightArm, by, -172, 6);
        turn(model.leftArm, by, -10, -14 - sways);
        model.head.xRot = Noise.mix(model.head.xRot, radians(10), by);
        for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
            leg.xRot *= 1 - by;
        }
        RestPicture.follow(model);
    }

    private static void turn(ModelPart arm, float by, float lifted, float outward) {
        arm.xRot = Noise.mix(arm.xRot, radians(lifted), by);
        arm.yRot = Noise.mix(arm.yRot, 0, by);
        arm.zRot = Noise.mix(arm.zRot, radians(outward), by);
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    @Override
    public void over(
            Showing now,
            AbstractClientPlayer player,
            PlayerModel<?> model,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (lifts(now) < 0.05F) {
            return;
        }
        stack.pushPose();
        model.rightArm.translateAndRotate(stack);
        stack.translate(-1 / 16F, 12.2F / 16, 0);
        coin(player, stack, buffers, light);
        stack.popPose();
    }

    private void coin(
            AbstractClientPlayer player, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.scale(COIN, COIN, COIN);
        Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                        coin,
                        ItemDisplayContext.NONE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        stack,
                        buffers,
                        player.level(),
                        0);
    }

    // The traveler's own view

    @Override
    public float lowers(Showing now, float eyeHeight) {
        return Math.min(eyes(now) / 16, eyeHeight - LOWEST / 16);
    }

    @Override
    public boolean arms(
            Showing now,
            AbstractClientPlayer player,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (hides(now) || eyes(now) > UNDER) {
            return true;
        }
        PlayerRenderer renderer =
                (PlayerRenderer)
                        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        ModelPart arm = renderer.getModel().rightArm;
        ModelPart sleeve = renderer.getModel().rightSleeve;
        float by = lifts(now);
        stack.pushPose();
        // Low at the right, where it hides nothing.
        stack.translate(0.06, -0.12 - 0.5 * (1 - by), 0);
        stack.mulPose(Axis.XP.rotationDegrees(20));
        stack.scale(-1, -1, 1);
        stack.translate(0, 0.275, 3.6 / 16);
        arm.resetPose();
        arm.visible = true;
        arm.x -= 1.4F;
        arm.y -= 1.6F;
        arm.z -= 2;
        arm.xRot = -radians(74);
        arm.zRot = -radians(4);
        sleeve.copyFrom(arm);
        sleeve.visible = true;
        VertexConsumer flesh =
                buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        arm.render(stack, flesh, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(stack, flesh, light, OverlayTexture.NO_OVERLAY);
        arm.translateAndRotate(stack);
        // Upright between the fingers, with its face to the eye.
        stack.translate(-1 / 16F, 11 / 16F, -(1 + 8 * COIN * OWN) / 16);
        stack.scale(OWN, OWN, OWN);
        stack.mulPose(Axis.XP.rotationDegrees(75));
        stack.mulPose(Axis.ZP.rotationDegrees(180));
        coin(player, stack, buffers, light);
        stack.popPose();
        return true;
    }

    @Override
    public void veil(Showing now, GuiGraphics graphics) {
        int wide = graphics.guiWidth();
        int high = graphics.guiHeight();
        if (now.stage() == Stage.CAME) {
            float wet = 1 - Noise.step(HIDDEN + 5, 26, now.age());
            graphics.fill(0, 0, wide, high, Math.round(wet * 255) << 24 | 0x070A12);
        } else {
            float eyes = eyes(now);
            if (eyes > UNDER) {
                float near = Math.clamp((eyes - UNDER) / (DEEPEST - UNDER), 0, 1);
                Depths.draw(graphics, near);
            } else if (eyes > EYES - 9) {
                line(graphics, (eyes - EYES + 9) / 7.8F);
            }
        }
        double hit = now.sinceHit();
        if (hit < FLASH) {
            boolean calm = Minecraft.getInstance().options.hideLightningFlash().get();
            int strong = (int) ((calm ? 40 : 70) * (1 - hit / FLASH));
            graphics.fill(0, 0, wide, high, strong << 24 | 0x96140A);
        }
    }

    /** The water climbs over the view, in steps as wide as those of the ash. */
    private static void line(GuiGraphics graphics, float by) {
        int wide = graphics.guiWidth();
        int high = graphics.guiHeight();
        int step = Math.max(3, wide / 80);
        double time = ClientJourneys.now() / 20;
        for (int x = 0, i = 0; x < wide; x += step, i++) {
            double wave = Math.sin(i * 0.35 + time * 5) * 0.02 * Math.min(1, by * 4);
            int top = high - (int) (high * (by * by * 1.06 + wave)) / step * step;
            if (top < high) {
                graphics.fill(x, top, x + step, high, 0xDC0A0E18);
                graphics.fill(x, top, x + step, top + step, 0xCC5C6C8C);
            }
        }
    }

    // What is around

    @Override
    public void surface(Showing now, PoseStack stack, MultiBufferSource buffers, Vec3 eye) {
        if (pool == null) {
            pool = new Pool();
        }
        float near =
                now.stage() == Stage.CAME
                        ? 0.4F * (1 - up(now))
                        : Noise.step(0.1, 0.75, now.done());
        float wild = (float) Math.max(0, 1 - now.sinceHit() / 20);
        pool.draw(
                now.level,
                now.at(),
                eye,
                new Pool.Look(
                        opens(now),
                        now.stage() == Stage.LEFT ? 1 : near,
                        wild,
                        stands(now, eye),
                        bright(now)),
                stack,
                buffers);
    }

    /**
     * Where the ferryman stands: wherever the traveler looks, and for all others on the far side,
     * past the traveler. So everybody sees him, and he looks at everybody.
     */
    private static float stands(Showing now, Vec3 eye) {
        double x = now.at().x - eye.x;
        double z = now.at().z - eye.z;
        return x * x + z * z < 1
                ? Minecraft.getInstance().gameRenderer.getMainCamera().getYRot()
                : (float) Math.toDegrees(Math.atan2(-x, z)) + 35;
    }

    private static float bright(Showing now) {
        BlockPos pos = BlockPos.containing(now.at().add(0, 0.5, 0));
        int block = now.level.getBrightness(LightLayer.BLOCK, pos);
        int sky = now.level.getBrightness(LightLayer.SKY, pos);
        return Math.clamp(Math.max(block, sky * now.level.getSkyDarken(1)) / 15F, 0, 1);
    }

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
        if (now.sinceHit() < 22) {
            splash(pose, out, right, up, (float) now.sinceHit() / 20, 110, 26, own, light);
        }
        if (now.stage() == Stage.LEFT && age < 16) {
            splash(pose, out, right, up, (float) age / 20, 24, 12, own, light);
        }
        if (now.stage() == Stage.CAME && age < 20) {
            splash(pose, out, right, up, (float) age / 20, 56, 16, own, light);
        }
        if (!own && now.stage() == Stage.CAME && age > 8 && age < COMES) {
            drip(now, pose, out, right, up, light);
        }
    }

    private static void drop(
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            float x,
            float y,
            float z,
            float half,
            int kind,
            int light) {
        Drawing.square(
                out,
                pose,
                x,
                y,
                z,
                right,
                up,
                half,
                0xFF000000 | DROPS[kind % DROPS.length],
                FlamePicture.WHITE_U,
                FlamePicture.WHITE_V,
                light);
    }

    /** Drops that fly out of the water. */
    private static void splash(
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            float age,
            int count,
            float speed,
            boolean own,
            int light) {
        for (int i = 0; i < count; i++) {
            double way = Noise.at(i, 11, 1) * 6.28;
            float far = 5 + speed * (0.4F + Noise.at(i, 11, 2)) * age;
            float high = 1 + speed * (0.8F + Noise.at(i, 11, 3) * 1.6F) * age - 60 * age * age;
            if (high < 0.2F || own && high > BEFORE_EYES && far < 16) {
                continue;
            }
            float half = (0.6F + Noise.at(i, 11, 4) * 0.9F) * Math.clamp(2.2F - age * 2, 0, 1) / 32;
            drop(
                    pose,
                    out,
                    right,
                    up,
                    (float) Math.cos(way) * far / 16,
                    high / 16,
                    (float) Math.sin(way) * far / 16,
                    half,
                    i,
                    light);
        }
    }

    /** Water runs off whoever comes out of it. */
    private static void drip(
            Showing now,
            PoseStack.Pose pose,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            int light) {
        double time = ClientJourneys.now() / 20;
        float sunk = deep(now);
        for (int i = 0; i < 44; i++) {
            double life = time / 0.7 + i / 44.0;
            int turn = (int) Math.floor(life);
            float age = (float) (life - turn) * 0.7F;
            double way = Noise.at(i, turn, 1) * 6.28;
            float high = 8 + Noise.at(i, turn, 2) * 14 - sunk - 60 * age * age;
            if (high > 0.5F) {
                drop(
                        pose,
                        out,
                        right,
                        up,
                        (float) Math.cos(way) * 5 / 16,
                        high / 16,
                        (float) Math.sin(way) * 3.5F / 16,
                        (0.35F + Noise.at(i, turn, 3) * 0.5F) / 32,
                        i,
                        light);
            }
        }
    }

    @Override
    public int lasts(Showing now) {
        return now.stage() == Stage.CAME ? COMES : GOES;
    }

    @Override
    public void close(Showing now) {
        if (pool != null) {
            Pool old = pool;
            pool = null;
            RenderSystem.recordRenderCall(old::close);
        }
    }
}
