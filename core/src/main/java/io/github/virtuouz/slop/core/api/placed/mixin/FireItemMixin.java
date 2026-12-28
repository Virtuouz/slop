package io.github.virtuouz.slop.core.api.placed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({FlintAndSteelItem.class, FireChargeItem.class})
abstract class FireItemMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult slopCore$record(
            UseOnContext context, Operation<InteractionResult> original) {
        return PlacedBlocks.placing(() -> original.call(context));
    }
}
