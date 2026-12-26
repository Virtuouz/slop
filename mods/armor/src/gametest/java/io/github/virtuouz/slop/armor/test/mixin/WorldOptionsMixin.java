package io.github.virtuouz.slop.armor.test.mixin;

import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game test server makes its worlds without structures, which some of these tests look for. */
@Mixin(WorldOptions.class)
abstract class WorldOptionsMixin {
    @Inject(method = "generateStructures", at = @At("HEAD"), cancellable = true)
    private void slopArmorTest$structures(CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(true);
    }
}
