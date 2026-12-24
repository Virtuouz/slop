package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;

public record Tiers(
        TierSettings leather,
        TierSettings gold,
        TierSettings iron,
        TierSettings diamond,
        MinibossSettings netherite,
        MinibossSettings netherStar,
        BoneShardSettings boneShard) {

    public static final Tiers DEFAULT =
            new Tiers(
                    new TierSettings(16, 1, 0, 1.15, 1.1, 1, 1.5),
                    new TierSettings(8, 2, 0, 1.35, 1.2, 1, 2),
                    new TierSettings(3, 2, 1, 1.75, 1.35, 1.15, 4),
                    new TierSettings(0.9, 2, 2, 3, 1.6, 1.4, 8),
                    new MinibossSettings(
                            0.09, List.of(25.0, 50.0, 25.0), 900, 30, 16, 8, 2, 30, 150, 55),
                    new MinibossSettings(
                            0.01, List.of(0.0, 0.0, 0.0, 1.0), 900, 50, 24, 14, 3, 60, 250, 25),
                    BoneShardSettings.DEFAULT);

    static final Codec<Tiers> CODEC =
            RecordCodecBuilder.<Tiers>create(i ->
                            i.group(
                                            normal("leather", DEFAULT.leather)
                                                    .forGetter(Tiers::leather),
                                            normal("gold", DEFAULT.gold).forGetter(Tiers::gold),
                                            normal("iron", DEFAULT.iron).forGetter(Tiers::iron),
                                            normal("diamond", DEFAULT.diamond)
                                                    .forGetter(Tiers::diamond),
                                            miniboss("netherite", DEFAULT.netherite)
                                                    .forGetter(Tiers::netherite),
                                            miniboss("nether_star", DEFAULT.netherStar)
                                                    .forGetter(Tiers::netherStar),
                                            Settings.setting(
                                                            "bone_shard",
                                                            BoneShardSettings.CODEC,
                                                            DEFAULT.boneShard)
                                                    .forGetter(Tiers::boneShard))
                                    .apply(i, Tiers::new))
                    .validate(tiers ->
                            tiers.totalChance() <= 100.000001
                                    ? DataResult.success(tiers)
                                    : DataResult.error(
                                            () -> "Tier chances add up to more than 100"));

    private static MapCodec<TierSettings> normal(String name, TierSettings defaults) {
        return Settings.setting(name, TierSettings.codec(defaults), defaults);
    }

    private static MapCodec<MinibossSettings> miniboss(String name, MinibossSettings defaults) {
        return Settings.setting(name, MinibossSettings.codec(defaults), defaults);
    }

    private double totalChance() {
        double total = 0;
        for (Tier tier : Tier.values()) {
            total += chance(tier);
        }
        return total;
    }

    /** The chance in percent. None is whatever the others leave, so it is 0 here. */
    public double chance(Tier tier) {
        return switch (tier) {
            case NONE -> 0;
            case NETHERITE, NETHER_STAR -> miniboss(tier).chance();
            default -> normal(tier).chance();
        };
    }

    public double bonusXp(Tier tier) {
        return switch (tier) {
            case NONE -> 1;
            case NETHERITE, NETHER_STAR -> miniboss(tier).bonusXp();
            default -> normal(tier).bonusXp();
        };
    }

    public TierSettings normal(Tier tier) {
        return switch (tier) {
            case LEATHER -> leather;
            case GOLD -> gold;
            case IRON -> iron;
            case DIAMOND -> diamond;
            default -> throw new IllegalArgumentException(tier + " is not a normal tier");
        };
    }

    public MinibossSettings miniboss(Tier tier) {
        return switch (tier) {
            case NETHERITE -> netherite;
            case NETHER_STAR -> netherStar;
            default -> throw new IllegalArgumentException(tier + " is not a miniboss tier");
        };
    }
}
