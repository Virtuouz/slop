package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.mixin.MobAccessor;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Gear for an occupation. A kind of gear is an item tag, which says what belongs to it, and a loot
 * table of the same name, which says what a mob draws: {@code kind/<name>} each.
 */
final class Kits {
    /** Mobs on which a player sees armor. Nobody else gets any. */
    private static final TagKey<EntityType<?>> SHOWS_ARMOR =
            TagKey.create(Registries.ENTITY_TYPE, SlopOccupations.id("shows_armor"));

    /** What the game gives gear that a mob came with. */
    private static final float USUAL_DROP_CHANCE = 0.085F;

    private static final Set<ResourceLocation> MISSING = ConcurrentHashMap.newKeySet();

    private Kits() {}

    /** Fills what is missing. What the mob has and may keep stays, with its enchantments. */
    static void equip(ServerLevel level, Mob mob, Map<EquipmentSlot, List<ResourceLocation>> kit) {
        boolean showsArmor = mob.getType().is(SHOWS_ARMOR);
        kit.forEach(
                (slot, kinds) -> {
                    ItemStack has = mob.getItemBySlot(slot);
                    boolean done =
                            slot.isArmor() ? !showsArmor || !has.isEmpty() : fits(has, kinds);
                    if (!done) {
                        replace(level, mob, slot, Util.getRandom(kinds, mob.getRandom()));
                    }
                });
    }

    private static void replace(
            ServerLevel level, Mob mob, EquipmentSlot slot, ResourceLocation kind) {
        ItemStack drawn = draw(level, mob, kind);
        if (drawn.isEmpty()) {
            return;
        }
        // Above 1 it was picked up, perhaps a player's own.
        if (((MobAccessor) mob).slop_occupations$dropChance(slot) > 1) {
            mob.spawnAtLocation(mob.getItemBySlot(slot));
            mob.setDropChance(slot, USUAL_DROP_CHANCE);
        }
        mob.setItemSlot(slot, drawn);
    }

    static boolean fits(ItemStack stack, List<ResourceLocation> kinds) {
        return kinds.stream()
                .anyMatch(kind -> stack.is(TagKey.create(Registries.ITEM, path(kind))));
    }

    private static ItemStack draw(ServerLevel level, Mob mob, ResourceLocation kind) {
        LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, path(kind)));
        if (table == LootTable.EMPTY && MISSING.add(kind)) {
            SlopOccupations.LOGGER.error("There is no loot table for the kind of gear {}", kind);
        }
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, mob.position())
                        .withParameter(LootContextParams.THIS_ENTITY, mob)
                        .create(LootContextParamSets.EQUIPMENT);
        return table.getRandomItems(params, mob.getRandom().nextLong()).stream()
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }

    private static ResourceLocation path(ResourceLocation kind) {
        return kind.withPrefix("kind/");
    }
}
