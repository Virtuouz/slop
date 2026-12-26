package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * How heavy armor is. Two item tags say it for a piece, and the worn pieces together make the
 * weight that counts. What it changes is done by the combat engine, see {@link ArmorWeight}.
 */
public enum Weight implements StringRepresentable {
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
            return with(worn(player, settings).changes(settings), Shells.trade(player));
        });
    }

    /** What the materials change about blocks comes on top of the weight. */
    private static ArmorWeight with(ArmorWeight weight, ShellMaterial.Trade trade) {
        // As for nearly everyone, and it is asked often.
        if (trade.equals(ShellMaterial.Trade.NONE)) {
            return weight;
        }
        return new ArmorWeight(
                weight.rollCost(),
                weight.staminaDelay(),
                weight.blockLeak() * trade.blockLeak(),
                weight.blockCost() * trade.blockCost(),
                weight.armor(),
                weight.knockbackResistance());
    }

    /**
     * The weight of one piece. Our own armor weighs what its shell does. Other armor in both tags
     * or in none is medium.
     */
    public static Weight of(ItemStack stack) {
        if (stack.getItem() instanceof ShellArmor) {
            HolderLookup.Provider registries = ArmorRegistries.current();
            return registries == null
                    ? MEDIUM
                    : Shells.weight(registries, ShellArmor.fit(stack)).orElse(MEDIUM);
        }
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

    @Override
    public String getSerializedName() {
        return key();
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("weight.slop_armor." + key());
    }
}
