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
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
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
        if (!(stack.getItem() instanceof MeleeWeapon || stack.getItem() instanceof CastingWeapon)
                || !stack.isEnchanted()) {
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
        if (!TooltipLines.grouped()) {
            totals(lines, stack, registries, false);
        }
    }

    /** Replace just the main hand's attack modifiers. Leave other attributes and slots intact. */
    public static void summary(
            List<Component> lines, ItemStack stack, HolderLookup.Provider registries) {
        if (!(stack.getItem() instanceof WeaponItem || Weapons.isRolled(stack))
                || stack.has(WeaponComponent.PREVIEW)
                || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) return;
        int start = 1;
        while (start < lines.size() && !key(lines.get(start)).equals("item.modifiers.mainhand"))
            start++;
        if (start == lines.size()) return;
        boolean attack = false;
        for (int i = start + 1; i < lines.size(); ) {
            Component part = lines.get(i);
            if (!part.getSiblings().isEmpty() && key(part).isEmpty())
                part = part.getSiblings().getFirst();
            if (!(part.getContents() instanceof TranslatableContents text)
                    || !text.getKey().startsWith("attribute.modifier.")) break;
            if (text.getArgs().length == 2
                    && text.getArgs()[1] instanceof Component name
                    && (key(name).equals(Attributes.ATTACK_DAMAGE.value().getDescriptionId())
                            || key(name)
                                    .equals(Attributes.ATTACK_SPEED.value().getDescriptionId()))) {
                lines.remove(i);
                attack = true;
            } else i++;
        }
        if (!attack) return;
        lines.remove(start);
        if (start > 1 && lines.get(start - 1).getString().isEmpty()) lines.remove(start - 1);
        totals(lines, stack, registries, true);
    }

    private static String key(Component line) {
        return line.getContents() instanceof TranslatableContents text ? text.getKey() : "";
    }

    private static void totals(
            List<Component> lines,
            ItemStack stack,
            HolderLookup.Provider registries,
            boolean summary) {
        if (stack.getItem() instanceof BowWeapon) return;
        ItemEnchantments enchantments =
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        double perHit = stack.getItem() instanceof WeaponItem ? perHit(registries, stack) : 1;
        var hand = OtherKinds.hand(stack);
        double damage =
                stack.getItem() instanceof CastingWeapon
                        ? Numbers.of(stack, registries).damage()
                        : hand.damage();
        if (enchantments.isEmpty() || perHit <= 0) {
            if (summary) stats(lines, damage, hand.speed());
            return;
        }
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
        if (summary) {
            stats(lines, damage + (always - sword) * perHit, hand.speed());
        } else if (always != sword) {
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

    /** Full draw before flight and perfect timing. Shot.share divides Power across the volley. */
    static double shot(ItemStack stack, HolderLookup.Provider registries, double damage) {
        if (damage == 0 || stack.getEnchantments().isEmpty()) return damage;
        var limbs = BowWeapon.limbs(stack, registries);
        double scale = limbs.arrowSpeed() * limbs.arrows().map(many -> many.count()).orElse(1);
        double base = damage / scale;
        RandomSource random = RandomSource.create(0);
        for (var entry : stack.getEnchantments().entrySet()) {
            for (var effect : effects(entry.getKey())) {
                if (effect.requirements().isEmpty() || entry.getKey().is(Enchantments.POWER)) {
                    base = effect.effect().process(entry.getIntValue(), random, (float) base);
                }
            }
        }
        return damage + (base - damage / scale) * limbs.arrowSpeed();
    }

    private static void stats(List<Component> lines, double damage, double speed) {
        Component hit =
                Component.translatable(
                        "attribute.modifier.equals.0",
                        ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(damage),
                        Component.translatable(
                                Attributes.ATTACK_DAMAGE.value().getDescriptionId()));
        Component rate =
                Component.translatable(
                        "attribute.modifier.equals.0",
                        ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(speed),
                        Component.translatable(Attributes.ATTACK_SPEED.value().getDescriptionId()));
        TooltipLines.title(
                lines,
                TooltipLines.Kind.STATS,
                Component.empty().append(hit).append("  ·  ").append(rate).withColor(0x91c89e));
    }

    private static void add(List<Component> lines, Component line) {
        TooltipLines.detail(
                lines,
                TooltipLines.Kind.ENCHANTMENT,
                Component.literal(" ").append(line).withStyle(ChatFormatting.GRAY));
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
