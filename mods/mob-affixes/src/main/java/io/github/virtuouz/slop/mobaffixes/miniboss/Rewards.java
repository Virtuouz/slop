package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.Reward;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;

/**
 * Extra items for killing a high tier, and the kill log. Bonus XP is handled where the game counts
 * XP.
 */
final class Rewards {
    private Rewards() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob mob
                    && mob.getKillCredit() instanceof Player player
                    && mob.level() instanceof ServerLevel level
                    && !AffixedMobs.get(mob).summoned()) {
                if (AffixedMobs.get(mob).tier().isMiniboss()) {
                    KillLog.add(level.getServer(), player.getScoreboardName(), mob);
                }
                if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
                    drop(level, mob, player);
                }
            }
        });
    }

    private static void drop(ServerLevel level, Mob mob, Player player) {
        MobAffixes affixes = AffixedMobs.get(mob);
        if (affixes.tier().isMiniboss() && SlopMobAffixes.CONFIG.get().cosmetics().trophies()) {
            Trophies.create(affixes.keywords(), player.getName()).ifPresent(mob::spawnAtLocation);
        }
        for (Reward reward :
                SlopMobAffixes.CONFIG.get().rewards().getOrDefault(affixes.tier(), List.of())) {
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(reward.item());
            if (item.isEmpty()) {
                SlopMobAffixes.LOGGER.warn("The reward item {} doesn't exist", reward.item());
                continue;
            }
            int count = mob.getRandom().nextIntBetweenInclusive(reward.min(), reward.max());
            while (count > 0) {
                ItemStack stack = new ItemStack(item.get());
                stack.setCount(Math.min(count, stack.getMaxStackSize()));
                count -= stack.getCount();
                if (reward.enchantLevel() > 0) {
                    stack =
                            EnchantmentHelper.enchantItem(
                                    mob.getRandom(),
                                    stack,
                                    reward.enchantLevel(),
                                    level.registryAccess(),
                                    level.registryAccess()
                                            .registryOrThrow(Registries.ENCHANTMENT)
                                            .getTag(EnchantmentTags.ON_RANDOM_LOOT));
                }
                mob.spawnAtLocation(stack);
            }
        }
    }
}
