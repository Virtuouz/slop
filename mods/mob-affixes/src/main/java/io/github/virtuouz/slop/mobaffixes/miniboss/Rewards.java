package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.config.Reward;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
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
            Trophies.create(affixes, player.getName()).ifPresent(mob::spawnAtLocation);
        }
        List<Player> earners = earners(level, mob, player);
        for (Player earner : earners) {
            // With more than one set, each is its owner's alone to pick up.
            Consumer<ItemStack> give =
                    stack -> {
                        ItemEntity dropped = mob.spawnAtLocation(stack);
                        if (dropped != null && earners.size() > 1) {
                            dropped.setTarget(earner.getUUID());
                        }
                    };
            for (Reward reward :
                    SlopMobAffixes.CONFIG.get().rewards().getOrDefault(affixes.tier(), List.of())) {
                switch (reward) {
                    case Reward.Item item -> dropItem(level, mob, item, give);
                    case Reward.Weapon weapon -> dropWeapon(level, mob, earner, weapon, give);
                }
            }
        }
    }

    /**
     * Who gets a set of rewards: the one with the last hit, and for a boss, if the owner switched
     * it on, everyone online who did enough of the damage.
     */
    private static List<Player> earners(ServerLevel level, Mob mob, Player killer) {
        List<Player> earners = new ArrayList<>(List.of(killer));
        double needed = Fight.rules().rewardDamagePercent() / 100;
        if (needed > 0 && AffixedMobs.get(mob).tier().isMiniboss()) {
            Fight.shares(mob)
                    .forEach((id, share) -> {
                        Player player = level.getServer().getPlayerList().getPlayer(id);
                        // A little slack, as the shares are of added-up fractions.
                        if (player != null
                                && !id.equals(killer.getUUID())
                                && share >= needed - 1.0E-4) {
                            earners.add(player);
                        }
                    });
        }
        return earners;
    }

    private static void dropItem(
            ServerLevel level, Mob mob, Reward.Item reward, Consumer<ItemStack> give) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(reward.item());
        if (item.isEmpty()) {
            SlopMobAffixes.LOGGER.warn("The reward item {} doesn't exist", reward.item());
            return;
        }
        int count = reward.roll(mob.getRandom());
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
            give.accept(stack);
        }
    }

    /** Whichever mod makes weapons answers. Without one nothing drops, which is no mistake. */
    private static void dropWeapon(
            ServerLevel level,
            Mob mob,
            Player player,
            Reward.Weapon reward,
            Consumer<ItemStack> give) {
        if (!reward.drops(mob.getRandom())) {
            return;
        }
        ServerPlayer killer = player instanceof ServerPlayer found ? found : null;
        // Also one without a weak state, which the core doesn't know as a boss.
        GearSource source =
                AffixedMobs.get(mob).tier().isMiniboss() ? GearSource.BOSS : GearSource.of(mob);
        List<ItemStack> stacks = List.of();
        Optional<Reward.Named> named =
                reward.weapon()
                        .named()
                        .filter(wanted ->
                                AffixedMobs.get(mob).keywords().stream()
                                        .anyMatch(k -> k.id().equals(wanted.boss())));
        if (named.isPresent() && mob.getRandom().nextDouble() < named.get().chance()) {
            stacks =
                    LootRequests.create(
                            reward.weapon().request(Optional.of(named.get().id()), source),
                            level,
                            killer,
                            mob.getRandom());
        }
        // A weapon mod that lacks the named one still owes the boss's weapon.
        if (stacks.isEmpty()) {
            stacks =
                    LootRequests.create(
                            reward.weapon().request(source), level, killer, mob.getRandom());
        }
        stacks.forEach(give);
    }
}
