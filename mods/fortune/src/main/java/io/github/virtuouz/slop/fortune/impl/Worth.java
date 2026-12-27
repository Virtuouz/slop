package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.OptionalDouble;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * What one piece is worth on the scale of {@link GearScore}, with or without its enchantments. With
 * them they add what the config gives them, which by itself is nothing. Our own gear mods know
 * their pieces best. What they don't know goes by the item's damage or armor.
 */
public final class Worth {
    private static final TagKey<Enchantment> STRONG =
            TagKey.create(Registries.ENCHANTMENT, SlopFortune.id("strong"));

    private static final double DIAMOND = 117;
    private static final double NETHERITE = 133;
    // An iron sword's damage each second, from its 6 damage and 1.6 swings.
    private static final double IRON_SWORD = 6 * 1.6;

    private Worth() {}

    /** The piece with its enchantments, or empty if it is neither weapon nor armor. */
    public static OptionalDouble of(ItemStack stack, HolderLookup.Provider registries) {
        OptionalDouble bare = bare(stack, registries);
        return bare.isEmpty() ? bare : OptionalDouble.of(bare.getAsDouble() + enchantments(stack));
    }

    /** The piece in the slot it belongs in, its enchantments left out. */
    public static OptionalDouble bare(ItemStack stack, HolderLookup.Provider registries) {
        Equipable worn = Equipable.get(stack);
        return worn == null
                ? weapon(stack, registries)
                // Not a horse's.
                : worn.getEquipmentSlot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                        ? armor(stack, worn.getEquipmentSlot(), registries)
                        : OptionalDouble.empty();
    }

    /** Whether it goes into a hand rather than on the body. */
    static boolean isHeld(ItemStack stack) {
        return Equipable.get(stack) == null;
    }

    private static OptionalDouble weapon(ItemStack stack, HolderLookup.Provider registries) {
        OptionalDouble known = Gear.score(stack, registries);
        if (known.isPresent() || stack.isEmpty()) {
            return known;
        }
        if (stack.getItem() instanceof ProjectileWeaponItem) {
            return OptionalDouble.of(GearScore.IRON);
        }
        // A tool hits too, but nobody carries it for that.
        if (stack.getItem() instanceof DiggerItem && !(stack.getItem() instanceof AxeItem)) {
            return OptionalDouble.empty();
        }
        double damage = 1 + added(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
        double speed = 4 + added(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_SPEED);
        return damage <= 1 || speed <= 0
                ? OptionalDouble.empty()
                : OptionalDouble.of(GearScore.IRON * damage * speed / IRON_SWORD);
    }

    private static OptionalDouble armor(
            ItemStack stack, EquipmentSlot slot, HolderLookup.Provider registries) {
        OptionalDouble known = Gear.score(stack, registries);
        if (known.isPresent()) {
            return known;
        }
        double has = protection(stack, slot);
        if (has <= 0) {
            return OptionalDouble.empty();
        }
        double iron = protection(new ItemStack(piece(slot, 0)), slot);
        double diamond = protection(new ItemStack(piece(slot, 1)), slot);
        double netherite = protection(new ItemStack(piece(slot, 2)), slot);
        if (iron <= 0 || has <= iron) {
            return OptionalDouble.of(GearScore.IRON * (iron <= 0 ? 1 : has / iron));
        }
        if (has <= diamond) {
            return OptionalDouble.of(between(has, iron, diamond, GearScore.IRON, DIAMOND));
        }
        return OptionalDouble.of(
                has <= netherite
                        ? between(has, diamond, netherite, DIAMOND, NETHERITE)
                        : NETHERITE * has / netherite);
    }

    private static double between(double has, double low, double high, double from, double to) {
        return from + (has - low) / (high - low) * (to - from);
    }

    private static double protection(ItemStack stack, EquipmentSlot slot) {
        return added(stack, slot, Attributes.ARMOR)
                + added(stack, slot, Attributes.ARMOR_TOUGHNESS);
    }

    private static Item piece(EquipmentSlot slot, int material) {
        Item[] pieces =
                switch (slot) {
                    case HEAD ->
                            new Item[] {
                                Items.IRON_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET
                            };
                    case LEGS ->
                            new Item[] {
                                Items.IRON_LEGGINGS,
                                Items.DIAMOND_LEGGINGS,
                                Items.NETHERITE_LEGGINGS
                            };
                    case FEET ->
                            new Item[] {
                                Items.IRON_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS
                            };
                    default ->
                            new Item[] {
                                Items.IRON_CHESTPLATE,
                                Items.DIAMOND_CHESTPLATE,
                                Items.NETHERITE_CHESTPLATE
                            };
                };
        return pieces[material];
    }

    private static double added(ItemStack stack, EquipmentSlot slot, Holder<Attribute> wanted) {
        double[] sum = {0};
        stack.forEachModifier(
                slot,
                (attribute, modifier) -> {
                    if (attribute.value() == wanted.value()
                            && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                        sum[0] += modifier.amount();
                    }
                });
        return sum[0];
    }

    private static double enchantments(ItemStack stack) {
        FortuneConfig config = SlopFortune.CONFIG.get();
        ItemEnchantments all = stack.getEnchantments();
        double points = 0;
        for (Holder<Enchantment> enchantment : all.keySet()) {
            if (!enchantment.is(EnchantmentTags.CURSE)) {
                double part =
                        Math.min(
                                1,
                                (double) all.getLevel(enchantment)
                                        / enchantment.value().getMaxLevel());
                points +=
                        part
                                * (enchantment.is(STRONG)
                                        ? config.strongEnchantment()
                                        : config.otherEnchantment());
            }
        }
        return Math.min(config.mostEnchantment(), points);
    }
}
