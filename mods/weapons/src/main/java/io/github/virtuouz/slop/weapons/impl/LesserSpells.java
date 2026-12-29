package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A free effect in its own slot. The material pays for the slot even when it is empty. */
public final class LesserSpells {
    private LesserSpells() {}

    public static boolean exist() {
        return true;
    }

    public static double chance(HolderLookup.Provider registries, WeaponData data) {
        return Trades.of(registries, data, true, exist()).spellChance();
    }

    static WeaponData roll(
            HolderLookup.Provider registries, WeaponData data, Item item, RandomSource random) {
        double chance = chance(registries, data);
        if (chance <= 0 || random.nextDouble() >= chance) {
            return data.withSpell(Optional.empty());
        }
        var choices =
                GearRolls.all(registries, WeaponRegistries.SPELLS).stream()
                        .filter(entry -> fits(registries, item, entry.value()))
                        .filter(entry ->
                                GearEffect.unable(
                                                entry.value(),
                                                GearSlot.WEAPON,
                                                CombatSignals.isActive())
                                        .isEmpty())
                        .toList();
        return data.withSpell(GearRolls.pick(choices, entry -> 1, random).map(GearRolls.Entry::id));
    }

    private static boolean fits(HolderLookup.Provider registries, Item item, EffectData spell) {
        return spell.types().isEmpty()
                || Kinds.of(registries).of(item).filter(kind -> kind.takes(spell)).isPresent();
    }

    private static boolean arcane(HolderLookup.Provider registries, ItemStack stack) {
        for (Part.Slot part : Part.Slot.values()) {
            if (Weapons.material(registries, stack, part)
                    .filter(material -> material.family().equals(MaterialFamily.ARCANE))
                    .isPresent()) {
                return true;
            }
        }
        return false;
    }

    static Optional<GearEffect> of(HolderLookup.Provider registries, ItemStack stack) {
        return of(registries, stack, CombatSignals.isActive());
    }

    /** The spell with its sleep reason, using the server’s combat setting for tooltips. */
    public static Optional<GearEffect> of(
            HolderLookup.Provider registries, ItemStack stack, boolean engine) {
        if (!(stack.getItem() instanceof WeaponItem)) {
            return Optional.empty();
        }
        return Weapons.data(stack)
                .spell()
                .map(id -> {
                    Optional<EffectData> spell =
                            WeaponRegistries.get(registries, WeaponRegistries.SPELLS, id);
                    Optional<Component> asleep =
                            spell.flatMap(data -> asleep(registries, stack, data, engine));
                    return new GearEffect(id, spell, 1, asleep);
                });
    }

    private static Optional<Component> asleep(
            HolderLookup.Provider registries, ItemStack stack, EffectData spell, boolean engine) {
        if (Weapons.isBroken(stack)) {
            return Optional.of(Component.translatable("tooltip.slop_weapons.asleep.broken"));
        }
        if (!arcane(registries, stack)) {
            return Optional.of(Component.translatable("tooltip.slop_weapons.asleep.arcane"));
        }
        if (!fits(registries, stack.getItem(), spell)) {
            return Optional.of(
                    Component.translatable(
                            "tooltip.slop_weapons.asleep.kind", stack.getItem().getDescription()));
        }
        return GearEffect.unable(spell, GearSlot.WEAPON, engine);
    }

    static void describe(List<Component> lines, HolderLookup.Provider registries, ItemStack stack) {
        Optional<GearEffect> found = of(registries, stack, Network.shown().engine());
        if (found.isEmpty()) {
            if (arcane(registries, stack)) {
                TooltipLines.title(
                        lines,
                        Kind.EFFECT,
                        Component.translatable("tooltip.slop_weapons.spell.empty")
                                .withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }
        GearEffect spell = found.get();
        var name =
                Component.translatable(
                        "tooltip.slop_weapons.spell",
                        Component.translatableWithFallback(
                                spell.id().toLanguageKey("effect"), spell.id().toString()));
        spell.asleep().ifPresent(reason -> name.append(" - ").append(reason));
        if (spell.data().isEmpty()) {
            name.append(" - ").append(Component.translatable("tooltip.slop_weapons.spell.missing"));
        }
        TooltipLines.title(
                lines,
                Kind.EFFECT,
                name.withStyle(
                        spell.data().isPresent() && spell.asleep().isEmpty()
                                ? ChatFormatting.LIGHT_PURPLE
                                : ChatFormatting.GRAY));
        spell.data()
                .ifPresent(data -> {
                    var detail =
                            Component.literal(" ")
                                    .append(GearTooltip.describe(data, spell.strength()));
                    if (data.cooldown() > 0) {
                        detail.append(
                                Component.translatable(
                                        "tooltip.slop_weapons.spell.rest",
                                        SpellActions.shown(data.cooldown())));
                    }
                    TooltipLines.detail(lines, Kind.EFFECT, detail.withStyle(ChatFormatting.GRAY));
                });
    }
}
