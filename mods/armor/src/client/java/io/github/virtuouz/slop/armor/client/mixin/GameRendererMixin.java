package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.armor.impl.trim.NightEyes;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** How well somebody sees in the dark: by Night Vision, or by a trim if that is better. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @WrapMethod(method = "getNightVisionScale")
    private static float slopArmor$eyes(
            LivingEntity entity, float partial, Operation<Float> original) {
        float sight = NightEyes.sight(entity);
        if (entity.hasEffect(MobEffects.NIGHT_VISION)) {
            return Math.max(sight, original.call(entity, partial));
        }
        // Asked only because of the trim, see the other two mixins. Under water a conduit may
        // give more, which the game would have looked at next.
        return entity instanceof LocalPlayer player && player.hasEffect(MobEffects.CONDUIT_POWER)
                ? Math.max(sight, player.getWaterVision())
                : sight;
    }
}
