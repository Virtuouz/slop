package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.core.api.mob.Factions;
import io.github.virtuouz.slop.core.api.unique.Uniques;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.config.Reward;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import org.jetbrains.annotations.Nullable;

/**
 * Extra items for killing a high tier, bags for everyone in a boss's fight, and the kill log. Bonus
 * XP is handled where the game counts XP.
 */
final class Rewards {
    private Rewards() {}

    static void register() {
        FarmLimit.register();
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Mob mob)
                    || !(mob.level() instanceof ServerLevel level)
                    || AffixedMobs.get(mob).summoned()
                    || !Factions.allowsLoot(mob)) {
                return;
            }
            Player killer = mob.getKillCredit() instanceof Player player ? player : null;
            boolean boss = AffixedMobs.get(mob).tier().isMiniboss();
            if (boss && killer != null) {
                KillLog.add(level.getServer(), killer.getScoreboardName(), mob);
            }
            // Bosses keep their rewards however often they are fought.
            boolean earns = killer != null && (boss || FarmLimit.earns(killer, mob));
            if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
                if (earns) {
                    drop(level, mob, killer);
                }
                if (boss) {
                    giveBags(level, mob, killer);
                }
            }
        });
    }

    private static void drop(ServerLevel level, Mob mob, Player player) {
        MobAffixes affixes = AffixedMobs.get(mob);
        if (affixes.tier().isMiniboss() && SlopMobAffixes.CONFIG.get().cosmetics().trophies()) {
            Trophies.create(affixes, player.getName()).ifPresent(mob::spawnAtLocation);
        }
        for (Reward reward :
                SlopMobAffixes.CONFIG.get().rewards().getOrDefault(affixes.tier(), List.of())) {
            switch (reward) {
                case Reward.Item item -> dropItem(level, mob, item);
                case Reward.Weapon weapon -> dropWeapon(level, mob, player, weapon);
            }
        }
    }

    /**
     * A bag of their own for everyone who hurt the boss or was hurt by it, wherever they are now.
     *
     * @param killer null if it died of something else
     */
    private static void giveBags(ServerLevel level, Mob mob, @Nullable Player killer) {
        ResourceLocation bag = SlopMobAffixes.id(AffixedMobs.get(mob).tier().getSerializedName());
        if (!LootBags.exists(bag)) {
            return;
        }
        Set<UUID> participants = new LinkedHashSet<>(Fight.fighters(mob));
        if (killer instanceof ServerPlayer player) {
            participants.add(player.getUUID());
        }
        participants.forEach(player -> LootBags.give(level.getServer(), player, bag));
    }

    private static void dropItem(ServerLevel level, Mob mob, Reward.Item reward) {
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
            mob.spawnAtLocation(stack);
        }
    }

    /** Whichever mod makes weapons answers. Without one nothing drops, which is no mistake. */
    private static void dropWeapon(
            ServerLevel level, Mob mob, Player player, Reward.Weapon reward) {
        if (!reward.drops(mob.getRandom())) {
            return;
        }
        ServerPlayer killer = player instanceof ServerPlayer found ? found : null;
        // Also one without a weak state, which the core doesn't know as a boss.
        GearSource source =
                AffixedMobs.get(mob).tier().isMiniboss() ? GearSource.BOSS : GearSource.of(mob);
        List<ItemStack> stacks = List.of();
        // An explicit old setting owns the slot. Never draw twice.
        MobAffixes affixes = AffixedMobs.get(mob);
        if (affixes.tier().isMiniboss() && reward.weapon().named().isEmpty()) {
            for (var keyword : affixes.keywords()) {
                var id = SlopMobAffixes.id(affixes.tier().getSerializedName() + "/" + keyword.id());
                var unique = Uniques.boss(level, id, mob.getRandom());
                if (unique.isPresent()) {
                    mob.spawnAtLocation(unique.get());
                    return;
                }
            }
        }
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
        stacks.forEach(mob::spawnAtLocation);
    }
}
