package io.github.virtuouz.slop.core.api.gear.score;

import io.github.virtuouz.slop.core.api.gear.Gear;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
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
import org.jetbrains.annotations.Nullable;

/**
 * What a weapon, a piece of armor or a whole set is worth on the scale of {@link GearScore}: our
 * gear, vanilla's and other mods'. Our own gear mods know their pieces best. What they don't know
 * goes by the item's damage or armor. Tools aren't gear, axes are.
 *
 * <p>Enchantments count only where points for them are passed in.
 */
public final class GearWorth {
    /**
     * What enchantments add to a piece. Each gives its points at its highest level and less below.
     * Curses give nothing.
     *
     * @param strong points for one of {@code strongOnes}
     * @param other points for any other
     * @param most the most that one piece gets
     */
    public record Enchantments(
            double strong, double other, double most, TagKey<Enchantment> strongOnes) {}

    /**
     * How the pieces of a set add up.
     *
     * @param weaponShare how much of a set the weapon is, from 0 to 1. The rest is armor
     * @param emptySlot what a slot without gear counts, and the least any piece does
     */
    public record Rules(double weaponShare, double emptySlot) {
        public static final Rules DEFAULT = new Rules(0.4, 40);
    }

    private static final double DIAMOND = 117;
    private static final double NETHERITE = 133;
    // An iron sword's damage each second, from its 6 damage and 1.6 swings.
    private static final double IRON_SWORD = 6 * 1.6;
    private static final int ARMOR_SLOTS = 4;

    private GearWorth() {}

    /** The piece in the slot it belongs in, or empty if it is neither weapon nor armor. */
    public static OptionalDouble of(ItemStack stack, HolderLookup.Provider registries) {
        Equipable worn = Equipable.get(stack);
        return worn == null
                ? weapon(stack, registries)
                // Not a horse's.
                : worn.getEquipmentSlot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR
                        ? armor(stack, worn.getEquipmentSlot(), registries)
                        : OptionalDouble.empty();
    }

    /** The same with what its enchantments add. */
    public static OptionalDouble of(
            ItemStack stack, HolderLookup.Provider registries, @Nullable Enchantments points) {
        OptionalDouble bare = of(stack, registries);
        return bare.isEmpty() || points == null
                ? bare
                : OptionalDouble.of(bare.getAsDouble() + added(stack, points));
    }

    /** Whether it goes into a hand rather than on the body. */
    public static boolean isHeld(ItemStack stack) {
        return Equipable.get(stack) == null;
    }

    /**
     * The best set that these items make, without enchantments and by the usual rules: the best
     * weapon, and the best piece for each armor slot.
     */
    public static double set(Iterable<ItemStack> items, HolderLookup.Provider registries) {
        return set(items, items, registries, Rules.DEFAULT, null);
    }

    /**
     * Like the one above, for weapons and armor that don't lie together, such as a player's hotbar
     * and what they wear.
     *
     * @param weapons only those that are held count
     * @param armor only those that are worn count
     * @param points what enchantments add, or null if they don't count
     */
    public static double set(
            Iterable<ItemStack> weapons,
            Iterable<ItemStack> armor,
            HolderLookup.Provider registries,
            Rules rules,
            @Nullable Enchantments points) {
        double weapon = rules.emptySlot();
        for (ItemStack stack : weapons) {
            if (isHeld(stack)) {
                weapon = Math.max(weapon, of(stack, registries, points).orElse(0));
            }
        }
        Map<EquipmentSlot, Double> best = new EnumMap<>(EquipmentSlot.class);
        for (ItemStack stack : armor) {
            Equipable worn = Equipable.get(stack);
            if (worn != null) {
                of(stack, registries, points)
                        .ifPresent(worth -> best.merge(worn.getEquipmentSlot(), worth, Math::max));
            }
        }
        double pieces = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                pieces += Math.max(rules.emptySlot(), best.getOrDefault(slot, 0.0));
            }
        }
        return rules.weaponShare() * weapon + (1 - rules.weaponShare()) * pieces / ARMOR_SLOTS;
    }

    /**
     * A full set of vanilla's diamond with its sword, by the usual rules: the mark for gear that is
     * as good as diamond. A sword lies a little below the scale's 117, so it is worked out.
     */
    public static double diamondSet(HolderLookup.Provider registries) {
        return set(
                List.of(
                        new ItemStack(Items.DIAMOND_SWORD),
                        new ItemStack(Items.DIAMOND_HELMET),
                        new ItemStack(Items.DIAMOND_CHESTPLATE),
                        new ItemStack(Items.DIAMOND_LEGGINGS),
                        new ItemStack(Items.DIAMOND_BOOTS)),
                registries);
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

    private static double added(ItemStack stack, Enchantments points) {
        ItemEnchantments all = stack.getEnchantments();
        double sum = 0;
        for (Holder<Enchantment> enchantment : all.keySet()) {
            if (!enchantment.is(EnchantmentTags.CURSE)) {
                double part =
                        Math.min(
                                1,
                                (double) all.getLevel(enchantment)
                                        / enchantment.value().getMaxLevel());
                sum +=
                        part
                                * (enchantment.is(points.strongOnes())
                                        ? points.strong()
                                        : points.other());
            }
        }
        return Math.min(points.most(), sum);
    }
}
