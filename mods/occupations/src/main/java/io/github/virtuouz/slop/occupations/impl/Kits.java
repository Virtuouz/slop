package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.mixin.MobAccessor;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.providers.VanillaEnchantmentProviders;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Gear for an occupation. A kind of gear is an item tag, {@code kind/<name>}, with everything that
 * belongs to it. Which of it a mob draws is up to {@link Pool}.
 */
final class Kits {
    /** Mobs on which a player sees armor. Nobody else gets any. */
    private static final TagKey<EntityType<?>> SHOWS_ARMOR =
            TagKey.create(Registries.ENTITY_TYPE, SlopOccupations.id("shows_armor"));

    // As vanilla gives it to its own mobs.
    private static final float ENCHANTED_WEAPONS = 0.25F;
    private static final float ENCHANTED_ARMOR = 0.5F;

    private static final Set<ResourceLocation> MISSING = ConcurrentHashMap.newKeySet();

    private Kits() {}

    /** Fills what is missing. What the mob has and may keep stays, with its enchantments. */
    static void equip(ServerLevel level, Mob mob, Occupation occupation) {
        GearRules rules = SlopOccupations.CONFIG.get().gear();
        equip(level, mob, occupation, rules, new Pool(level, mob.position(), rules));
    }

    static void equip(
            ServerLevel level, Mob mob, Occupation occupation, GearRules rules, Pool pool) {
        RandomSource random = mob.getRandom();
        Optional<Occupation.Signature> signature =
                occupation
                        .signature()
                        .filter(own -> mayWear(mob, own.slot()))
                        .filter(own -> random.nextDouble() * 100 < own.carryPercent());
        occupation
                .kit()
                .forEach((slot, kinds) -> {
                    if (!mayWear(mob, slot)
                            || signature.filter(own -> own.slot() == slot).isPresent()) {
                        return;
                    }
                    ItemStack has = mob.getItemBySlot(slot);
                    if (slot.isArmor() ? !has.isEmpty() : fits(has, kinds)) {
                        if (!pickedUp(mob, slot)) {
                            // Now, not as it falls, so that everybody sees what the mob has.
                            Gear.draw(has, GearSource.MOB, level.registryAccess(), random);
                            mob.setItemSlot(slot, has);
                        }
                    } else if (!slot.isArmor()
                            || occupation.fullArmor()
                            || random.nextDouble() * 100 >= rules.barePercent()) {
                        draw(level, mob, slot, kinds, rules, pool);
                    }
                });
        // Keep the normal rolls, but never send a specialist out with just its tool.
        if (occupation.requireArmor()
                && mayWear(mob, EquipmentSlot.LEGS)
                && occupation.kit().containsKey(EquipmentSlot.LEGS)
                && mob.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                && occupation.kit().keySet().stream()
                        .filter(EquipmentSlot::isArmor)
                        .map(mob::getItemBySlot)
                        .allMatch(stack -> stack.isEmpty() || stack.is(ItemTags.BANNERS))) {
            draw(
                    level,
                    mob,
                    EquipmentSlot.LEGS,
                    occupation.kit().get(EquipmentSlot.LEGS),
                    rules,
                    pool);
        }
        signature.ifPresent(
                own -> replace(mob, own.slot(), made(level, mob, own.loot()), own.dropPercent()));
    }

    private static boolean mayWear(Mob mob, EquipmentSlot slot) {
        return !slot.isArmor() || mob.getType().is(SHOWS_ARMOR);
    }

    private static void draw(
            ServerLevel level,
            Mob mob,
            EquipmentSlot slot,
            List<ResourceLocation> kinds,
            GearRules rules,
            Pool pool) {
        // Some kinds are empty without the mod whose gear they are.
        List<TagKey<Item>> there = kinds.stream().filter(Kits::hasItems).map(Kits::tag).toList();
        if (there.isEmpty()) {
            return;
        }
        RandomSource random = mob.getRandom();
        ItemStack drawn = pool.draw(Util.getRandom(there, random), random);
        if (slot.isArmor()) {
            drawn = pool.adorn(drawn, random);
        }
        DifficultyInstance difficulty = level.getCurrentDifficultyAt(mob.blockPosition());
        float enchanted = slot.isArmor() ? ENCHANTED_ARMOR : ENCHANTED_WEAPONS;
        if (!drawn.isEmpty()
                && !drawn.isEnchanted()
                && random.nextFloat() < enchanted * difficulty.getSpecialMultiplier()) {
            EnchantmentHelper.enchantItemFromProvider(
                    drawn,
                    level.registryAccess(),
                    VanillaEnchantmentProviders.MOB_SPAWN_EQUIPMENT,
                    difficulty,
                    random);
        }
        replace(mob, slot, drawn, rules.dropPercent());
    }

    private static boolean pickedUp(Mob mob, EquipmentSlot slot) {
        return ((MobAccessor) mob).slop_occupations$dropChance(slot) > 1;
    }

    private static void replace(Mob mob, EquipmentSlot slot, ItemStack stack, double dropPercent) {
        if (stack.isEmpty()) {
            return;
        }
        if (pickedUp(mob, slot)) {
            // Perhaps a player's own.
            mob.spawnAtLocation(mob.getItemBySlot(slot));
        }
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, (float) (dropPercent / 100));
    }

    static boolean fits(ItemStack stack, List<ResourceLocation> kinds) {
        return kinds.stream().anyMatch(kind -> stack.is(tag(kind)));
    }

    private static boolean hasItems(ResourceLocation kind) {
        Optional<HolderSet.Named<Item>> items = BuiltInRegistries.ITEM.getTag(tag(kind));
        if (items.isEmpty() && MISSING.add(kind)) {
            SlopOccupations.LOGGER.error("There is no item tag for the kind of gear {}", kind);
        }
        return items.filter(found -> found.size() > 0).isPresent();
    }

    private static TagKey<Item> tag(ResourceLocation kind) {
        return TagKey.create(Registries.ITEM, kind.withPrefix("kind/"));
    }

    private static ItemStack made(ServerLevel level, Mob mob, ResourceLocation id) {
        LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        if (table == LootTable.EMPTY && MISSING.add(id)) {
            SlopOccupations.LOGGER.error("There is no loot table {} for a signature item", id);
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
}
