package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.trim.TrimTooltip;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.ArmorTrim;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Says what a trim does, right under the game's own lines about it. */
@Mixin(ArmorTrim.class)
public abstract class ArmorTrimMixin {
    @Shadow @Final private boolean showInTooltip;

    @Inject(method = "addToTooltip", at = @At("TAIL"))
    private void slopArmor$explain(
            Item.TooltipContext context,
            Consumer<Component> lines,
            TooltipFlag flag,
            CallbackInfo callback) {
        if (showInTooltip && context.registries() != null) {
            TrimTooltip.trim((ArmorTrim) (Object) this, context.registries()).forEach(lines);
        }
    }
}
