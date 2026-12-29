package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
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

/** One kind of weapon, such as a sword. All its numbers come from data and the weapon component. */
public final class WeaponItem extends Item {
    // As good at the enchanting table as netherite.
    private static final int ENCHANTABILITY = 15;
    // Until the material says otherwise.
    private static final int DURABILITY = 250;

    private static final TagKey<Enchantment> UNFIT =
            TagKey.create(
                    Registries.ENCHANTMENT,
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "unfit/any"));

    WeaponItem() {
        super(new Item.Properties().durability(DURABILITY));
    }

    @Override
    public void inventoryTick(
            ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        Parts.NUMBERS.enter();
        try {
            Weapons.refresh(stack, level.registryAccess());
        } finally {
            Parts.NUMBERS.exit();
        }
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
     * slop_weapons:unfit/<item>} takes out what does nothing with this kind of weapon, {@code
     * unfit/any} what does nothing with any.
     */
    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context) {
        TagKey<Enchantment> unfit =
                TagKey.create(
                        Registries.ENCHANTMENT,
                        BuiltInRegistries.ITEM.getKey(this).withPrefix("unfit/"));
        return !enchantment.is(UNFIT)
                && !enchantment.is(unfit)
                && super.canBeEnchantedWith(stack, enchantment, context);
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
                        TooltipLines.title(
                                lines,
                                Kind.FLAVOR,
                                lore.copy()
                                        .withStyle(
                                                ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        Optional<Rarity> rarity =
                data.rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id));

        boolean preview = stack.has(WeaponComponent.PREVIEW);
        GearTooltip.rarity(lines, data.rarity(), rarity, preview);

        if (Weapons.twoHanded(registries, stack) && !Weapons.oneHanded(registries, stack)) {
            TooltipLines.title(lines, Kind.STATS, line("tooltip.slop_weapons.two_handed"));
        }
        for (Optional<ResourceLocation> part : List.of(data.blade(), data.handle())) {
            part.ifPresent(id ->
                    TooltipLines.detail(
                            lines,
                            Kind.PARTS,
                            name(
                                            "part",
                                            id,
                                            WeaponRegistries.get(
                                                            registries, WeaponRegistries.PARTS, id)
                                                    .isPresent())
                                    .withStyle(ChatFormatting.GRAY)));
        }
        data.material()
                .map(id -> material(registries, id))
                .map(blade ->
                        data.handleMaterial()
                                .map(id ->
                                        line(
                                                "tooltip.slop_weapons.materials",
                                                blade,
                                                material(registries, id)))
                                .orElse(blade))
                .ifPresent(line -> TooltipLines.detail(lines, Kind.PARTS, line));
        // A hidden one has no numbers yet.
        if (!preview) {
            Numbers.of(stack, registries).describe(lines);
        }
        Weapons.shownEffects(stack, registries)
                .forEach(effect -> GearTooltip.effect(lines, effect));
        if (preview) {
            AnvilReroll.describe(lines, data, registries);
        } else {
            LesserSpells.describe(lines, registries, stack);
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

    private static MutableComponent material(
            HolderLookup.Provider registries, ResourceLocation id) {
        Optional<Material> material =
                WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id);
        MutableComponent name = name("material", id, material.isPresent());
        return material.map(
                        found -> name.withStyle(style -> style.withColor(readable(found.color()))))
                .orElseGet(() -> name.withStyle(ChatFormatting.GRAY));
    }

    /** The same color, but never so dark that it is lost on a tooltip. */
    private static TextColor readable(TextColor color) {
        int red = color.getValue() >> 16 & 255;
        int green = color.getValue() >> 8 & 255;
        int blue = color.getValue() & 255;
        double more = 150.0 / Math.max(1, Math.max(red, Math.max(green, blue)));
        return more <= 1
                ? color
                : TextColor.fromRgb(
                        (int) (red * more) << 16 | (int) (green * more) << 8 | (int) (blue * more));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable(key, values).withStyle(ChatFormatting.GRAY);
    }

    static MutableComponent name(String kind, ResourceLocation id, boolean known) {
        return GearTooltip.name(kind, id, known);
    }
}
