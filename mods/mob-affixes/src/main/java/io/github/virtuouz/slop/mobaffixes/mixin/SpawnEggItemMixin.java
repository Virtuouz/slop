package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Spawner;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The two uses of an egg that don't go through {@link EntityTypeMixin}. */
@Mixin(SpawnEggItem.class)
abstract class SpawnEggItemMixin {
    /** A spawner would only keep the kind of mob, so a miniboss's egg isn't wasted on it. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$keepFromSpawner(
            UseOnContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (context.getLevel() instanceof ServerLevel level
                && SpawnEggs.tier(context.getItemInHand()).filter(Tier::isMiniboss).isPresent()
                && level.getBlockEntity(context.getClickedPos()) instanceof Spawner) {
            SpawnEggs.tell(context.getPlayer(), "spawner", "A spawner can’t spawn a miniboss");
            result.setReturnValue(InteractionResult.FAIL);
        }
    }

    /** Using an egg on a mob of its kind gives a baby in vanilla. Ours give their mob. */
    @Inject(method = "spawnOffspringFromSpawnEgg", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$hatchBeside(
            Player player,
            Mob mob,
            EntityType<? extends Mob> type,
            ServerLevel level,
            Vec3 pos,
            ItemStack stack,
            CallbackInfoReturnable<Optional<Mob>> result) {
        Optional<Tier> tier = SpawnEggs.tier(stack);
        if (tier.isEmpty() || !((SpawnEggItem) (Object) this).spawnsEntity(stack, type)) {
            return;
        }
        Mob hatched =
                SpawnEggs.hatch(
                        level,
                        type,
                        stack,
                        player,
                        BlockPos.containing(pos),
                        false,
                        false,
                        tier.get());
        if (hatched != null) {
            stack.consume(1, player);
        }
        result.setReturnValue(Optional.ofNullable(hatched));
    }
}
