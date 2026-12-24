package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/** Draws what the mob holds, and a raid captain's banner, at the bones made for them. */
final class HeldLayer extends BlockAndItemGeoLayer<BossAnimations> {
    private static final float BLOCK = 0.5F;

    private final BossRenderer renderer;
    private final LookSpec look;
    // Looked up for every bone of every mob, so the answers are made once.
    private final Map<String, LookSpec.Anchor> own =
            Map.of(
                    "item_right", new LookSpec.Anchor("item_right", 0, 0, 0),
                    "item_left", new LookSpec.Anchor("item_left", 0, 0, 0),
                    "banner", new LookSpec.Anchor("banner", 0, 0, 0),
                    "carried_block", new LookSpec.Anchor("carried_block", 0, 0, 0));

    HeldLayer(BossRenderer renderer, LookSpec look) {
        super(renderer);
        this.renderer = renderer;
        this.look = look;
    }

    /** The place of this thing at this bone, or null if it goes elsewhere. */
    private LookSpec.Anchor at(GeoBone bone, String thing) {
        if (bone.getName().equals(thing)) {
            return own.get(thing);
        }
        LookSpec.Anchor anchor = look.anchors().get(thing);
        // A model with the right bone doesn't need the stand-in.
        return anchor != null
                        && bone.getName().equals(anchor.bone())
                        && renderer.getGeoModel().getBone(thing).isEmpty()
                ? anchor
                : null;
    }

    @Override
    protected ItemStack getStackForBone(GeoBone bone, BossAnimations boss) {
        Mob mob = renderer.getCurrentEntity();
        // A witch's potion is in no hand in the normal game. Her looks drink with the right one.
        boolean leftHanded = mob.isLeftHanded() && !(mob instanceof Witch);
        LookSpec.Anchor right = at(bone, "item_right");
        if (right != null) {
            return drawn(leftHanded ? mob.getOffhandItem() : mob.getMainHandItem());
        }
        if (at(bone, "item_left") != null) {
            return drawn(leftHanded ? mob.getMainHandItem() : mob.getOffhandItem());
        }
        if (at(bone, "banner") != null) {
            // Only a banner: the looks have heads of their own, so nothing else is worn.
            ItemStack worn = mob.getItemBySlot(EquipmentSlot.HEAD);
            return worn.getItem() instanceof BannerItem ? worn : null;
        }
        return null;
    }

    /** Nothing if the model has bones of its own that show while this is held. */
    private ItemStack drawn(ItemStack stack) {
        if (look.parts().isEmpty()) {
            return stack;
        }
        LookSpec.Part part = look.parts().get(MobStates.holding(stack));
        return part == null || part.show().isEmpty() ? stack : null;
    }

    @Override
    protected BlockState getBlockForBone(GeoBone bone, BossAnimations boss) {
        return renderer.getCurrentEntity() instanceof EnderMan enderman
                        && at(bone, "carried_block") != null
                ? enderman.getCarriedBlock()
                : null;
    }

    @Override
    protected void renderStackForBone(
            PoseStack pose,
            GeoBone bone,
            ItemStack stack,
            BossAnimations boss,
            MultiBufferSource buffers,
            float partialTick,
            int light,
            int overlay) {
        boolean banner = at(bone, "banner") != null;
        boolean left = at(bone, "item_left") != null;
        LookSpec.Anchor anchor = at(bone, banner ? "banner" : left ? "item_left" : "item_right");
        Mob mob = renderer.getCurrentEntity();
        pose.pushPose();
        pose.translate(anchor.x() / 16, anchor.y() / 16, anchor.z() / 16);
        if (banner) {
            // As the game draws the item itself: on its pole, the cloth behind it, with the
            // patterns it carries.
            Minecraft.getInstance()
                    .getItemRenderer()
                    .renderStatic(
                            stack,
                            ItemDisplayContext.NONE,
                            light,
                            overlay,
                            pose,
                            buffers,
                            mob.level(),
                            mob.getId());
            pose.popPose();
            return;
        }
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        // With the mob, so that a bow is drawn in the frames it has for that.
        Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                        mob,
                        stack,
                        left
                                ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        left,
                        pose,
                        buffers,
                        mob.level(),
                        light,
                        overlay,
                        mob.getId());
        pose.popPose();
    }

    @Override
    protected void renderBlockForBone(
            PoseStack pose,
            GeoBone bone,
            BlockState state,
            BossAnimations boss,
            MultiBufferSource buffers,
            float partialTick,
            int light,
            int overlay) {
        LookSpec.Anchor anchor = at(bone, "carried_block");
        pose.pushPose();
        pose.translate(anchor.x() / 16, anchor.y() / 16, anchor.z() / 16);
        pose.scale(BLOCK, BLOCK, BLOCK);
        pose.translate(-0.5F, -0.5F, -0.5F);
        Minecraft.getInstance()
                .getBlockRenderer()
                .renderSingleBlock(state, pose, buffers, light, overlay);
        pose.popPose();
    }
}
