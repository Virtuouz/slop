package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * How heavy armor is. Two item tags say it for a piece, and the worn pieces together make the
 * weight that counts. What it changes is done by the combat engine, see {@link ArmorWeight}.
 */
public enum Weight {
    LIGHT,
    MEDIUM,
    HEAVY;

    private static final TagKey<Item> LIGHT_PIECES =
            TagKey.create(Registries.ITEM, SlopArmor.id("weight/light"));
    private static final TagKey<Item> HEAVY_PIECES =
            TagKey.create(Registries.ITEM, SlopArmor.id("weight/heavy"));
    private static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);

    static void register() {
        ArmorWeight.provide(player -> {
            WeightSettings settings = ArmorConfig.file().get().weight();
            return worn(player, settings).changes(settings);
        });
    }

    /** The weight of one piece. In both tags or in none, it is medium. */
    public static Weight of(ItemStack stack) {
        boolean light = stack.is(LIGHT_PIECES);
        return light == stack.is(HEAVY_PIECES) ? MEDIUM : light ? LIGHT : HEAVY;
    }

    /** The weight of everything the player wears. An empty slot counts like a medium piece. */
    public static Weight worn(Player player, WeightSettings settings) {
        if (!settings.enabled()) {
            return MEDIUM;
        }
        int heavier = 0;
        for (EquipmentSlot slot : SLOTS) {
            heavier += of(player.getItemBySlot(slot)).ordinal() - MEDIUM.ordinal();
        }
        return heavier >= settings.pieces()
                ? HEAVY
                : heavier <= -settings.pieces() ? LIGHT : MEDIUM;
    }

    /** What it changes, for the combat engine. */
    public ArmorWeight changes(WeightSettings settings) {
        return switch (this) {
            case LIGHT -> settings.light();
            case MEDIUM -> ArmorWeight.NONE;
            case HEAVY -> settings.heavy();
        };
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    Component title() {
        return Component.translatable("weight.slop_armor." + key());
    }
}
