package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What a mod with a kind of gear tells the core. See {@link Gear#register}. */
public interface GearMod {
    /**
     * The mod's own data pack registry of effects, which it registers itself. An effect is looked
     * up by its ID in those of all gear mods.
     */
    ResourceKey<Registry<Loaded<EffectData>>> effects();

    /** The mod's own data pack registry of gems, if it has gems. */
    default Optional<ResourceKey<Registry<Loaded<GemData>>>> gems() {
        return Optional.empty();
    }

    /**
     * The most gems at work on weapons together, from the mod's config. Only for a mod whose pieces
     * are weapons; what is worn follows the core's {@code armor_gems}.
     */
    default OptionalInt weaponGemLimit() {
        return OptionalInt.empty();
    }

    /** Stable IDs of the piece, shared by its looks even on another mod's item. */
    record Identity(
            Optional<ResourceLocation> rarity, Optional<ResourceLocation> named, boolean crafted) {
        public static final Identity PLAIN =
                new Identity(Optional.empty(), Optional.empty(), false);
    }

    /** Empty if this gear mod doesn't own the roll. */
    default Optional<Identity> identity(ItemStack stack) {
        return Optional.empty();
    }

    /** The color of the item's name, such as its rarity's, if it is one of this mod's gear. */
    default Optional<TextColor> nameColor(ItemStack stack, HolderLookup.Provider registries) {
        return Optional.empty();
    }

    /** The gem this item is, if it is one of this mod's gem items. */
    default Optional<ResourceLocation> gemOf(ItemStack stack) {
        return Optional.empty();
    }

    /** The new roll at the anvil, if this gear has one. */
    default Optional<GearReroll> reroll() {
        return Optional.empty();
    }

    /** The roll of items that exist without this mod, as they are found or made. */
    default Optional<GearDraw> draw() {
        return Optional.empty();
    }

    /**
     * Whether this item carries something of this mod that combining it into another item would
     * lose. The crafting grid and the grindstone then refuse.
     */
    default boolean hasRoll(ItemStack stack) {
        return false;
    }

    /**
     * How good this item is as a whole, worked out with {@link GearScore}, or empty if it is none
     * of this mod's gear. Loot goes by it, and players must never see it.
     */
    default OptionalDouble score(ItemStack stack, HolderLookup.Provider registries) {
        return OptionalDouble.empty();
    }

    /**
     * Which metals with a trait of their own ({@code data/<pack>/slop_core/trait}) this item is
     * made of, by the trait's ID, and how much of the item each is: a weapon's blade two thirds,
     * all of an armor piece 1. Empty if this mod says nothing about it. Asked whenever somebody
     * takes up a piece or looks at it.
     */
    default Map<ResourceLocation, Double> metals(
            ItemStack stack, HolderLookup.Provider registries) {
        return Map.of();
    }

    /**
     * The material that a recipe of the type {@code slop_core:material_upgrade} goes by, for gear
     * whose material is data and not an item of its own. Of a weapon that is its blade's.
     */
    default Optional<ResourceLocation> material(ItemStack stack) {
        return Optional.empty();
    }

    /**
     * This item made of another material, for an upgrade. Everything else on it stays, also its
     * damage. Empty if it can't be, as for a named weapon or a material that doesn't exist.
     *
     * @param stack a copy that may be changed
     */
    default Optional<ItemStack> withMaterial(
            ItemStack stack, ResourceLocation material, HolderLookup.Provider registries) {
        return Optional.empty();
    }

    /** The pieces of this kind the player holds or wears, the most important first. */
    List<GearPiece> worn(Player player);
}
