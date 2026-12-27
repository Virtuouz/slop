package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The draw of found gear, on what a table gives out. A table named inside another is not asked
 * through these, so an item draws once.
 */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopCore$context(
            Consumer<ItemStack> consumer, LootContext context) {
        return GearDraws.found(
                consumer, (LootTable) (Object) this, context.getLevel(), context::getParamOrNull);
    }

    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopCore$params(Consumer<ItemStack> consumer, LootParams params) {
        return GearDraws.found(
                consumer, (LootTable) (Object) this, params.getLevel(), params::getParamOrNull);
    }

    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopCore$seeded(
            Consumer<ItemStack> consumer, LootParams params, long seed) {
        return GearDraws.found(
                consumer, (LootTable) (Object) this, params.getLevel(), params::getParamOrNull);
    }
}
