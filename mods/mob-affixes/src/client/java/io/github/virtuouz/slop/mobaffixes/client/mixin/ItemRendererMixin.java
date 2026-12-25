package io.github.virtuouz.slop.mobaffixes.client.mixin;

import io.github.virtuouz.slop.mobaffixes.client.SpawnEggLooks;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla spawn eggs that are ours get our model. */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$spawnEgg(
            ItemStack stack,
            @Nullable Level level,
            @Nullable LivingEntity holder,
            int seed,
            CallbackInfoReturnable<BakedModel> result) {
        SpawnEggs.tier(stack)
                .ifPresent(tier ->
                        result.setReturnValue(
                                Minecraft.getInstance()
                                        .getModelManager()
                                        .getModel(SpawnEggLooks.model(tier))));
    }
}
