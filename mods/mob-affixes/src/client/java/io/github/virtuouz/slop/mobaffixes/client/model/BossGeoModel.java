package io.github.virtuouz.slop.mobaffixes.client.model;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;

/** The files of one model. */
@SuppressWarnings("deprecation") // the methods it wants instead only call these
final class BossGeoModel extends GeoModel<BossAnimations> {
    private final LookSpec look;
    private final Posing posing;
    // A missing one is searched for in every file, and several are asked for every frame.
    private final Map<String, Boolean> animations = new HashMap<>();

    BossGeoModel(LookSpec look) {
        this.look = look;
        posing = new Posing(look);
    }

    @Override
    public ResourceLocation getModelResource(BossAnimations boss) {
        return look.model();
    }

    @Override
    public ResourceLocation getTextureResource(BossAnimations boss) {
        return look.texture();
    }

    @Override
    public ResourceLocation getAnimationResource(BossAnimations boss) {
        return look.animations().getFirst();
    }

    @Override
    public ResourceLocation[] getAnimationResourceFallbacks(BossAnimations boss) {
        return look.animations()
                .subList(1, look.animations().size())
                .toArray(ResourceLocation[]::new);
    }

    boolean has(BossAnimations boss, String animation) {
        return animations.computeIfAbsent(animation, name -> getAnimation(boss, name) != null);
    }

    /** What the code moves and hides itself, after the animations. */
    @Override
    public void setCustomAnimations(
            BossAnimations boss, long id, AnimationState<BossAnimations> state) {
        Entity entity = state.getData(DataTickets.ENTITY);
        if (entity != null) {
            posing.apply(getAnimationProcessor()::getBone, entity, state);
        }
    }
}
