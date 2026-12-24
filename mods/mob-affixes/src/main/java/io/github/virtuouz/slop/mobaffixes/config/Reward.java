package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * An item that a tier drops on top of the mob's own loot.
 *
 * @param item looked up when it drops, because other mods may add theirs after the config loads
 * @param enchantLevel enchants it like an enchanting table of this level would, or 0 for not at all
 * @param chance how often it drops at all, from 0 to 1
 */
public record Reward(ResourceLocation item, int min, int max, int enchantLevel, double chance) {
    private static final Codec<Reward> CODEC =
            RecordCodecBuilder.<Reward>create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("item")
                                                    .forGetter(Reward::item),
                                            Codec.intRange(0, 6400)
                                                    .fieldOf("min")
                                                    .forGetter(Reward::min),
                                            Codec.intRange(0, 6400)
                                                    .fieldOf("max")
                                                    .forGetter(Reward::max),
                                            Codec.intRange(0, 100)
                                                    .optionalFieldOf("enchant_level", 0)
                                                    .forGetter(Reward::enchantLevel),
                                            Numbers.FRACTION
                                                    .optionalFieldOf("chance", 1.0)
                                                    .forGetter(Reward::chance))
                                    .apply(i, Reward::new))
                    .validate(reward ->
                            reward.min <= reward.max
                                    ? DataResult.success(reward)
                                    : DataResult.error(() -> "A reward's min is above its max"));

    static final Codec<Map<Tier, List<Reward>>> BY_TIER =
            Codec.unboundedMap(Tier.CODEC, CODEC.listOf());

    static final Map<Tier, List<Reward>> DEFAULT =
            Map.of(
                    Tier.IRON, List.of(new Reward(vanilla("iron_ingot"), 1, 1, 0, 1)),
                    Tier.DIAMOND,
                            List.of(
                                    new Reward(vanilla("diamond"), 1, 1, 0, 0.25),
                                    new Reward(vanilla("book"), 1, 1, 15, 0.25)),
                    Tier.NETHERITE,
                            List.of(
                                    new Reward(vanilla("netherite_scrap"), 2, 2, 0, 1),
                                    new Reward(vanilla("book"), 1, 1, 30, 1)),
                    Tier.NETHER_STAR,
                            List.of(
                                    new Reward(vanilla("netherite_ingot"), 1, 1, 0, 1),
                                    new Reward(
                                            vanilla("netherite_upgrade_smithing_template"),
                                            1,
                                            1,
                                            0,
                                            1),
                                    new Reward(vanilla("enchanted_golden_apple"), 1, 1, 0, 1)));

    /** How many of the item one kill drops. */
    public int roll(RandomSource random) {
        if (chance < 1 && random.nextDouble() >= chance) {
            return 0;
        }
        return random.nextIntBetweenInclusive(min, max);
    }

    private static ResourceLocation vanilla(String item) {
        return ResourceLocation.withDefaultNamespace(item);
    }
}
