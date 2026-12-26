package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.WeaponKinds;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;

/** Which of vanilla's and other mods' items are melee weapons, what kind, and how strong. */
public final class OtherKinds {
    /** Items and tags of items that never roll. */
    public static final TagKey<Item> NO_ROLL =
            TagKey.create(
                    Registries.ITEM,
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "no_roll"));

    private OtherKinds() {}

    /** What a player does with it in the main hand, as the tooltip shows it. */
    record Hand(double damage, double speed) {}

    static Hand hand(ItemStack stack) {
        // Value added, factor on the base, factor on the total: how vanilla combines modifiers.
        double[] speed = {0, 1, 1};
        double[] damage = {0, 1, 1};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    double[] sum =
                            attribute.equals(Attributes.ATTACK_SPEED)
                                    ? speed
                                    : attribute.equals(Attributes.ATTACK_DAMAGE) ? damage : null;
                    if (sum == null) {
                        return;
                    }
                    switch (modifier.operation()) {
                        case ADD_VALUE -> sum[0] += modifier.amount();
                        case ADD_MULTIPLIED_BASE -> sum[1] += modifier.amount();
                        case ADD_MULTIPLIED_TOTAL -> sum[2] *= 1 + modifier.amount();
                    }
                });
        // A player's own attack speed is 4 and damage 1.
        return new Hand(
                (1 + damage[0]) * damage[1] * damage[2], (4 + speed[0]) * speed[1] * speed[2]);
    }

    /**
     * Whether this is a melee weapon of vanilla or another mod that may roll: one of a kind with
     * more attack damage than a bare hand, no tool and nothing that shoots or is thrown, and not
     * left out.
     */
    public static boolean canRoll(ItemStack stack, List<String> excluded) {
        Item item = stack.getItem();
        if (stack.isEmpty()
                || item instanceof WeaponItem
                || stack.getMaxStackSize() != 1
                || item instanceof DiggerItem && !(item instanceof AxeItem)
                || stack.is(ItemTags.PICKAXES)
                || stack.is(ItemTags.SHOVELS)
                || stack.is(ItemTags.HOES)
                // Ranged weapons come with their own rules.
                || item instanceof ProjectileWeaponItem
                || item instanceof TridentItem
                || stack.is(NO_ROLL)) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (excluded.contains(id.toString()) || excluded.contains(id.getNamespace())) {
            return false;
        }
        Hand hand = hand(stack);
        return hand.damage() > 1 && hand.speed() > 0;
    }

    /** Whether it may roll with this game's own settings. */
    public static boolean canRoll(ItemStack stack) {
        OtherWeapons settings = WeaponConfig.file().get().otherWeapons();
        return settings.enabled() && canRoll(stack, settings.excluded());
    }

    /**
     * The weapon type whose effects it gets: from the config, else a tag {@code <type's
     * mod>:kind/<type>}, else as the combat engine swings it, else by the same guess.
     */
    static ResourceLocation kind(HolderLookup.Provider registries, ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var kinds = WeaponConfig.file().get().otherWeapons().kinds();
        ResourceLocation set = kinds.getOrDefault(id.toString(), kinds.get(id.getNamespace()));
        if (set != null) {
            return set;
        }
        Optional<ResourceLocation> tagged =
                registries.lookup(WeaponRegistries.TYPES).stream()
                        .flatMap(lookup -> lookup.listElementIds())
                        .map(key -> key.location())
                        .sorted()
                        .filter(type ->
                                stack.is(TagKey.create(Registries.ITEM, type.withPrefix("kind/"))))
                        .findFirst();
        if (tagged.isPresent()) {
            return tagged.get();
        }
        Optional<String> moveset =
                registries instanceof RegistryAccess access
                        ? WeaponKinds.moveset(access, stack).map(ResourceLocation::getPath)
                        : Optional.empty();
        return ResourceLocation.fromNamespaceAndPath(
                SlopWeapons.MOD_ID, moveset.map(OtherKinds::type).orElseGet(() -> guess(stack)));
    }

    private static String type(String moveset) {
        if (moveset.contains("dagger")) {
            return "dagger";
        }
        return moveset.contains("axe") || moveset.contains("hammer") ? "hammer" : "sword";
    }

    // The limits of Slop Combat's guesses.
    private static String guess(ItemStack stack) {
        if (stack.is(ItemTags.SWORDS)) {
            return "sword";
        }
        Hand hand = hand(stack);
        if (stack.is(ItemTags.AXES) || hand.speed() <= 1.2 && hand.damage() >= 6) {
            return "hammer";
        }
        return hand.speed() >= 1.8 ? "dagger" : "sword";
    }

    /**
     * What it is worth to loot, by the item's own numbers, as nothing says how good its material
     * is. What shoots and has no numbers counts as a crafted piece of iron: a bow does about as
     * much as an iron sword. Empty if it is no weapon.
     */
    static OptionalDouble score(ItemStack stack, WeaponData data) {
        Item item = stack.getItem();
        if (stack.isEmpty() || item instanceof DiggerItem && !(item instanceof AxeItem)) {
            return OptionalDouble.empty();
        }
        Hand hand = hand(stack);
        double strength = hand.damage() * hand.speed() / Strength.IRON;
        if (hand.damage() <= 1 || hand.speed() <= 0) {
            if (!(item instanceof ProjectileWeaponItem)) {
                return OptionalDouble.empty();
            }
            strength = 1;
        }
        Base base = data.base().orElse(Base.CRAFTED);
        // Its damage and speed are in the item's numbers already.
        return OptionalDouble.of(
                GearScore.of(
                        strength,
                        new GearScore.Extras(base.reach(), base.durability(), base.block(), 0),
                        data.effects().size(),
                        data.gems().size()));
    }

    /** The place on the power curve that its damage and speed have, which its effects go by. */
    static double place(ItemStack stack, ScoreSettings settings) {
        Hand hand = hand(stack);
        return Scores.evaluate(
                settings,
                new WeaponStats(
                        Math.max(0, hand.damage()), Math.max(0.01, hand.speed()), List.of()),
                1,
                List.of());
    }
}
