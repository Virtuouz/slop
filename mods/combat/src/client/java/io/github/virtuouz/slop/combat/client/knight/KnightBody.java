package io.github.virtuouz.slop.combat.client.knight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class KnightBody {
    private KnightBody() {}

    private static final Map<LivingEntity, KnightPlayback> players = new WeakHashMap<>();

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                KnightCue.TYPE,
                (m, context) -> {
                    if (context.player().level().getEntity(m.actor())
                            instanceof AbstractClientPlayer p) {
                        if (m.clip().equals("Ram"))
                            io.github.virtuouz.slop.combat.client.WallEdge.ram(
                                    p, KnightMotion.at("Ram", 0).points()[16]);
                        if (m.damage() > 0)
                            io.github.virtuouz.slop.combat.client.WallEdge.impact(p);
                        if (m.clip().equals("Shield-Drop"))
                            io.github.virtuouz.slop.combat.client.ShieldFrames.drop(p, m.tempo());
                        players.computeIfAbsent(p, k -> new KnightPlayback())
                                .cue(
                                        m,
                                        p.tickCount
                                                + (double)
                                                        Minecraft.getInstance()
                                                                .getTimer()
                                                                .getGameTimeDeltaPartialTick(true));
                    }
                });
    }

    public record Preview(String clip, double tick) {}

    public static java.util.function.Supplier<Preview> preview;
    public static double steps;
    public static int support;
    public static long drawNanos;
    public static java.util.function.BiConsumer<Preview, KnightMotion.Pose> probe;

    private static ModelPart.Cube box(int u, int v, int width, int height, int depth) {
        return cube(u, v, width, height, depth, 0, 64, false);
    }

    private static ModelPart.Cube cube(
            int u,
            int v,
            int width,
            int height,
            int depth,
            float pad,
            int textureHeight,
            boolean mirror) {
        return new ModelPart.Cube(
                u,
                v,
                -width / 2f,
                0,
                -depth / 2f,
                width,
                height,
                depth,
                pad,
                pad,
                pad,
                mirror,
                64,
                textureHeight,
                EnumSet.allOf(Direction.class));
    }

    // Segment UVs continue down the original sleeve and trouser strips.
    private record Pair(ModelPart.Cube upper, ModelPart.Cube lower) {
        Pair(int u, int v, int width, float pad, int size, boolean mirror) {
            this(
                    cube(u, v, width, 6, 4, pad, size, mirror),
                    cube(u, v + 6, width, 6, 4, pad, size, mirror));
        }

        void draw(Skin skin, Vec3[] a, Quaternionf[] q, int i) {
            int j = 6 + (i >= 11 ? 4 : 0) + (i == 7 || i == 14 ? 2 : 0);
            skin.limb(upper, a[i], a[i + 1], q[j]);
            skin.limb(lower, a[i + 1], a[i + 2], q[j + 1]);
        }
    }

    private static final ModelPart.Cube[] soles = {
        cube(0, 10, 4, 2, 4, 0, 64, false), cube(16, 58, 4, 2, 4, 0, 64, false)
    };

    private static final ModelPart.Cube HEAD = box(0, 0, 8, 8, 8),
            TORSO = box(16, 16, 8, 12, 4),
            HAT = cube(32, 0, 8, 8, 8, .5f, 64, false),
            JACKET = cube(16, 32, 8, 12, 4, .25f, 64, false),
            HELMET = cube(0, 0, 8, 8, 8, 1, 32, false),
            CHEST = cube(16, 16, 8, 12, 4, 1, 32, false),
            WAIST = cube(16, 16, 8, 12, 4, .5f, 32, false),
            CAPE = cube(0, 0, 10, 16, 1, 0, 32, false);
    private static final Pair[] ARM = new Pair[4],
            SLEEVE = new Pair[4],
            LEG = new Pair[2],
            PANTS = new Pair[2],
            PLATE = new Pair[2],
            GREAVE = new Pair[2],
            SHOE = new Pair[2];

    static {
        for (int k = 0; k < 2; k++) {
            boolean left = k == 1;
            LEG[k] = new Pair(left ? 16 : 0, left ? 48 : 16, 4, 0, 64, false);
            PANTS[k] = new Pair(0, left ? 48 : 32, 4, .25f, 64, false);
            PLATE[k] = new Pair(40, 16, 4, 1, 32, left);
            GREAVE[k] = new Pair(0, 16, 4, .5f, 32, left);
            SHOE[k] = new Pair(0, 16, 4, 1, 32, left);
            for (int slim = 0; slim <= 1; slim++) {
                ARM[k + 2 * slim] =
                        new Pair(left ? 32 : 40, left ? 48 : 16, 4 - slim, 0, 64, false);
                SLEEVE[k + 2 * slim] =
                        new Pair(left ? 48 : 40, left ? 48 : 32, 4 - slim, .25f, 64, false);
            }
        }
    }

    private record Skin(PoseStack stack, VertexConsumer out, int light, int color) {
        void part(ModelPart.Cube cube, Vec3 a, Quaternionf q, float length) {
            stack.pushPose();
            stack.translate(a.x, a.y, a.z);
            stack.mulPose(q);
            stack.scale(1, -length, -1);
            cube.compile(stack.last(), out, light, OverlayTexture.NO_OVERLAY, color);
            stack.popPose();
        }

        void limb(ModelPart.Cube cube, Vec3 a, Vec3 b, Quaternionf orientation) {
            part(cube, a, orientation, (float) (a.distanceTo(b) + .056) * 16 / 6);
        }
    }

    private static void armorPart(
            EquipmentSlot slot, Skin metal, Vec3 crown, Vec3[] a, Quaternionf[] q, float height) {
        if (slot == EquipmentSlot.HEAD) metal.part(HELMET, crown, q[0], 1);
        if (slot == EquipmentSlot.CHEST) metal.part(CHEST, a[1], q[1], height);
        if (slot == EquipmentSlot.LEGS) metal.part(WAIST, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            if (slot == EquipmentSlot.CHEST) PLATE[k].draw(metal, a, q, arm);
            if (slot == EquipmentSlot.LEGS) GREAVE[k].draw(metal, a, q, arm + 3);
            if (slot == EquipmentSlot.FEET) SHOE[k].draw(metal, a, q, arm + 3);
        }
    }

    public static boolean render(
            LivingEntity entity,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (!(entity instanceof AbstractClientPlayer p)
                || !ShieldRules.equipped(p)
                || p.isPassenger()
                || p.isSwimming()
                || p.isFallFlying()
                || p.isInvisible()
                || !p.isAlive()) return false;

        boolean measure = probe != null && p == Minecraft.getInstance().player;
        long started = measure ? System.nanoTime() : 0;
        float yaw = (float) -Math.toRadians(p.getViewYRot(partial));
        var playback = players.computeIfAbsent(p, k -> new KnightPlayback());
        var take = preview == null || p != Minecraft.getInstance().player ? null : preview.get();
        var pose =
                take == null
                        ? playback.sample(p, partial, yaw)
                        : KnightMotion.at(take.clip, take.tick);
        pose = pose.oriented();
        var q = pose.rotations();
        var a = pose.points();
        stack.pushPose();
        stack.mulPose(new Quaternionf().rotationY(yaw));
        boolean left = p.getMainArm() == HumanoidArm.LEFT;
        if (left) stack.scale(-1, 1, 1);
        var skin =
                new Skin(
                        stack,
                        buffers.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture())),
                        light,
                        -1);
        var crown = a[3].add(new Vec3(q[0].transform(0, .49f, 0, new org.joml.Vector3f())));
        float height = (float) a[1].distanceTo(a[0]) / .75f;
        skin.part(HEAD, crown, q[0], 1);
        skin.part(TORSO, a[1], q[1], height);
        if (p.isModelPartShown(PlayerModelPart.HAT)) skin.part(HAT, crown, q[0], 1);
        if (p.isModelPartShown(PlayerModelPart.JACKET)) skin.part(JACKET, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            int side = left ? 1 - k : k;
            int model = side + (p.getSkin().model() == PlayerSkin.Model.SLIM ? 2 : 0);
            ARM[model].draw(skin, a, q, arm);
            LEG[side].draw(skin, a, q, arm + 3);
            skin.part(
                    soles[side],
                    a[arm + 5].add(0, Footwork.ANKLE, 0),
                    q[k + 4],
                    (float) (16 * Footwork.ANKLE));
            if (p.isModelPartShown(
                    side == 0 ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE))
                SLEEVE[model].draw(skin, a, q, arm);
            if (p.isModelPartShown(
                    side == 0 ? PlayerModelPart.RIGHT_PANTS_LEG : PlayerModelPart.LEFT_PANTS_LEG))
                PANTS[side].draw(skin, a, q, arm + 3);
        }

        for (var slot :
                new EquipmentSlot[] {
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                }) {
            var item = p.getItemBySlot(slot);
            if (!(item.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot)
                continue;
            for (var layer : armor.getMaterial().value().layers()) {
                var type = RenderType.armorCutoutNoCull(layer.texture(slot == EquipmentSlot.LEGS));
                int tint =
                        layer.dyeable()
                                ? 0xff000000 | DyedItemColor.getOrDefault(item, 0xa06540)
                                : -1;
                var metal =
                        new Skin(
                                stack,
                                ItemRenderer.getArmorFoilBuffer(buffers, type, item.hasFoil()),
                                light,
                                tint);
                armorPart(slot, metal, crown, a, q, height);
            }
            var trim = item.get(DataComponents.TRIM);
            if (trim != null) {
                var atlas =
                        Minecraft.getInstance()
                                .getModelManager()
                                .getAtlas(Sheets.ARMOR_TRIMS_SHEET);
                var sprite =
                        atlas.getSprite(
                                slot == EquipmentSlot.LEGS
                                        ? trim.innerTexture(armor.getMaterial())
                                        : trim.outerTexture(armor.getMaterial()));
                var sheet = Sheets.armorTrimsSheet(trim.pattern().value().decal());
                armorPart(
                        slot,
                        new Skin(stack, sprite.wrap(buffers.getBuffer(sheet)), light, -1),
                        crown,
                        a,
                        q,
                        height);
            }
        }
        var cape = p.getSkin().capeTexture();
        if (cape != null
                && p.isModelPartShown(PlayerModelPart.CAPE)
                && !p.getItemBySlot(EquipmentSlot.CHEST)
                        .is(net.minecraft.world.item.Items.ELYTRA)) {
            var cloth =
                    new Skin(
                            stack,
                            buffers.getBuffer(RenderType.entityCutoutNoCull(cape)),
                            light,
                            -1);
            var neck = a[1].add(new Vec3(q[1].transform(0, 0, -.24f, new org.joml.Vector3f())));
            float trail = (float) Math.min(.85, .18 + p.getDeltaMovement().horizontalDistance());
            cloth.part(CAPE, neck, new Quaternionf(q[1]).rotateX(trail), 1);
        }

        var sword = p.getMainHandItem();
        var context = ItemDisplayContext.NONE;
        var grip = ItemGrip.of(p, sword, context, false);
        stack.pushPose();
        stack.translate(a[6].x, a[6].y, a[6].z);
        stack.mulPose(q[2]);
        stack.mulPose(grip.turn(new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)));
        float scale = 1.17F / grip.length();
        stack.scale(.75f * scale, scale, scale);
        stack.translate(-grip.grip().x, -grip.grip().y, -grip.grip().z);
        var items = Minecraft.getInstance().getItemRenderer();
        items.renderStatic(
                p,
                sword,
                context,
                false,
                stack,
                buffers,
                p.level(),
                light,
                OverlayTexture.NO_OVERLAY,
                p.getId());
        stack.popPose();
        stack.translate(a[17].x, a[17].y, a[17].z);
        stack.mulPose(q[3]);
        stack.scale(.988F * 16 / 12, 1.31F * 16 / 22, 1);
        stack.translate(.5, .5, .5 - 1.5 / 16);
        items.renderStatic(
                p,
                p.getOffhandItem(),
                context,
                false,
                stack,
                buffers,
                p.level(),
                light,
                OverlayTexture.NO_OVERLAY,
                p.getId());
        stack.popPose();
        if (measure) {
            drawNanos = System.nanoTime() - started;
            steps = playback.steps();
            support = playback.support();
            probe.accept(
                    take == null ? playback.phase(p.tickCount + (double) partial) : take, pose);
        }
        return true;
    }
}
