package io.github.virtuouz.slop.packs.client.mixin;

import io.github.virtuouz.slop.packs.client.SeenPacks;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Folded wings part around a pack. Spread ones are out of its way already. */
@Mixin(ElytraModel.class)
abstract class ElytraModelMixin<T extends LivingEntity> {
    // Where the game hangs them, in pixels from the spine.
    @Unique private static final float USUAL = 5;
    @Unique private static final float ASIDE = 7;
    @Unique private static final float FOLDED = (float) Math.PI / 12;
    @Unique private static final float SPREAD = (float) Math.PI / 2;

    @Shadow @Final private ModelPart rightWing;
    @Shadow @Final private ModelPart leftWing;

    @Inject(
            method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL"))
    private void slopPacks$part(
            T wearer, float a, float b, float c, float d, float e, CallbackInfo info) {
        // One model draws the wings of all.
        float aside = 0;
        if (SeenPacks.on(wearer) != null) {
            aside =
                    1
                            - Mth.clamp(
                                    (Math.abs(leftWing.zRot) - FOLDED) / (SPREAD - FOLDED), 0, 1);
            leftWing.xRot *= 1 - 0.6F * aside;
            rightWing.xRot = leftWing.xRot;
        }
        leftWing.x = USUAL + ASIDE * aside;
        rightWing.x = -leftWing.x;
    }
}
