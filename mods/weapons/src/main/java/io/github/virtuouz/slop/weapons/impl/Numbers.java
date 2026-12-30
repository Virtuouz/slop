package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * What a weapon does in the main hand, as numbers that players read. Nothing here says what is
 * usual or what was rolled. What isn't there is 0.
 *
 * @param knockback the knockback resistance as vanilla's tooltips write it, 10 for all of it
 * @param blocked how much its block stops of a hit of {@link WeaponGuard.Block#HIT}
 * @param stamina what that costs
 */
record Numbers(
        double damage,
        double speed,
        double reach,
        double length,
        double armor,
        double knockback,
        double blocked,
        double stamina,
        int durability) {

    static Numbers of(ItemStack stack, HolderLookup.Provider registries) {
        WeaponGuard.Block block =
                (registries instanceof RegistryAccess access
                                ? WeaponGuard.block(
                                        access, stack, Trades.guardOf(registries, stack))
                                : Optional.<WeaponGuard.Block>empty())
                        .orElse(new WeaponGuard.Block(0, 0));
        if (stack.getItem() instanceof CastingWeapon) {
            var stats = Weapons.shot(stack, registries, Network.shown());
            return new Numbers(
                    Weapons.isBroken(stack) ? 0 : stats.damage(),
                    stats.attackSpeed(),
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    stack.getMaxDamage());
        }
        if (stack.getItem() instanceof BowWeapon bow) {
            var stats = Weapons.shot(stack, registries, Network.shown());
            return new Numbers(
                    Weapons.isBroken(stack)
                            ? 0
                            : Enchanting.shot(stack, registries, stats.damage()),
                    20.0 / bow.drawTicks(stack, registries),
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    stack.getMaxDamage());
        }
        return new Numbers(
                Weapons.PLAYER_DAMAGE + added(stack, Attributes.ATTACK_DAMAGE),
                Weapons.PLAYER_ATTACK_SPEED + added(stack, Attributes.ATTACK_SPEED),
                Weapons.PLAYER_REACH + added(stack, Attributes.ENTITY_INTERACTION_RANGE),
                Sizes.length(stack, registries, null).orElse(0),
                added(stack, Attributes.ARMOR),
                added(stack, Attributes.KNOCKBACK_RESISTANCE) * 10,
                block.stopped(),
                block.stamina(),
                stack.isDamageableItem() ? stack.getMaxDamage() : 0);
    }

    private static double added(ItemStack stack, Holder<Attribute> wanted) {
        double[] sum = {0};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    if (attribute.equals(wanted)
                            && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                        sum[0] += modifier.amount();
                    }
                });
        return sum[0];
    }

    /** What vanilla's own lines leave out: reach, block and durability. */
    void describe(List<Component> lines) {
        if (reach == 0)
            TooltipLines.title(
                    lines,
                    Kind.STATS,
                    Component.translatable(
                                    "tooltip.slop_weapons.base.shot",
                                    number(damage),
                                    number(1 / speed))
                            .withColor(0x91c89e));
        else if (length > 0) add(lines, "length", number(length));
        else add(lines, "reach", number(reach));
        if (blocked > 0) {
            add(lines, "block", rough(blocked), rough(stamina));
        }
        if (durability > 0) {
            add(lines, "durability", number(durability));
        }
    }

    private static void add(List<Component> lines, String what, Object... numbers) {
        TooltipLines.detail(
                lines,
                Kind.PARTS,
                Component.translatable("tooltip.slop_weapons.base." + what, numbers)
                        .withStyle(ChatFormatting.GRAY));
    }

    /** Every number that differs from before, what gets better first. */
    List<Component> since(Numbers before) {
        List<Component> better = new ArrayList<>();
        List<Component> worse = new ArrayList<>();
        change("damage", before.damage, damage, better, worse);
        change("speed", before.speed, speed, better, worse);
        if (length > 0 && before.length > 0) change("length", before.length, length, better, worse);
        else change("reach", before.reach, reach, better, worse);
        // Without a block on one side there is nothing to compare.
        if (blocked > 0 && before.blocked > 0) {
            change(
                    "block",
                    rough(before.blocked),
                    rough(blocked),
                    blocked > before.blocked,
                    better,
                    worse);
            change(
                    "stamina",
                    rough(before.stamina),
                    rough(stamina),
                    stamina < before.stamina,
                    better,
                    worse);
        }
        change("armor", before.armor, armor, better, worse);
        change("knockback", before.knockback, knockback, better, worse);
        change("durability", before.durability, durability, better, worse);
        better.addAll(worse);
        return better;
    }

    private static void change(
            String what, double was, double is, List<Component> better, List<Component> worse) {
        change(what, number(was), number(is), is > was, better, worse);
    }

    private static void change(
            String what,
            String was,
            String is,
            boolean gain,
            List<Component> better,
            List<Component> worse) {
        // Not what only differs in digits that nobody sees.
        if (was.equals(is)) {
            return;
        }
        (gain ? better : worse)
                .add(
                        Component.translatable("workbench.slop_weapons.change." + what, is, was)
                                .withStyle(gain ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
    }

    /** Enough for a hit that is never exactly 10. */
    private static String rough(double value) {
        return number(Math.round(value * 10) / 10.0);
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return text.replaceAll("\\.?0+$", "");
    }
}
