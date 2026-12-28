package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.GearLoot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/** Where whole pieces come from: the strongest bosses, the deepest chests, and who asks. */
public final class ArmorLoot {
    /** What a deep chest holds, if it does. */
    private static final ResourceKey<LootTable> DEEP =
            ResourceKey.create(Registries.LOOT_TABLE, SlopArmor.id("deep"));

    private ArmorLoot() {}

    static void register() {
        GearLoot.register(
                SlopArmor.id("armor"),
                (request, level, random) ->
                        ArmorRoller.create(request, level.registryAccess(), random));
        LootRequests.register(
                SlopArmor.id("armor"),
                (request, level, player, random) ->
                        // Without a type it is a weapon that is asked for.
                        request.type().isEmpty()
                                ? List.of()
                                : ArmorRoller.create(request, level.registryAccess(), random)
                                        .stream()
                                        .toList());
        LootRequests.addTo(
                SlopArmor.id("bosses"),
                (request, level, player, random) ->
                        withWeapon(request, level.registryAccess(), random).stream().toList());
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            ArmorConfig config = ArmorConfig.file().get();
            if (config.enabled() && config.found().deepChests().contains(key.location())) {
                table.withPool(
                        LootPool.lootPool()
                                .when(
                                        LootItemRandomChanceCondition.randomChance(
                                                (float) config.found().deepChestChance()))
                                .add(NestedLootTable.lootTableReference(DEEP)));
            }
        });
    }

    /**
     * What comes with a boss's weapon now and then. Whoever may give a weapon as good as the best
     * armor is one of the strongest, whichever mod it is from.
     */
    static Optional<ItemStack> withWeapon(
            LootRequest request, HolderLookup.Provider registries, RandomSource random) {
        ArmorConfig config = ArmorConfig.file().get();
        if (!config.enabled()
                // Someone who asks for one kind of item wants only that.
                || request.type().isPresent()
                || request.pool().isPresent()
                || request.range().max() < Armor.BEST
                || random.nextDouble() >= config.found().bossChance()) {
            return Optional.empty();
        }
        return ArmorRoller.create(
                new LootRequest(
                        Optional.of(
                                new ScoreRange(
                                        Math.max(Armor.RAISED, request.range().min()),
                                        request.range().max())),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(request.source().orElse(GearSource.BOSS))),
                registries,
                random);
    }
}
