package io.github.virtuouz.slop.core.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.core.client.AbilityKeys;
import java.util.Map;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
abstract class AbilityKeyMixin {
    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow @Final private static Map<InputConstants.Key, KeyMapping> MAP;

    /** Only the controls list needs the extra bindings. Keep ordinary mappings in charge. */
    @Inject(method = "resetMapping", at = @At("TAIL"))
    private static void slop_core$restore(CallbackInfo info) {
        MAP.values().removeIf(AbilityKeys::ability);
        for (KeyMapping mapping : ALL.values()) {
            if (!AbilityKeys.ability(mapping)) {
                MAP.putIfAbsent(KeyBindingHelper.getBoundKeyOf(mapping), mapping);
            }
        }
    }

    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void slop_core$click(InputConstants.Key key, CallbackInfo info) {
        if (AbilityKeys.click(key)) info.cancel();
    }

    @Inject(method = "same", at = @At("HEAD"), cancellable = true)
    private void slop_core$shared(KeyMapping other, CallbackInfoReturnable<Boolean> info) {
        if (AbilityKeys.shared((KeyMapping) (Object) this, other)) info.setReturnValue(false);
    }
}
