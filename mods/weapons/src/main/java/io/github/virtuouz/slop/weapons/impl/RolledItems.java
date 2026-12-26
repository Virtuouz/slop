package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * What a rolled {@link Base} does to vanilla's and other mods' weapons. Nothing is written on
 * another item: its numbers are asked for and changed on the way. So a smithing upgrade keeps the
 * roll, and without this mod the item is what it always was.
 */
public final class RolledItems {
    private RolledItems() {}

    /** The roll of an item that isn't ours, if it has one. Asked very often. */
    private static Optional<Base> other(ItemStack stack) {
        return stack.has(DataComponents.CUSTOM_DATA) && !(stack.getItem() instanceof WeaponItem)
                ? OtherRoll.read(stack).flatMap(OtherRoll::base)
                : Optional.empty();
    }

    /** The durability with its roll. */
    public static int durability(ItemStack stack, int usual) {
        return usual <= 0
                ? usual
                : other(stack)
                        .map(base -> Math.max(1, (int) Math.round(usual * base.durability())))
                        .orElse(usual);
    }

    /**
     * What hears of the item's own attributes in the main hand, with its roll in them. Damage and
     * speed count with what a player has without a weapon, as tooltips show them; those numbers go
     * into the first modifier, and every other one is scaled.
     */
    public static BiConsumer<Holder<Attribute>, AttributeModifier> modifiers(
            ItemStack stack, BiConsumer<Holder<Attribute>, AttributeModifier> usual) {
        Optional<Base> rolled = other(stack);
        if (rolled.isEmpty()) {
            return usual;
        }
        Base base = rolled.get();
        boolean[] seen = new boolean[2];
        return (attribute, modifier) -> {
            boolean damage = attribute.equals(Attributes.ATTACK_DAMAGE);
            if (!damage && !attribute.equals(Attributes.ATTACK_SPEED)
                    || modifier.operation() != AttributeModifier.Operation.ADD_VALUE) {
                usual.accept(attribute, modifier);
                return;
            }
            int which = damage ? 0 : 1;
            double factor = damage ? base.damage() : base.speed();
            double bare = damage ? Weapons.PLAYER_DAMAGE : Weapons.PLAYER_ATTACK_SPEED;
            double amount = modifier.amount() * factor + (seen[which] ? 0 : bare * (factor - 1));
            seen[which] = true;
            usual.accept(
                    attribute, new AttributeModifier(modifier.id(), amount, modifier.operation()));
        };
    }

    /** The reach it rolled, which is a modifier of its own. */
    public static void reach(
            ItemStack stack, BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        other(stack)
                .filter(base -> base.reach() != 1)
                .ifPresent(base ->
                        consumer.accept(
                                Attributes.ENTITY_INTERACTION_RANGE,
                                new AttributeModifier(
                                        Weapons.REACH,
                                        Weapons.PLAYER_REACH * (base.reach() - 1),
                                        AttributeModifier.Operation.ADD_VALUE)));
    }

    /**
     * Whether vanilla's tooltip leaves this line out. It would show what a roll adds to the reach;
     * {@link Numbers} says the whole reach instead.
     */
    public static boolean isHidden(ItemStack stack, AttributeModifier modifier) {
        return modifier.is(Weapons.REACH)
                && (stack.getItem() instanceof WeaponItem || other(stack).isPresent());
    }
}
