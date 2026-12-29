package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import io.github.virtuouz.slop.core.impl.gear.GearMods;
import io.github.virtuouz.slop.core.impl.gear.MaterialUpgrade;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimPattern;

/**
 * The gear of all mods together. The core does nothing with gear until a mod registers itself here:
 * no items, no hooks, no data.
 */
public final class Gear {
    private static final ResourceLocation SPECIAL_ID =
            ResourceLocation.fromNamespaceAndPath("slop_core", "special");

    /** Items that nobody comes across by chance, see {@link #isSpecial}. */
    public static final TagKey<Item> SPECIAL = TagKey.create(Registries.ITEM, SPECIAL_ID);

    /** The same for armor trims. */
    public static final TagKey<TrimPattern> SPECIAL_TRIMS =
            TagKey.create(Registries.TRIM_PATTERN, SPECIAL_ID);

    private Gear() {}

    /** Call once, while the mod starts. Registering the same ID again is a mistake. */
    public static void register(ResourceLocation id, GearMod mod) {
        GearMods.register(id, mod);
    }

    /**
     * Gives a mod a type of recipe for the smithing table that changes the material of its gear and
     * nothing else, by {@link GearMod#material} and {@link GearMod#withMaterial}. Like all types of
     * recipes players need it too, so only for mods that players have.
     *
     * @param type the type its recipe files name
     */
    public static void registerUpgrades(ResourceLocation type, GearMod mod) {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, type, new MaterialUpgrade.Kind(mod));
    }

    /** Everything the player holds or wears, of all gear mods. */
    public static List<GearPiece> worn(Player player) {
        List<GearPiece> pieces = new ArrayList<>();
        GearMods.all().forEach(mod -> pieces.addAll(mod.worn(player)));
        PlainUnique.worn(player, pieces);
        return List.copyOf(pieces);
    }

    /** Without a roll or without any gear mods the piece is plain. */
    public static GearMod.Identity identity(ItemStack stack) {
        var id = PlainUnique.id(stack);
        if (id.isPresent()) return new GearMod.Identity(Optional.empty(), id, false);
        for (GearMod mod : GearMods.all()) {
            var value = mod.identity(stack);
            if (value.isPresent()) return value.get();
        }
        return GearMod.Identity.PLAIN;
    }

    /** The gem this item is, if it is some gear mod's gem item. */
    public static Optional<ResourceLocation> gemOf(ItemStack stack) {
        return GearMods.all().stream().flatMap(mod -> mod.gemOf(stack).stream()).findFirst();
    }

    /**
     * How good this piece is as a whole, from whichever gear mod knows it, or empty if none does.
     * For loot and operators: players never see it.
     */
    public static OptionalDouble score(ItemStack stack, HolderLookup.Provider registries) {
        return GearMods.all().stream()
                .map(mod -> mod.score(stack, registries))
                .filter(OptionalDouble::isPresent)
                .findFirst()
                .orElse(OptionalDouble.empty());
    }

    /** The draw of an item as it is found, by the chances of every gear mod. */
    public static void draw(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        GearDraws.draw(stack, source, registries, random);
    }

    /** The same without the chance: whatever can have a roll gets one. */
    public static void roll(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        GearDraws.roll(stack, source, registries, random);
    }

    /** Whether some gear mod has rolled this item already. */
    public static boolean isRolled(ItemStack stack) {
        return GearDraws.hasRoll(stack);
    }

    /**
     * Whether this is one of a kind, such as a named weapon or what only a boss gives. A mod that
     * hands out gear by chance leaves it out.
     */
    public static boolean isSpecial(ItemStack stack) {
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        return stack.is(SPECIAL)
                || trim != null && trim.pattern().is(SPECIAL_TRIMS)
                || identity(stack).named().isPresent();
    }

    /** The effect of this ID, from whichever gear mod has it. */
    public static Optional<EffectData> effect(
            HolderLookup.Provider registries, ResourceLocation id) {
        return GearMods.all().stream()
                .flatMap(mod -> Loaded.get(registries, mod.effects(), id).stream())
                .findFirst();
    }

    /** The gem of this ID, from whichever gear mod has it. */
    public static Optional<GemData> gem(HolderLookup.Provider registries, ResourceLocation id) {
        return GearMods.all().stream()
                .flatMap(mod -> mod.gems().stream())
                .flatMap(registry -> Loaded.get(registries, registry, id).stream())
                .findFirst();
    }

    /**
     * The gems of these pieces, in order, and why each of them sleeps, for a tooltip. The limits
     * are this game's own.
     */
    public static List<List<GemSocket>> sockets(
            HolderLookup.Provider registries, List<GearPiece> pieces) {
        return ActiveGems.sockets(registries, pieces);
    }

    /** Whether this exact equipped stack has the named gem at work for the player. */
    public static boolean activeGem(ServerPlayer player, ItemStack stack, ResourceLocation id) {
        return ActiveGems.of(player).stream()
                .map(ActiveGems.Active::context)
                .anyMatch(context -> context.weapon() == stack && context.gem().equals(id));
    }
}
