package io.github.virtuouz.slop.mobaffixes.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Something a tier drops on top of the mob's own loot. */
public sealed interface Reward {
    /** How often it drops at all, from 0 to 1. */
    double chance();

    /**
     * An item.
     *
     * @param item looked up when it drops, because other mods may add theirs after the config loads
     * @param enchantLevel enchants it like an enchanting table of this level would, or 0 for not at
     *     all
     */
    record Item(ResourceLocation item, int min, int max, int enchantLevel, double chance)
            implements Reward {
        private static final Codec<Item> CODEC =
                RecordCodecBuilder.<Item>create(i ->
                                i.group(
                                                ResourceLocation.CODEC
                                                        .fieldOf("item")
                                                        .forGetter(Item::item),
                                                Codec.intRange(0, 6400)
                                                        .fieldOf("min")
                                                        .forGetter(Item::min),
                                                Codec.intRange(0, 6400)
                                                        .fieldOf("max")
                                                        .forGetter(Item::max),
                                                Codec.intRange(0, 100)
                                                        .optionalFieldOf("enchant_level", 0)
                                                        .forGetter(Item::enchantLevel),
                                                Numbers.FRACTION
                                                        .optionalFieldOf("chance", 1.0)
                                                        .forGetter(Item::chance))
                                        .apply(i, Item::new))
                        .validate(reward ->
                                reward.min <= reward.max
                                        ? DataResult.success(reward)
                                        : DataResult.error(
                                                () -> "A reward's min is above its max"));

        /** How many of the item one kill drops. */
        public int roll(RandomSource random) {
            return drops(random) ? random.nextIntBetweenInclusive(min, max) : 0;
        }
    }

    /**
     * One weapon, asked for through the core. Without a mod that makes weapons, nothing drops.
     *
     * @param weapon what to ask for
     */
    record Weapon(Wish weapon, double chance) implements Reward {
        private static final Codec<Weapon> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Wish.CODEC.fieldOf("weapon").forGetter(Weapon::weapon),
                                        Numbers.FRACTION
                                                .optionalFieldOf("chance", 1.0)
                                                .forGetter(Weapon::chance))
                                .apply(i, Weapon::new));
    }

    /**
     * The weapon asked for, written as in the {@code slop_weapons:weapon} loot function.
     *
     * @param tiers the lowest and the highest tier
     * @param type a weapon type's ID, or {@code any}
     * @param named a named weapon that some bosses drop in place of the rolled one
     */
    record Wish(List<Integer> tiers, String type, Optional<Named> named) {
        private static final String ANY = "any";

        private static final Codec<List<Integer>> TIERS =
                Codec.intRange(1, 5)
                        .listOf()
                        .validate(tiers ->
                                tiers.size() == 2 && tiers.get(0) <= tiers.get(1)
                                        ? DataResult.success(tiers)
                                        : DataResult.error(() ->
                                                "A weapon's tiers must be [lowest, highest]"));

        private static final Codec<String> TYPE =
                Codec.STRING.validate(type ->
                        type.equals(ANY) || ResourceLocation.tryParse(type) != null
                                ? DataResult.success(type)
                                : DataResult.error(() -> "Not a weapon type: " + type));

        private static final Codec<Wish> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        TIERS.fieldOf("tiers").forGetter(Wish::tiers),
                                        Settings.setting("type", TYPE, ANY).forGetter(Wish::type),
                                        Named.CODEC.optionalFieldOf("named").forGetter(Wish::named))
                                .apply(i, Wish::new));

        /** The request for a rolled weapon from this kind of mob. */
        public LootRequest request(GearSource source) {
            return request(Optional.empty(), source);
        }

        /** The request for the named weapon instead, or for a rolled one if there is no name. */
        public LootRequest request(Optional<ResourceLocation> name, GearSource source) {
            return new LootRequest(
                    tiers.get(0),
                    tiers.get(1),
                    type.equals(ANY) ? Optional.empty() : Optional.of(ResourceLocation.parse(type)),
                    Optional.empty(),
                    name,
                    Optional.of(source));
        }
    }

    /**
     * @param boss the title of the bosses that drop it, such as {@code gravelord}
     * @param chance how often their weapon is this one, from 0 to 1
     */
    record Named(ResourceLocation id, String boss, double chance) {
        private static final Codec<Named> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC.fieldOf("id").forGetter(Named::id),
                                        Codec.STRING.fieldOf("boss").forGetter(Named::boss),
                                        Numbers.FRACTION.fieldOf("chance").forGetter(Named::chance))
                                .apply(i, Named::new));
    }

    /** Whether it drops this time. */
    default boolean drops(RandomSource random) {
        return chance() >= 1 || random.nextDouble() < chance();
    }

    Codec<Reward> CODEC =
            Codec.xor(Weapon.CODEC, Item.CODEC)
                    .xmap(
                            either -> either.map(weapon -> weapon, item -> item),
                            reward ->
                                    switch (reward) {
                                        case Weapon weapon -> Either.left(weapon);
                                        case Item item -> Either.right(item);
                                    });

    Codec<Map<Tier, List<Reward>>> BY_TIER = Codec.unboundedMap(Tier.CODEC, CODEC.listOf());

    /**
     * Weapons came later than items, so they are also added to older files on their own. A named
     * one is only among what a boss drops, not in the bags, so its share is larger there.
     */
    Map<Tier, Weapon> WEAPONS =
            Map.of(
                    Tier.IRON, weapon(1, 2, 0.04, 0),
                    Tier.DIAMOND, weapon(2, 3, 0.15, 0),
                    Tier.NETHERITE, weapon(3, 4, 0.4, 0.25),
                    Tier.NETHER_STAR, weapon(4, 5, 0.4, 0.625));

    Map<Tier, List<Reward>> DEFAULT =
            withWeapons(
                    Map.of(
                            Tier.IRON, List.of(item("iron_ingot", 1, 0, 1)),
                            Tier.DIAMOND,
                                    List.of(item("diamond", 1, 0, 0.25), item("book", 1, 15, 0.25)),
                            Tier.NETHERITE,
                                    List.of(
                                            item("netherite_scrap", 1, 0, 1),
                                            item("book", 1, 30, 0.5)),
                            Tier.NETHER_STAR,
                                    List.of(
                                            item("netherite_ingot", 1, 0, 0.5),
                                            item("netherite_upgrade_smithing_template", 1, 0, 0.5),
                                            item("enchanted_golden_apple", 1, 0, 0.8))));

    /** What a boss dropped before version 13, when there were no bags to share it with. */
    Map<Tier, List<Reward>> BEFORE_BAGS =
            Map.of(
                    Tier.NETHERITE,
                            List.of(
                                    item("netherite_scrap", 2, 0, 1),
                                    item("book", 1, 30, 1),
                                    weapon(3, 4, 1, 0.1)),
                    Tier.NETHER_STAR,
                            List.of(
                                    item("netherite_ingot", 1, 0, 1),
                                    item("netherite_upgrade_smithing_template", 1, 0, 1),
                                    item("enchanted_golden_apple", 1, 0, 1),
                                    weapon(4, 5, 1, 0.25)));

    /**
     * Bosses whose rewards the owner never changed now drop less, as each player gets a bag too.
     */
    static void shareWithBags(JsonObject file) {
        if (!(file.get("rewards") instanceof JsonObject rewards)) {
            return;
        }
        Codec<List<Reward>> codec = CODEC.listOf();
        BEFORE_BAGS.forEach((tier, before) -> {
            JsonElement list = rewards.get(tier.getSerializedName());
            if (list != null
                    && codec.parse(JsonOps.INSTANCE, list)
                            .result()
                            .filter(before::equals)
                            .isPresent()) {
                rewards.add(
                        tier.getSerializedName(),
                        codec.encodeStart(JsonOps.INSTANCE, DEFAULT.get(tier)).getOrThrow());
            }
        });
    }

    /**
     * Adds the default weapons to the rewards of an older file. A tier whose rewards were all taken
     * out stays without any.
     */
    static void addWeapons(JsonObject file) {
        if (!(file.get("rewards") instanceof JsonObject rewards)) {
            return;
        }
        WEAPONS.forEach((tier, weapon) -> {
            JsonElement list = rewards.get(tier.getSerializedName());
            if (list instanceof JsonArray entries && !entries.isEmpty()) {
                // As it was then: the step to version 13 comes after this one.
                List<Reward> before = BEFORE_BAGS.get(tier);
                Reward added = before == null ? weapon : before.getLast();
                entries.add(CODEC.encodeStart(JsonOps.INSTANCE, added).getOrThrow());
            }
        });
    }

    private static Map<Tier, List<Reward>> withWeapons(Map<Tier, List<Reward>> items) {
        Map<Tier, List<Reward>> all = new EnumMap<>(Tier.class);
        items.forEach((tier, list) -> {
            List<Reward> entries = new ArrayList<>(list);
            entries.add(WEAPONS.get(tier));
            all.put(tier, List.copyOf(entries));
        });
        return Collections.unmodifiableMap(all);
    }

    /** A named chance of 0 means this tier's bosses have no named weapon. */
    private static Weapon weapon(int min, int max, double chance, double gravemaker) {
        Optional<Named> named =
                gravemaker > 0
                        ? Optional.of(
                                new Named(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons", "gravemaker"),
                                        "gravelord",
                                        gravemaker))
                        : Optional.empty();
        return new Weapon(new Wish(List.of(min, max), Wish.ANY, named), chance);
    }

    private static Item item(String name, int count, int enchantLevel, double chance) {
        return new Item(
                ResourceLocation.withDefaultNamespace(name), count, count, enchantLevel, chance);
    }
}
