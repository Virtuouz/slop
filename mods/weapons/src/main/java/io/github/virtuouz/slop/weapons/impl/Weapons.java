package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponBase;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Writes what a weapon does into vanilla's components, from what was rolled and today's data. */
public final class Weapons {
    private static final ResourceLocation REACH =
            ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "reach");
    // What a player does without a weapon; vanilla's modifiers add to it.
    private static final double PLAYER_DAMAGE = 1;
    private static final double PLAYER_ATTACK_SPEED = 4;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Weapons() {}

    public static WeaponData data(ItemStack stack) {
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        return component == null ? WeaponData.PLAIN : component.data().orElse(WeaponData.PLAIN);
    }

    /** Used up, but kept: it does next to nothing until it is repaired. */
    public static boolean isBroken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    public static Optional<Material> material(HolderLookup.Provider registries, ItemStack stack) {
        return data(stack)
                .material()
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id));
    }

    /**
     * Brings a weapon's vanilla components up to date. Nothing is written that is already right,
     * and a weapon whose type has no data keeps what it has.
     */
    public static void refresh(ItemStack stack, HolderLookup.Provider registries) {
        // Only commands can put them there.
        if (!stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
            stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        }
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component != null && component.data().isEmpty()) {
            warn("A broken weapon became tier I: " + component.error());
        }
        Optional<WeaponType> type = WeaponRegistries.typeOf(registries, stack.getItem());
        if (type.isEmpty()) {
            return;
        }

        material(registries, stack)
                .ifPresent(material -> {
                    if (stack.getMaxDamage() != material.durability()) {
                        stack.set(DataComponents.MAX_DAMAGE, material.durability());
                        stack.setDamageValue(stack.getDamageValue());
                    }
                });

        ItemAttributeModifiers modifiers = modifiers(stack, registries, type.get());
        if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        }
    }

    private static ItemAttributeModifiers modifiers(
            ItemStack stack, HolderLookup.Provider registries, WeaponType type) {
        WeaponData data = data(stack);
        List<Double> shares = new ArrayList<>();
        double speedFactor = 1;
        double reach = 0;
        for (Optional<ResourceLocation> id : List.of(data.blade(), data.handle())) {
            Optional<Part> part =
                    id.flatMap(
                            key -> WeaponRegistries.get(registries, WeaponRegistries.PARTS, key));
            if (part.isPresent()) {
                shares.add(part.get().share());
                speedFactor *= part.get().speedFactor();
                reach += part.get().reach();
            }
        }

        WeaponConfig config = WeaponConfig.file().get();
        ScoreSettings settings =
                new ScoreSettings(
                        WeaponRegistries.curve(registries), config.powerScale(), config.maxShare());
        // No effect exists yet, so none takes a part of the budget.
        WeaponStats stats =
                Scores.buildOrPlain(
                        settings,
                        data.score(),
                        new WeaponBase(type.attackSpeed(), speedFactor, type.damageFactor()),
                        shares,
                        List.of(),
                        Weapons::warn);

        boolean broken = isBroken(stack);
        ItemAttributeModifiers.Builder builder =
                ItemAttributeModifiers.builder()
                        .add(
                                Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_DAMAGE_ID,
                                        broken ? 0 : stats.damage() - PLAYER_DAMAGE,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(
                                Attributes.ATTACK_SPEED,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_SPEED_ID,
                                        stats.attackSpeed() - PLAYER_ATTACK_SPEED,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND);
        if (reach > 0 && !broken) {
            builder.add(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(REACH, reach, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        return builder.build();
    }

    private static void warn(String message) {
        // Weapons are looked at every tick.
        if (LOGGED.add(message)) {
            SlopWeapons.LOGGER.warn(message);
        }
    }
}
