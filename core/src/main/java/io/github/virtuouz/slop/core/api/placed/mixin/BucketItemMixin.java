package io.github.virtuouz.slop.core.api.placed.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin({BucketItem.class, SolidBucketItem.class})
abstract class BucketItemMixin {
    @WrapMethod(method = "emptyContents")
    private boolean slopCore$record(
            Player player,
            Level level,
            BlockPos pos,
            BlockHitResult hit,
            Operation<Boolean> original) {
        return PlacedBlocks.placing(() -> original.call(player, level, pos, hit));
    }
}
