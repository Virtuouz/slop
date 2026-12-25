package io.github.virtuouz.slop.armor.client.shell;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Layer;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Limb;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.joml.Matrix4f;

/** Draws our own armor on whoever wears it. */
public final class ShellRenderer implements ArmorRenderer {
    /** Farther than this only the outline is drawn, in blocks. */
    private static final double NEAR = 20;

    // Where a skirt hangs from the body, in pixels.
    private static final float BELT = 11;
    private static final float WAIST = 2;

    private static final List<List<Limb>> LIMBS =
            List.of(
                    List.of(Limb.HEAD),
                    List.of(Limb.BODY, Limb.RIGHT_ARM, Limb.LEFT_ARM),
                    List.of(Limb.BODY, Limb.RIGHT_LEG, Limb.LEFT_LEG, Limb.FRONT, Limb.BACK),
                    List.of(Limb.RIGHT_LEG, Limb.LEFT_LEG));

    // What a stack looks like is worked out once a tick, not in every frame.
    private static final Map<ItemStack, Known> KNOWN = new WeakHashMap<>();

    private ShellRenderer() {}

    private record Known(long tick, ShellModels.Look look) {}

    public static void register() {
        ShellModels.register();
        ArmorRenderer.register(new ShellRenderer(), Shells.PIECES.toArray(ShellArmor[]::new));
        ShellItemRenderer items = new ShellItemRenderer();
        for (ShellArmor piece : Shells.PIECES) {
            BuiltinItemRendererRegistry.INSTANCE.register(piece, items);
        }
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
            draw(pose, buffers, stack, look, item, light, stand, true, false, false);
        }
    }

    private static ShellModels.Look look(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        long now = level == null ? 0 : level.getGameTime();
        Known known = KNOWN.get(stack);
        if (known == null || known.tick != now) {
            ResourceLocation shell = ShellArmor.fit(stack).shell();
            ResourceLocation look =
                    level == null
                            ? shell
                            : Shells.shell(level.registryAccess(), shell)
                                    .map(found -> found.look())
                                    .orElse(shell);
            known = new Known(now, ShellModels.get(look, Math.max(1, Armor.tier(stack))));
            KNOWN.put(stack, known);
        }
        return known.look;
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
        boolean near =
                wearer.distanceToSqr(
                                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())
                        < NEAR * NEAR;
        boolean slim =
                wearer instanceof AbstractClientPlayer player
                        && player.getSkin().model() == PlayerSkin.Model.SLIM;
        boolean cape =
                wearer instanceof AbstractClientPlayer player
                                && player.getSkin().capeTexture() != null
                                && player.isModelPartShown(PlayerModelPart.CAPE)
                                && !player.isInvisible()
                        || wearer.isFallFlying();
        draw(pose, buffers, stack, look, item, light, model, near, slim, cape);
    }

    private static void draw(
            PoseStack pose,
            MultiBufferSource buffers,
            ItemStack stack,
            ShellModels.Look look,
            ShellArmor item,
            int light,
            HumanoidModel<?> model,
            boolean near,
            boolean slim,
            boolean cape) {
        int piece = Shells.PIECES.indexOf(item);
        Placed placed = new Placed(pose, model, piece);
        Layer shape = near ? Layer.NEAR : Layer.FAR;
        placed.draw(
                look.model(),
                shape,
                slim,
                cape,
                buffers.getBuffer(RenderType.armorCutoutNoCull(look.picture())),
                light);
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim != null && look.model().has(Layer.TRIM, piece)) {
            TextureAtlas atlas =
                    Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET);
            var picture =
                    atlas.getSprite(
                            TrimMap.inner(piece)
                                    ? trim.innerTexture(item.getMaterial())
                                    : trim.outerTexture(item.getMaterial()));
            placed.draw(
                    look.model(),
                    Layer.TRIM,
                    slim,
                    cape,
                    picture.wrap(
                            buffers.getBuffer(
                                    Sheets.armorTrimsSheet(trim.pattern().value().decal()))),
                    light);
        }
        if (stack.hasFoil()) {
            // Only on the large parts: on every splinter it is no more than noise.
            placed.draw(
                    look.model(),
                    Layer.FAR,
                    slim,
                    cape,
                    buffers.getBuffer(RenderType.armorEntityGlint()),
                    light);
        }
        if (look.model().has(Layer.GLOW, piece)) {
            placed.draw(
                    look.model(),
                    Layer.GLOW,
                    slim,
                    cape,
                    buffers.getBuffer(RenderType.eyes(look.glow())),
                    light);
        }
    }

    /** The limbs of one wearer in this frame, each with the levels of its bend. */
    private static final class Placed {
        private final int piece;
        private final List<Limb> limbs;
        private final PoseStack.Pose[][] poses;

        // Not in the inventory, and not when a shader looks from the sun: both draw without
        // perspective.
        private final boolean fromCamera = RenderSystem.getProjectionMatrix().m33() == 0;

        private Placed(PoseStack stack, HumanoidModel<?> model, int piece) {
            this.piece = piece;
            limbs = LIMBS.get(piece);
            poses = new PoseStack.Pose[limbs.size()][];
            for (int i = 0; i < poses.length; i++) {
                poses[i] = place(stack, model, limbs.get(i));
            }
        }

        private static ModelPart part(HumanoidModel<?> model, Limb limb) {
            return switch (limb) {
                case HEAD -> model.head;
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
                default -> model.body;
            };
        }

        private static PoseStack.Pose[] place(PoseStack stack, HumanoidModel<?> model, Limb limb) {
            ModelPart part = part(model, limb);
            stack.pushPose();
            if (model.young) {
                // As the game shrinks a baby's armor: the head less than the rest.
                boolean head = limb == Limb.HEAD;
                float size = head ? 0.75F : 0.5F;
                stack.scale(size, size, size);
                stack.translate(0, head ? 1 : 1.5F, 0);
            }
            part.translateAndRotate(stack);
            Matrix4f[] bend = limb == Limb.HEAD ? null : Bends.of(limb).read(part);
            boolean skirt = limb == Limb.FRONT || limb == Limb.BACK;
            if (skirt) {
                if (bend != null) {
                    stack.mulPose(bend[ShellModel.LEVELS - 1]);
                    bend = null;
                }
                hang(stack, model, limb == Limb.FRONT);
            }
            PoseStack.Pose[] levels = new PoseStack.Pose[ShellModel.LEVELS];
            for (int level = 0; level < levels.length; level++) {
                if (bend == null && level > 0) {
                    levels[level] = levels[0];
                    continue;
                }
                stack.pushPose();
                if (bend != null) {
                    stack.mulPose(bend[level]);
                }
                levels[level] = stack.last().copy();
                stack.popPose();
            }
            stack.popPose();
            return levels;
        }

        /** Cloth lies on whichever leg reaches further out. */
        private static void hang(PoseStack stack, HumanoidModel<?> model, boolean front) {
            float right = model.rightLeg.xRot - model.body.xRot;
            float left = model.leftLeg.xRot - model.body.xRot;
            float angle =
                    front
                            ? Math.min(0, Math.min(right, left))
                            : Math.max(0.05F, Math.max(right, left));
            stack.translate(0, BELT / 16, (front ? -WAIST : WAIST) / 16);
            stack.mulPose(Axis.XP.rotation(Math.clamp(angle, -2, 1.6F)));
        }

        private void draw(
                ShellModel shell,
                Layer layer,
                boolean slim,
                boolean cape,
                VertexConsumer out,
                int light) {
            for (int i = 0; i < poses.length; i++) {
                for (int level = 0; level < ShellModel.LEVELS; level++) {
                    PoseStack.Pose at = poses[i][level];
                    Limb limb = limbs.get(i);
                    shell.draw(layer, piece, limb, slim, false, level, at, out, light, fromCamera);
                    if (!cape) {
                        shell.draw(layer, piece, limb, slim, true, level, at, out, light, fromCamera);
                    }
                }
            }
        }
    }
}
