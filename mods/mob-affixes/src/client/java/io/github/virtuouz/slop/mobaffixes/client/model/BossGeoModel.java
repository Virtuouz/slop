package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** The files of one boss, all named after its title. */
@SuppressWarnings("deprecation") // the methods it wants instead only call these
final class BossGeoModel extends GeoModel<BossAnimations> {
    private static final float MOST_TURN = 45;

    private final ResourceLocation model;
    private final ResourceLocation texture;
    private final ResourceLocation animations;

    BossGeoModel(String title) {
        model = SlopMobAffixes.id("geo/entity/" + title + ".geo.json");
        texture = SlopMobAffixes.id("textures/entity/" + title + ".png");
        animations = animationFile(title);
    }

    static ResourceLocation animationFile(String title) {
        return SlopMobAffixes.id("animations/entity/" + title + ".animation.json");
    }

    @Override
    public ResourceLocation getModelResource(BossAnimations boss) {
        return model;
    }

    @Override
    public ResourceLocation getTextureResource(BossAnimations boss) {
        return texture;
    }

    @Override
    public ResourceLocation getAnimationResource(BossAnimations boss) {
        return animations;
    }

    /** Turns the head to where the mob looks. No animation uses this bone. */
    @Override
    public void setCustomAnimations(
            BossAnimations boss, long id, AnimationState<BossAnimations> state) {
        // The spider's cocoon is part of her model, and only there in her weak state.
        GeoBone shell = getAnimationProcessor().getBone("shell");
        if (shell != null) {
            Entity entity = state.getData(DataTickets.ENTITY);
            BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
            shell.setHidden(
                    pose == null
                            || !pose.loop().startsWith("cocoon")
                                    && !pose.move().startsWith("cocoon"));
        }
        GeoBone look = getAnimationProcessor().getBone("look");
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (look != null && data != null) {
            float yaw = Mth.clamp(data.netHeadYaw(), -MOST_TURN, MOST_TURN);
            look.setRotX(data.headPitch() * 0.6F * Mth.DEG_TO_RAD);
            look.setRotY(yaw * Mth.DEG_TO_RAD);
        }
    }
}
