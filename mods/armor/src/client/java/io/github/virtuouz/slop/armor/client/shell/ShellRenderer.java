package io.github.virtuouz.slop.armor.client.shell;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Layer;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Limb;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.client.look.LookClock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** Draws our own armor on whoever wears it. */
public final class ShellRenderer implements ArmorRenderer {
    /** Farther than this only the outline is drawn, in blocks. */
    private static final double NEAR = 20;

    /** How many wearers are drawn in full. In a larger crowd the farther ones get the outline. */
    private static final int FULL = 8;

    // As the game draws them.
    private static final List<EquipmentSlot> ORDER =
            List.of(
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET,
                    EquipmentSlot.HEAD);

    // Where a skirt hangs from the body, in pixels.
    private static final float BELT = 11;
    private static final float WAIST = 2;

    private static final List<List<Limb>> LIMBS =
            List.of(
                    List.of(Limb.HEAD),
                    List.of(Limb.BODY, Limb.RIGHT_ARM, Limb.LEFT_ARM),
                    List.of(Limb.BODY, Limb.RIGHT_LEG, Limb.LEFT_LEG, Limb.FRONT, Limb.BACK),
                    List.of(Limb.RIGHT_LEG, Limb.LEFT_LEG));

    // What a stack looks like is worked out twice a second, not in every frame. A changed piece is
    // another stack, so it shows at once.
    private static final int KEEP = 10;
    private static final long PULSE = 7000;
    private static final Map<ItemStack, Known> KNOWN = new WeakHashMap<>();

    private static final List<Double> DISTANCES = new ArrayList<>();
    private static double nearSquared = NEAR * NEAR;
    @Nullable private static Worn worn;

    private ShellRenderer() {}

    /**
     * @param tint of a metal without a look of its own, else white
     */
    private record Known(long tick, @Nullable ShellModels.Look look, int tint) {}

    public static void register() {
        ShellModels.register();
        WorldRenderEvents.START.register(context -> count());
        ArmorRenderer.register(new ShellRenderer(), Shells.PIECES.toArray(ShellArmor[]::new));
        ShellItemRenderer items = new ShellItemRenderer();
        for (ShellArmor piece : Shells.PIECES) {
            BuiltinItemRendererRegistry.INSTANCE.register(piece, items);
        }
    }

    /** Before each frame: who was in the last one tells who may be drawn in full. */
    private static void count() {
        DISTANCES.sort(null);
        nearSquared =
                Math.min(
                        NEAR * NEAR,
                        DISTANCES.size() > FULL ? DISTANCES.get(FULL) : Double.MAX_VALUE);
        DISTANCES.clear();
        worn = null;
    }

    /** Draws a piece that nobody wears. */
    static void item(
            PoseStack pose,
            MultiBufferSource buffers,
            ItemStack stack,
            ShellArmor item,
            int light,
            HumanoidModel<?> stand) {
        ShellModels.Look look = look(stack);
        if (look != null) {
            Worn alone = new Worn(null, pose, stand, true, false, false);
            alone.draw(buffers, stack, look, item, light);
            alone.glow(buffers, light);
        }
    }

    @Nullable
    static ShellModels.Look look(ItemStack stack) {
        return known(stack).look;
    }

    private static Known known(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        Known known = KNOWN.get(stack);
        if (known == null || Math.abs(now - known.tick) >= KEEP) {
            Fit fit = ShellArmor.fit(stack);
            ResourceLocation look =
                    level == null
                            ? fit.shell().orElse(Fit.DEFAULT.shell().orElseThrow())
                            : Shells.look(level.registryAccess(), fit);
            int form = level == null ? Rarity.PLAINEST : Armor.form(stack, level.registryAccess());
            int tint =
                    level == null
                            ? -1
                            : fit.parts()
                                    .flatMap(parts ->
                                            Shells.material(
                                                    level.registryAccess(), parts.material()))
                                    .flatMap(ShellMaterial::color)
                                    .map(color -> FastColor.ARGB32.opaque(color.getValue()))
                                    .orElse(-1);
            known = new Known(now, ShellModels.get(look, form), tint);
            KNOWN.put(stack, known);
        }
        return known;
    }

    @Override
    public void render(
            PoseStack pose,
            MultiBufferSource buffers,
            ItemStack stack,
            LivingEntity wearer,
            EquipmentSlot slot,
            int light,
            HumanoidModel<LivingEntity> model) {
        if (!(stack.getItem() instanceof ShellArmor item) || item.getEquipmentSlot() != slot) {
            return;
        }
        ShellModels.Look look = look(stack);
        if (look == null) {
            return;
        }
        int turn = ORDER.indexOf(slot);
        if (worn == null || worn.wearer != wearer || worn.turn >= turn) {
            worn = wear(pose, wearer, model);
        }
        worn.turn = turn;
        worn.draw(buffers, stack, look, item, light);
        // Together at the end: every change between two pictures costs.
        if (ORDER.subList(turn + 1, ORDER.size()).stream()
                .noneMatch(next -> wearer.getItemBySlot(next).getItem() instanceof ShellArmor)) {
            worn.glow(buffers, light);
            worn = null;
        }
    }

    /** Draw shell pieces on a player whose joints have already been solved in world space. */
    public static void segmented(
            AbstractClientPlayer wearer,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            PoseStack.Pose head,
            PoseStack.Pose body,
            PoseStack.Pose front,
            PoseStack.Pose back,
            PoseStack.Pose[] rightArm,
            PoseStack.Pose[] leftArm,
            PoseStack.Pose[] rightLeg,
            PoseStack.Pose[] leftLeg) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(wearer);
        if (!(renderer
                instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer player))
            return;
        Worn rig = wear(pose, wearer, player.getModel());
        rig.limbs.put(Limb.HEAD, rigid(head));
        rig.limbs.put(Limb.BODY, rigid(body));
        rig.limbs.put(Limb.FRONT, rigid(front));
        rig.limbs.put(Limb.BACK, rigid(back));
        rig.limbs.put(Limb.RIGHT_ARM, rightArm);
        rig.limbs.put(Limb.LEFT_ARM, leftArm);
        rig.limbs.put(Limb.RIGHT_LEG, rightLeg);
        rig.limbs.put(Limb.LEFT_LEG, leftLeg);
        for (var slot : ORDER) {
            var stack = wearer.getItemBySlot(slot);
            if (stack.getItem() instanceof ShellArmor armor && armor.getEquipmentSlot() == slot) {
                var style = look(stack);
                if (style != null) rig.draw(buffers, stack, style, armor, light);
            }
        }
        rig.glow(buffers, light);
    }

    private static PoseStack.Pose[] rigid(PoseStack.Pose part) {
        var levels = new PoseStack.Pose[ShellModel.LEVELS];
        java.util.Arrays.fill(levels, part);
        return levels;
    }

    private static Worn wear(PoseStack pose, LivingEntity wearer, HumanoidModel<?> model) {
        double distance =
                wearer.distanceToSqr(
                        Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        DISTANCES.add(distance);
        boolean slim = false;
        boolean cape = wearer.isFallFlying();
        if (wearer instanceof AbstractClientPlayer player) {
            PlayerSkin skin = player.getSkin();
            slim = skin.model() == PlayerSkin.Model.SLIM;
            cape |=
                    skin.capeTexture() != null
                            && player.isModelPartShown(PlayerModelPart.CAPE)
                            && !player.isInvisible();
        }
        return new Worn(wearer, pose, model, distance < nearSquared, slim, cape);
    }

    /** A breath every seven seconds, never darker than three quarters. */
    private static int pulse() {
        double turn = (LookClock.millis() % PULSE) * 2 * Math.PI / PULSE;
        float bright = 0.875F + 0.125F * (float) Math.sin(turn);
        return FastColor.ARGB32.colorFromFloat(1, bright, bright, bright);
    }

    /** One wearer in this frame. The pieces share where the limbs are and how they bend. */
    private static final class Worn {
        @Nullable private final LivingEntity wearer;
        private final PoseStack pose;
        private final HumanoidModel<?> model;
        private final boolean near;
        private final boolean slim;
        private final boolean cape;
        // Not in the inventory, and not when a shader looks from the sun: both draw without
        // perspective.
        private final boolean fromCamera = RenderSystem.getProjectionMatrix().m33() == 0;
        private final Map<Limb, PoseStack.Pose[]> limbs = new EnumMap<>(Limb.class);
        private final List<Glow> glows = new ArrayList<>();
        private int turn = -1;

        private record Glow(ShellModels.Look look, int piece) {}

        private Worn(
                @Nullable LivingEntity wearer,
                PoseStack pose,
                HumanoidModel<?> model,
                boolean near,
                boolean slim,
                boolean cape) {
            this.wearer = wearer;
            this.pose = pose;
            this.model = model;
            this.near = near;
            this.slim = slim;
            this.cape = cape;
        }

        private void draw(
                MultiBufferSource buffers,
                ItemStack stack,
                ShellModels.Look look,
                ShellArmor item,
                int light) {
            int piece = Shells.PIECES.indexOf(item);
            RenderType whole = RenderType.armorCutoutNoCull(look.picture());
            // Here and not only in the glow: that lies behind this picture, which the game draws a
            // little nearer to the eye.
            int shine = look.model().pulses() ? pulse() : -1;
            layer(
                    look,
                    near ? Layer.NEAR : Layer.FAR,
                    piece,
                    buffers.getBuffer(whole),
                    light,
                    known(stack).tint,
                    shine);
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim != null && look.model().has(Layer.TRIM, piece)) {
                TextureAtlas atlas =
                        Minecraft.getInstance()
                                .getModelManager()
                                .getAtlas(Sheets.ARMOR_TRIMS_SHEET);
                var picture =
                        atlas.getSprite(
                                TrimMap.inner(piece)
                                        ? trim.innerTexture(item.getMaterial())
                                        : trim.outerTexture(item.getMaterial()));
                RenderType type = Sheets.armorTrimsSheet(trim.pattern().value().decal());
                layer(
                        look,
                        Layer.TRIM,
                        piece,
                        picture.wrap(buffers.getBuffer(type)),
                        light,
                        -1,
                        -1);
            }
            if (stack.hasFoil()) {
                // Only on the large parts: on every splinter it is no more than noise.
                RenderType type = RenderType.armorEntityGlint();
                layer(look, Layer.FAR, piece, buffers.getBuffer(type), light, -1, -1);
            }
            if (look.model().has(Layer.GLOW, piece)) {
                glows.add(new Glow(look, piece));
            }
        }

        private void glow(MultiBufferSource buffers, int light) {
            for (Glow glow : glows) {
                RenderType type = RenderType.eyes(glow.look.glow());
                int color = glow.look.model().pulses() ? pulse() : -1;
                layer(glow.look, Layer.GLOW, glow.piece, buffers.getBuffer(type), light, -1, color);
            }
        }

        private void layer(
                ShellModels.Look look,
                Layer layer,
                int piece,
                VertexConsumer out,
                int light,
                int metal,
                int color) {
            Embers.of(wearer == null ? 0 : wearer.getId());
            for (Limb limb : LIMBS.get(piece)) {
                PoseStack.Pose[] levels = limbs.computeIfAbsent(limb, this::place);
                look.model()
                        .draw(
                                layer,
                                piece,
                                limb,
                                slim,
                                false,
                                levels,
                                out,
                                light,
                                metal,
                                color,
                                fromCamera);
                if (!cape) {
                    look.model()
                            .draw(
                                    layer,
                                    piece,
                                    limb,
                                    slim,
                                    true,
                                    levels,
                                    out,
                                    light,
                                    metal,
                                    color,
                                    fromCamera);
                }
            }
        }

        private ModelPart part(Limb limb) {
            return switch (limb) {
                case HEAD -> model.head;
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
                default -> model.body;
            };
        }

        private PoseStack.Pose[] place(Limb limb) {
            ModelPart part = part(limb);
            pose.pushPose();
            if (model.young) {
                // As the game shrinks a baby's armor: the head less than the rest.
                boolean head = limb == Limb.HEAD;
                float size = head ? 0.75F : 0.5F;
                pose.scale(size, size, size);
                pose.translate(0, head ? 1 : 1.5F, 0);
            }
            part.translateAndRotate(pose);
            Bends bends = Bends.of(limb);
            Matrix4f[] bend = bends == null ? null : bends.read(part);
            if (limb == Limb.FRONT || limb == Limb.BACK) {
                Matrix4f[] waist = Bends.waist().read(part);
                if (waist != null) {
                    pose.mulPose(waist[ShellModel.LEVELS - 1]);
                }
                hang(limb == Limb.FRONT);
            }
            PoseStack.Pose[] levels = new PoseStack.Pose[ShellModel.LEVELS];
            for (int level = 0; level < levels.length; level++) {
                if (bend == null && level > 0) {
                    levels[level] = levels[0];
                    continue;
                }
                pose.pushPose();
                if (bend != null) {
                    pose.mulPose(bend[level]);
                }
                levels[level] = pose.last().copy();
                pose.popPose();
            }
            pose.popPose();
            return levels;
        }

        /** Cloth lies on whichever leg reaches further out. */
        private void hang(boolean front) {
            float right = model.rightLeg.xRot - model.body.xRot;
            float left = model.leftLeg.xRot - model.body.xRot;
            float angle =
                    front
                            ? Math.min(0, Math.min(right, left))
                            : Math.max(0.05F, Math.max(right, left));
            pose.translate(0, BELT / 16, (front ? -WAIST : WAIST) / 16);
            pose.mulPose(Axis.XP.rotation(Math.clamp(angle, -2, 1.6F)));
        }
    }
}
