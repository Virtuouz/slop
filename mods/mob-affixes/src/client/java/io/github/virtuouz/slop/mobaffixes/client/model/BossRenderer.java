package io.github.virtuouz.slop.mobaffixes.client.model;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

final class BossRenderer extends GeoReplacedEntityRenderer<Mob, BossAnimations> {
    BossRenderer(EntityRendererProvider.Context context, BossModels.Look look) {
        // GeckoLib only uses the type for its own messages, which we don't.
        super(
                context,
                new BossGeoModel(look.title()),
                new BossAnimations(EntityType.CREEPER, look));
        addRenderLayer(new AutoGlowingGeoLayer<>(this)); // from the _glowmask texture
        withScale(1 / look.size());
        shadowRadius = 0.6F;
    }

    /** The death animation already ends on the ground. */
    @Override
    protected float getDeathMaxRotation(BossAnimations boss) {
        return 0;
    }
}
