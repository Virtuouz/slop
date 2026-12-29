package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.weapons.api.score.EnchantmentPower;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.effects.EnchantmentValueEffect;

/** Enchantments on our weapons. How much they count is up to {@link EnchantmentPower}. */
public final class Enchanting {
    private Enchanting() {}

    /**
     * The damage of a hit with the stack's enchantments. Another item's stays what vanilla makes
     * it, and a broken weapon gains nothing.
     *
     * @param enchantments what vanilla makes of a hit's damage with this stack
     */
    public static float damage(
            HolderLookup.Provider registries,
            ItemStack stack,
            float damage,
            UnaryOperator<Float> enchantments) {
        if (!(stack.getItem() instanceof MeleeWeapon) || !stack.isEnchanted()) {
            return enchantments.apply(damage);
        }
        return (float)
                EnchantmentPower.damage(
                        damage,
                        perHit(registries, stack),
                        sword -> enchantments.apply((float) sword));
    }

    private static double perHit(HolderLookup.Provider registries, ItemStack stack) {
        if (Weapons.isBroken(stack)) {
            return 0;
        }
        return WeaponRegistries.typeOf(registries, stack.getItem())
                .map(type -> EnchantmentPower.perHit(Weapons.base(stack, registries, type)))
                // Without data there is nothing to scale by.
                .orElse(1.0);
    }

    /**
     * The damage with enchantments, for the tooltip, indented under their list. What only hurts
     * some targets, as Smite does, gets its own line. The player's game can't ask vanilla, so the
     * effects are read here.
     */
    public static void describe(
            List<Component> lines, ItemStack stack, HolderLookup.Provider registries) {
        if (stack.getItem() instanceof BowWeapon) return;
        ItemEnchantments enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        double perHit = perHit(registries, stack);
        if (enchantments.isEmpty() || perHit <= 0) {
            return;
        }
        double damage = OtherKinds.hand(stack).damage();
        double sword = damage / perHit;
        RandomSource random = RandomSource.create(0);
        double always = sword;
        List<Holder<Enchantment>> some = new ArrayList<>();
        for (var entry : enchantments.entrySet()) {
            boolean conditional = false;
            for (ConditionalEffect<EnchantmentValueEffect> effect : effects(entry.getKey())) {
                if (effect.requirements().isPresent()) {
                    conditional = true;
                } else {
                    always = effect.effect().process(entry.getIntValue(), random, (float) always);
                }
            }
            if (conditional) {
                some.add(entry.getKey());
            }
        }
        if (always != sword) {
            add(
                    lines,
                    Component.translatable(
                            "tooltip.slop_weapons.enchanted_damage",
                            shown(damage + (always - sword) * perHit)));
        }
        for (Holder<Enchantment> enchantment : some) {
            double value = always;
            for (ConditionalEffect<EnchantmentValueEffect> effect : effects(enchantment)) {
                if (effect.requirements().isPresent()) {
                    value =
                            effect.effect()
                                    .process(
                                            enchantments.getLevel(enchantment),
                                            random,
                                            (float) value);
                }
            }
            add(
                    lines,
                    Component.translatable(
                            against(enchantment),
                            shown(damage + (value - sword) * perHit),
                            enchantment.value().description()));
        }
    }

    private static void add(List<Component> lines, Component line) {
        TooltipLines.add(lines, Component.literal(" ").append(line).withStyle(ChatFormatting.GRAY));
    }

    /**
     * The line for one enchantment's targets. A language may name them, as {@code
     * tooltip.slop_weapons.enchanted_damage.some.<namespace>.<enchantment>}, which spares saying
     * the enchantment's name right below the list.
     */
    private static String against(Holder<Enchantment> enchantment) {
        String any = "tooltip.slop_weapons.enchanted_damage.some";
        return enchantment
                .unwrapKey()
                .map(key -> key.location().toLanguageKey(any))
                .filter(Language.getInstance()::has)
                .orElse(any);
    }

    private static List<ConditionalEffect<EnchantmentValueEffect>> effects(
            Holder<Enchantment> enchantment) {
        return enchantment.value().getEffects(EnchantmentEffectComponents.DAMAGE);
    }

    private static String shown(double damage) {
        return Double.toString(Math.round(damage * 10) / 10.0);
    }

    /** Enchants a found weapon as an enchanting table of the configured level would, if any. */
    static ItemStack found(ItemStack stack, RegistryAccess registries, RandomSource random) {
        int levels = WeaponConfig.file().get().foundEnchantLevels();
        if (levels == 0 || stack.isEmpty()) {
            return stack;
        }
        return EnchantmentHelper.enchantItem(
                random,
                stack,
                levels,
                registries,
                registries
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getTag(EnchantmentTags.ON_RANDOM_LOOT));
    }
}
