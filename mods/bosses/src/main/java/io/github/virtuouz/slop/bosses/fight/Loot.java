package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.config.BossSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** A set of drops for everyone who did enough of the damage, each their own to pick up. */
public final class Loot {
    private Loot() {}

    /** Those online who get a set: enough damage, or the last hit. */
    private static Set<ServerPlayer> earners(Boss boss, DamageSource source) {
        Set<ServerPlayer> earners = new LinkedHashSet<>();
        double needed = boss.rules().rewardDamagePercent() / 100;
        boss.fight()
                .shares()
                .forEach((id, share) -> {
                    // A little slack, as the shares are of added-up fractions.
                    if (share >= needed - 1.0E-4) {
                        add(earners, boss, id);
                    }
                });
        if (source.getEntity() instanceof ServerPlayer killer) {
            earners.add(killer);
        } else if (boss.getKillCredit() instanceof ServerPlayer killer) {
            earners.add(killer);
        }
        return earners;
    }

    private static void add(Set<ServerPlayer> earners, Boss boss, UUID id) {
        ServerPlayer player = boss.getServer().getPlayerList().getPlayer(id);
        if (player != null) {
            earners.add(player);
        }
    }

    public static void drop(Boss boss, DamageSource source) {
        ServerLevel level = (ServerLevel) boss.level();
        Set<ServerPlayer> earners = earners(boss, source);
        LootTable table =
                level.getServer().reloadableRegistries().getLootTable(boss.getLootTable());
        BossSettings settings = boss.settings();
        for (ServerPlayer player : earners) {
            LootParams params =
                    new LootParams.Builder(level)
                            .withParameter(LootContextParams.THIS_ENTITY, boss)
                            .withParameter(LootContextParams.ORIGIN, boss.position())
                            .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                            .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                            .withLuck(player.getLuck())
                            .create(LootContextParamSets.ENTITY);
            List<ItemStack> stacks = table.getRandomItems(params);
            stacks.forEach(stack -> give(boss, player, stack, earners.size()));
            if (settings.weaponMinTier() > 0 && settings.weaponMaxTier() > 0) {
                // Without a weapon mod nothing answers, and nothing drops.
                LootRequest request =
                        new LootRequest(
                                Math.min(settings.weaponMinTier(), settings.weaponMaxTier()),
                                settings.weaponMaxTier(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.of(GearSource.BOSS));
                LootRequests.create(request, level, player, boss.getRandom())
                        .forEach(stack -> give(boss, player, stack, earners.size()));
            }
        }
    }

    private static void give(Boss boss, ServerPlayer player, ItemStack stack, int earners) {
        ItemEntity dropped = boss.spawnAtLocation(stack);
        if (dropped == null) {
            return;
        }
        // Long enough to walk back from the respawn point.
        dropped.setExtendedLifetime();
        if (earners > 1) {
            dropped.setTarget(player.getUUID());
        }
    }
}
