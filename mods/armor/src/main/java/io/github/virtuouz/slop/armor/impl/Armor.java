package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.Price;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Which items are armor, how good they are, and what a roll adds to them. */
public final class Armor {
    /** Items and tags of items that never roll. */
    private static final TagKey<Item> NO_ROLL =
            TagKey.create(Registries.ITEM, SlopArmor.id("no_roll"));

    /** What the material of one of our own pieces changes. */
    private static final String MATERIAL = "material/";

    /** The scores of raised pieces without effects, as loot asks for them. */
    static final double RAISED = 175;

    static final double BEST = 212;
    // As the damage of vanilla's swords, so that armor and weapons of a material score the same.
    private static final double DIAMOND = 7.0 / 6;
    private static final double NETHERITE = 8.0 / 6;

    private Armor() {}

    /** Where the item is worn, if a player wears it as armor: elytra and heads protect nothing. */
    public static Optional<EquipmentSlot> slot(ItemStack stack) {
        if (stack.isEmpty() || stack.getMaxStackSize() != 1) {
            return Optional.empty();
        }
        Equipable worn = Equipable.get(stack);
        if (worn == null
                || worn.getEquipmentSlot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR
                || own(stack, worn.getEquipmentSlot(), Attributes.ARMOR) <= 0) {
            return Optional.empty();
        }
        return Optional.of(worn.getEquipmentSlot());
    }

    static GearSlot gearSlot(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> GearSlot.HEAD;
            case CHEST -> GearSlot.CHEST;
            case LEGS -> GearSlot.LEGS;
            case FEET -> GearSlot.FEET;
            default -> throw new IllegalArgumentException("No armor is worn there: " + slot);
        };
    }

    /** What the item itself adds, without enchantments and without its roll. */
    private static double own(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attribute) {
        double[] sum = {0};
        modifiers(stack)
                .forEach(
                        slot,
                        (found, modifier) -> {
                            if (found.equals(attribute)
                                    && modifier.operation()
                                            == AttributeModifier.Operation.ADD_VALUE) {
                                sum[0] += modifier.amount();
                            }
                        });
        return sum[0];
    }

    // Vanilla and other mods still give armor its values this way.
    @SuppressWarnings("deprecation")
    private static ItemAttributeModifiers modifiers(ItemStack stack) {
        ItemAttributeModifiers set =
                stack.getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return set.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers() : set;
    }

    private static double protection(ItemStack stack, EquipmentSlot slot) {
        return own(stack, slot, Attributes.ARMOR) + own(stack, slot, Attributes.ARMOR_TOUGHNESS);
    }

    private static ItemStack iron(EquipmentSlot slot) {
        return new ItemStack(
                switch (slot) {
                    case HEAD -> Items.IRON_HELMET;
                    case CHEST -> Items.IRON_CHESTPLATE;
                    case LEGS -> Items.IRON_LEGGINGS;
                    default -> Items.IRON_BOOTS;
                });
    }

    private static ItemStack diamond(EquipmentSlot slot) {
        return new ItemStack(
                switch (slot) {
                    case HEAD -> Items.DIAMOND_HELMET;
                    case CHEST -> Items.DIAMOND_CHESTPLATE;
                    case LEGS -> Items.DIAMOND_LEGGINGS;
                    default -> Items.DIAMOND_BOOTS;
                });
    }

    private static ItemStack netherite(EquipmentSlot slot) {
        return new ItemStack(
                switch (slot) {
                    case HEAD -> Items.NETHERITE_HELMET;
                    case CHEST -> Items.NETHERITE_CHESTPLATE;
                    case LEGS -> Items.NETHERITE_LEGGINGS;
                    default -> Items.NETHERITE_BOOTS;
                });
    }

    /**
     * What it is worth to loot as a whole, on one scale with weapons. Players never see it. Empty
     * if it is no armor.
     *
     * <p>It goes by what the item itself protects, against vanilla's three, until armor rolls a
     * base of its own (issue #332).
     */
    public static OptionalDouble score(ItemStack stack) {
        Optional<EquipmentSlot> slot = slot(stack);
        if (slot.isEmpty()) {
            return OptionalDouble.empty();
        }
        ArmorRoll roll = roll(stack);
        ShellMaterial.Trade trade = Shells.trade(stack);
        return OptionalDouble.of(
                GearScore.of(
                        strength(stack, slot.get(), roll) * trade.damage(),
                        new GearScore.Extras(
                                1,
                                trade.durability(),
                                1 / Math.sqrt(trade.blockLeak() * trade.blockCost()),
                                trade.armor()),
                        roll.effects().size(),
                        roll.gems().size()));
    }

    private static double strength(ItemStack stack, EquipmentSlot slot, ArmorRoll roll) {
        // Raised pieces protect only a little more, but are as rare as the best weapons. So loot
        // takes them for as good.
        if (roll.tier().isPresent()) {
            return (roll.tier().get() >= 5 ? BEST : RAISED) / GearScore.IRON;
        }
        double protection = protection(stack, slot);
        double iron = protection(iron(slot), slot);
        double diamond = protection(diamond(slot), slot);
        double netherite = protection(netherite(slot), slot);
        if (protection <= iron) {
            return protection / iron;
        }
        if (protection <= diamond) {
            return 1 + (protection - iron) / (diamond - iron) * (DIAMOND - 1);
        }
        return protection <= netherite
                ? DIAMOND + (protection - diamond) / (netherite - diamond) * (NETHERITE - DIAMOND)
                : NETHERITE * protection / netherite;
    }

    /**
     * The tier of the item itself: III from netherite's armor and toughness together, II from
     * diamond's, else I. Only a roll makes more of it.
     */
    static int itemTier(ItemStack stack, EquipmentSlot slot) {
        double protection = protection(stack, slot);
        if (protection >= protection(netherite(slot), slot)) {
            return 3;
        }
        return protection >= protection(diamond(slot), slot) ? 2 : 1;
    }

    /** The tier of one of our own pieces without its roll, from 1 to 3. */
    public static int ownTier(ItemStack stack) {
        return slot(stack).map(slot -> itemTier(stack, slot)).orElse(1);
    }

    /** Its tier, from 1 to 5, or 0 if it is no armor. */
    public static int tier(ItemStack stack) {
        return slot(stack)
                .map(slot -> roll(stack).tier().orElseGet(() -> itemTier(stack, slot)))
                .orElse(0);
    }

    static ArmorRoll roll(ItemStack stack) {
        return ArmorRoll.read(stack).orElse(ArmorRoll.NONE);
    }

    /** The ID of its rarity, if it was rolled. */
    public static Optional<ResourceLocation> rarityOf(ItemStack stack) {
        return roll(stack).rarity();
    }

    static Optional<Rarity> rarity(ItemStack stack, HolderLookup.Provider registries) {
        return roll(stack)
                .rarity()
                .flatMap(id -> Loaded.get(registries, ArmorRegistries.RARITIES, id));
    }

    /** Which drawing of our own armor it has, from 1 to 5. Its tier has no part in that. */
    public static int form(ItemStack stack, HolderLookup.Provider registries) {
        return Rarity.form(registries, ArmorRegistries.RARITIES, rarityOf(stack));
    }

    static int gemSlots(ItemStack stack, HolderLookup.Provider registries, ArmorConfig config) {
        return Math.min(
                rarity(stack, registries).map(Rarity::gems).orElse(0), config.gemsPerPiece());
    }

    /** Whether this armor may roll with these settings. */
    static boolean canRoll(ItemStack stack, ArmorConfig config) {
        if (!config.enabled() || slot(stack).isEmpty() || stack.is(NO_ROLL)) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return !config.excluded().contains(id.toString())
                && !config.excluded().contains(id.getNamespace());
    }

    /** The effects of a piece in this slot, with what sleeps. */
    static List<GearEffect> effects(
            ItemStack stack,
            GearSlot slot,
            HolderLookup.Provider registries,
            ArmorSettings settings) {
        return roll(stack).effects().stream()
                .map(rolled -> effect(rolled, slot, registries, settings))
                .toList();
    }

    private static GearEffect effect(
            RolledEffect rolled,
            GearSlot slot,
            HolderLookup.Provider registries,
            ArmorSettings settings) {
        Optional<EffectData> data = Gear.effect(registries, rolled.id());
        double strength =
                data.map(effect -> strength(effect, rolled.share(), settings.config())).orElse(0.0);
        return new GearEffect(
                rolled.id(),
                data,
                strength,
                data.flatMap(effect -> GearEffect.unable(effect, slot, settings.engine())));
    }

    /** What the protection it costs pays for. */
    private static double strength(EffectData effect, double share, ArmorConfig config) {
        return strength(
                share,
                effect.price().price(),
                effect.maximum().orElse(Double.POSITIVE_INFINITY),
                config);
    }

    static double strength(double share, Price price, double maximum, ArmorConfig config) {
        double points = share * config.effects().armor();
        return Math.min(points / price.pointsPerUnit(1), maximum);
    }

    /** The armor points the tier adds. */
    static double bonus(ItemStack stack, ArmorConfig config) {
        return roll(stack).tier().map(config.found()::armor).orElse(0.0);
    }

    /** The armor points its effects cost. One that can't act costs nothing. */
    static double cost(ItemStack stack, EquipmentSlot slot, ArmorSettings settings) {
        List<RolledEffect> rolled = roll(stack).effects();
        HolderLookup.Provider registries = ArmorRegistries.current();
        if (rolled.isEmpty() || registries == null) {
            return 0;
        }
        double share = 0;
        for (RolledEffect effect : rolled) {
            GearEffect found = effect(effect, gearSlot(slot), registries, settings);
            if (found.data().isPresent() && found.asleep().isEmpty()) {
                share += effect.share();
            }
        }
        // No piece protects less than nothing.
        return Math.min(
                share * settings.config().effects().armor(), own(stack, slot, Attributes.ARMOR));
    }

    /**
     * What the roll and the material of our own pieces change, next to the item's own modifiers.
     * Nothing is written into the item, so its own values, a smithing upgrade and other mods'
     * changes stay as they are.
     */
    public static void addModifiers(
            ItemStack stack,
            EquipmentSlot slot,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        ArmorRoll roll = roll(stack);
        boolean rolled = roll.tier().isPresent() || !roll.effects().isEmpty();
        ShellMaterial.Trade trade = Shells.trade(stack);
        if (!rolled && trade.equals(ShellMaterial.Trade.NONE)
                || !slot(stack).equals(Optional.of(slot))) {
            return;
        }
        ArmorSettings settings = ArmorSettings.shown();
        // Handed out even at 0: the game takes off by the same list, and the settings may have
        // changed since it was put on.
        if (roll.tier().isPresent()) {
            consumer.accept(
                    Attributes.ARMOR, modifier("tier/", slot, bonus(stack, settings.config())));
        }
        if (!roll.effects().isEmpty()) {
            consumer.accept(
                    Attributes.ARMOR, modifier("effects/", slot, -cost(stack, slot, settings)));
        }
        if (trade.armor() < 0) {
            consumer.accept(Attributes.ARMOR, modifier(MATERIAL, slot, trade.armor()));
        }
        if (trade.knockbackResistance() > 0) {
            consumer.accept(
                    Attributes.KNOCKBACK_RESISTANCE,
                    modifier(MATERIAL, slot, trade.knockbackResistance()));
        }
        if (trade.damage() != 1) {
            consumer.accept(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(
                            SlopArmor.id(MATERIAL + slot.getName()),
                            trade.damage() - 1,
                            // These add up, so four pieces take four times as much as one.
                            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    private static AttributeModifier modifier(String kind, EquipmentSlot slot, double amount) {
        return new AttributeModifier(
                // One for each slot, or two pieces would replace each other's.
                SlopArmor.id(kind + slot.getName()), amount, AttributeModifier.Operation.ADD_VALUE);
    }
}
