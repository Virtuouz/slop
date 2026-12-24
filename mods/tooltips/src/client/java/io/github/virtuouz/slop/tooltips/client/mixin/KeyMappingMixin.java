package io.github.virtuouz.slop.tooltips.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.virtuouz.slop.tooltips.client.DetailsKey;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the details key out of vanilla's one-mapping-per-key table. Without this, binding it to
 * Shift would take Shift away from sneaking.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    // The second put of the constructor is the one into the key table.
    @WrapWithCondition(
            method =
                    "<init>(Ljava/lang/String;Lcom/mojang/blaze3d/platform/InputConstants$Type;ILjava/lang/String;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                            ordinal = 1))
    private boolean slop_tooltips$onCreate(Map<Object, Object> table, Object key, Object mapping) {
        return !(mapping instanceof DetailsKey);
    }

    @WrapWithCondition(
            method = "resetMapping",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static boolean slop_tooltips$onReset(
            Map<Object, Object> table, Object key, Object mapping) {
        return !(mapping instanceof DetailsKey);
    }

    // It shares its key on purpose, so Controls shouldn't show a conflict.
    @Inject(method = "same", at = @At("HEAD"), cancellable = true)
    private void slop_tooltips$noConflict(KeyMapping other, CallbackInfoReturnable<Boolean> info) {
        if ((Object) this instanceof DetailsKey || other instanceof DetailsKey) {
            info.setReturnValue(false);
        }
    }
}
