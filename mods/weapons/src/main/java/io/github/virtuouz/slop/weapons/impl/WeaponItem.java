package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/** A sword, dagger or hammer. All its numbers come from data and the weapon component. */
public final class WeaponItem extends Item {
    private static final String[] TIERS = {"I", "II", "III", "IV", "V"};
    // As good at the enchanting table as netherite.
    private static final int ENCHANTABILITY = 15;
    // Until the material says otherwise.
    private static final int DURABILITY = 250;

    WeaponItem() {
        super(new Item.Properties().durability(DURABILITY));
    }

    @Override
    public void inventoryTick(
            ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        Weapons.refresh(stack, level.registryAccess());
        if (selected && entity instanceof LivingEntity living) {
            TwoHanded.stopOffHandUse(living);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    /**
     * Vanilla's item tags say what may fit, and the enchantment tag {@code
     * slop_weapons:unfit/<item>} takes out what does nothing with this kind of weapon.
     */
    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context) {
        TagKey<Enchantment> unfit =
                TagKey.create(
                        Registries.ENCHANTMENT,
                        BuiltInRegistries.ITEM.getKey(this).withPrefix("unfit/"));
        return !enchantment.is(unfit) && super.canBeEnchantedWith(stack, enchantment, context);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        HolderLookup.Provider registries = context.registries();
        if (registries == null) {
            return;
        }
        WeaponData data = Weapons.data(stack);
        Weapons.named(registries, stack)
                .flatMap(Named::lore)
                .ifPresent(lore ->
                        TooltipLines.add(
                                lines,
                                lore.copy()
                                        .withStyle(
                                                ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        Optional<Rarity> rarity =
                data.rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id));

        MutableComponent tier =
                Component.translatable("tooltip.slop_weapons.tier", roman(Tiers.of(data.score())));
        boolean preview = stack.has(WeaponComponent.PREVIEW);
        data.rarity()
                .ifPresent(id -> tier.append(" - ").append(name("rarity", id, rarity.isPresent())));
        if (preview) {
            tier.append(" - ???");
        }
        lines.add(
                rarity.map(found -> tier.withStyle(style -> style.withColor(found.color())))
                        .orElseGet(() -> tier.withStyle(ChatFormatting.GRAY)));

        if (WeaponRegistries.typeOf(registries, this).map(WeaponType::twoHanded).orElse(false)
                && !Weapons.oneHanded(registries, stack)) {
            lines.add(line("tooltip.slop_weapons.two_handed"));
        }
        for (Optional<ResourceLocation> part : List.of(data.blade(), data.handle())) {
            part.ifPresent(id ->
                    TooltipLines.add(
                            lines,
                            name(
                                            "part",
                                            id,
                                            WeaponRegistries.get(
                                                            registries, WeaponRegistries.PARTS, id)
                                                    .isPresent())
                                    .withStyle(ChatFormatting.GRAY)));
        }
        data.material()
                .ifPresent(id -> {
                    Optional<Material> material = Weapons.material(registries, stack);
                    MutableComponent name = name("material", id, material.isPresent());
                    TooltipLines.add(
                            lines,
                            material.map(found ->
                                            name.withStyle(style -> style.withColor(found.color())))
                                    .orElseGet(() -> name.withStyle(ChatFormatting.GRAY)));
                });
        Weapons.shownEffects(stack, registries)
                .forEach(effect -> GearTooltip.effect(lines, effect));
        if (preview) {
            AnvilReroll.describe(lines, data, registries);
        } else {
            GemTooltip.add(lines, stack, registries, Network.viewer());
        }

        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component != null && component.data().isEmpty()) {
            lines.add(line("tooltip.slop_weapons.damaged_data").withStyle(ChatFormatting.RED));
        }
        if (Weapons.isBroken(stack)) {
            lines.add(line("tooltip.slop_weapons.broken").withStyle(ChatFormatting.RED));
        }
    }

    static String roman(int tier) {
        return TIERS[tier - 1];
    }

    private static MutableComponent line(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    static MutableComponent name(String kind, ResourceLocation id, boolean known) {
        return known
                ? Component.translatable(Util.makeDescriptionId(kind, id))
                : Component.translatable("tooltip.slop_weapons.unknown." + kind, id.toString());
    }
}
