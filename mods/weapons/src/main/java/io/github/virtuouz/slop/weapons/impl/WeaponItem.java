package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Limbs;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/** One kind of weapon, such as a sword. All its numbers come from data and the weapon component. */
public interface WeaponItem {
    // As good at the enchanting table as netherite.
    static final int ENCHANTABILITY = 15;
    // Until the material says otherwise.
    static final int DURABILITY = 250;

    static final TagKey<Enchantment> UNFIT =
            TagKey.create(
                    Registries.ENCHANTMENT,
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "unfit/any"));

    static void tick(ItemStack stack, Level level, Entity entity, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        Parts.NUMBERS.enter();
        try {
            Joined.draw(stack, entity, level);
            Weapons.refresh(stack, level.registryAccess());
        } finally {
            Parts.NUMBERS.exit();
        }
        if (selected && entity instanceof LivingEntity living) {
            TwoHanded.stopOffHandUse(living);
        }
    }

    /**
     * Vanilla's item tags say what may fit, and the enchantment tag {@code
     * slop_weapons:unfit/<item>} takes out what does nothing with this kind of weapon, {@code
     * unfit/any} what does nothing with any.
     */
    static boolean fits(Item item, Holder<Enchantment> enchantment) {
        TagKey<Enchantment> unfit =
                TagKey.create(
                        Registries.ENCHANTMENT,
                        BuiltInRegistries.ITEM.getKey(item).withPrefix("unfit/"));
        return !enchantment.is(UNFIT) && !enchantment.is(unfit);
    }

    static void describe(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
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
        if (stack.getItem() instanceof BowWeapon) {
            Limbs limbs = BowWeapon.limbs(stack, registries);
            if (limbs.afterRoll() < 1)
                TooltipLines.title(
                        lines,
                        Kind.EFFECT,
                        line(
                                "tooltip.slop_weapons.base.after_roll",
                                SpellActions.shown(Math.round((1 - limbs.afterRoll()) * 100))));
            limbs.arrows()
                    .ifPresent(many ->
                            TooltipLines.title(
                                    lines,
                                    Kind.EFFECT,
                                    line(
                                            many.apart() > 0
                                                    ? "tooltip.slop_weapons.base.in_turn"
                                                    : "tooltip.slop_weapons.base.fan",
                                            many.count())));
            if (limbs.split().isPresent())
                TooltipLines.title(lines, Kind.EFFECT, line("tooltip.slop_weapons.base.split"));
            if (limbs.pierces() > 0)
                TooltipLines.title(
                        lines,
                        Kind.EFFECT,
                        line("tooltip.slop_weapons.base.pierces", limbs.pierces() + 1));
            limbs.far()
                    .ifPresent(far ->
                            TooltipLines.title(
                                    lines,
                                    Kind.EFFECT,
                                    line(
                                            "tooltip.slop_weapons.base.far",
                                            SpellActions.shown(far.bonus() * 100),
                                            SpellActions.shown(far.from()),
                                            SpellActions.shown(far.to()))));
        }
        Weapons.ofParts(stack, registries, Network.shown().engine())
                .forEach(effect -> GearTooltip.effect(lines, effect));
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
