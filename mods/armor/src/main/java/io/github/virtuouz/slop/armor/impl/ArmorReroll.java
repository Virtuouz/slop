package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.GearReroll;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A new rarity and new effects at the anvil. Everything else about the piece stays: base, name,
 * wear, enchantments and trim.
 */
final class ArmorReroll implements GearReroll {
    static final GearReroll REROLL = new ArmorReroll();

    /** Marks the anvil's stand-in for a roll that hasn't happened yet. */
    static final DataComponentType<Unit> PREVIEW =
            DataComponentType.<Unit>builder()
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE))
                    .build();

    private static final TagKey<Item> MATERIAL =
            TagKey.create(Registries.ITEM, SlopArmor.id("reroll_material"));

    private ArmorReroll() {}

    static void register() {
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE, SlopArmor.id("reroll_preview"), PREVIEW);
    }

    private static ArmorConfig config(Player player) {
        return player.level().isClientSide()
                ? ArmorSettings.shown().config()
                : ArmorConfig.file().get();
    }

    @Override
    public DataComponentType<Unit> preview() {
        return PREVIEW;
    }

    /** A damaged piece with its own repair material is repaired, not rolled. */
    @Override
    public boolean accepts(Player player, ItemStack armor, ItemStack material) {
        ArmorConfig config = config(player);
        return paid(material, config.rerollMaterials())
                && Armor.canRoll(armor, config)
                // What has a roll that can't be read is left alone.
                && (!ArmorRoll.present(armor) || ArmorRoll.read(armor).isPresent())
                && ArmorRoller.fewestGemSlots(player.registryAccess()).isPresent()
                && !(armor.isDamaged() && armor.getItem().isValidRepairItem(armor, material));
    }

    @Override
    public boolean paid(ItemStack material, int count) {
        return material.is(MATERIAL) && material.getCount() >= count;
    }

    @Override
    public int materials(Player player) {
        return config(player).rerollMaterials();
    }

    @Override
    public int levels(Player player) {
        return config(player).rerollLevels();
    }

    @Override
    public void hide(Player player, ItemStack standIn) {
        ArmorRoll roll = Armor.roll(standIn);
        Optional<ArmorBase> base =
                ArmorRoll.present(standIn)
                        ? roll.base()
                        : Optional.of(ArmorBase.of(Armor.materialLevel(standIn), 1));
        new ArmorRoll(roll.tier(), Optional.empty(), List.of(), roll.gems(), base).write(standIn);
    }

    @Override
    public void roll(Player player, ItemStack standIn) {
        ArmorRoller.roll(standIn, player.registryAccess(), player.getRandom(), Optional.empty());
    }
}
