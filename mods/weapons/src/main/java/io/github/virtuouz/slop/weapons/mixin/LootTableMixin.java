package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.Draws;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The draw of found weapons, on what a table gives out. A table named inside another is not asked
 * through these, so an item draws once.
 */
@Mixin(LootTable.class)
public abstract class LootTableMixin {
    @Shadow @Final private LootContextParamSet paramSet;

    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopWeapons$context(
            Consumer<ItemStack> consumer, LootContext context) {
        return Draws.found(
                consumer,
                paramSet,
                context.getLevel(),
                context.getParamOrNull(LootContextParams.THIS_ENTITY));
    }

    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopWeapons$params(
            Consumer<ItemStack> consumer, LootParams params) {
        return Draws.found(
                consumer,
                paramSet,
                params.getLevel(),
                params.getParamOrNull(LootContextParams.THIS_ENTITY));
    }

    @ModifyVariable(
            method =
                    "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Consumer<ItemStack> slopWeapons$seeded(
            Consumer<ItemStack> consumer, LootParams params, long seed) {
        return Draws.found(
                consumer,
                paramSet,
                params.getLevel(),
                params.getParamOrNull(LootContextParams.THIS_ENTITY));
    }
}
