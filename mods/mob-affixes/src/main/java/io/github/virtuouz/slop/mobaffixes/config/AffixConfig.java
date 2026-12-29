package io.github.virtuouz.slop.mobaffixes.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * @param version of the file, which {@link #UPGRADE} goes by
 * @param enabled turns new rolls on or off. Mobs that already have keywords keep them.
 * @param specificKeywordChance how often a slot uses the mob's own list, from 0 to 1
 * @param maxBlastDamage the most a tier's blast may do before armor. It keeps a point-blank creeper
 *     from killing a player in full Protection IV netherite outright.
 * @param farmLimit what stops mob farms from earning the rewards of ordinary mobs
 */
public record AffixConfig(
        int version,
        boolean enabled,
        double specificKeywordChance,
        List<ResourceLocation> excludedEntities,
        List<String> excludedMods,
        double maxBlastDamage,
        UnlockRules unlocks,
        MinibossRules minibosses,
        CosmeticSettings cosmetics,
        AggroSettings aggro,
        Tiers tiers,
        Map<Tier, List<Reward>> rewards,
        Map<String, KeywordSettings> keywords,
        SizeRules sizes,
        GiantRules giants,
        BodyRules bodies,
        FarmRules farmLimit) {

    /**
     * Raise the number when an older file has something to take over. Files from before version 2
     * get new {@code tiers} and {@code rewards}. Later ones keep theirs, and only get the weapons
     * that version 3 added. Every older file gets the new sizes of bosses, and since version 10 the
     * new values that make them tougher, where it still has the old ones. Since version 13 bosses
     * drop one set, and everyone in the fight gets a bag. Since version 14 their health grows with
     * the group. Since version 15 a weapon is asked for by its score. Since version 16 the
     * Gravelord warns for longer. Since version 17 the spider bosses move more slowly and hit
     * harder.
     */
    public static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(18, Set.of("tiers", "rewards"), 2, AffixConfig::change);

    private static void change(JsonObject file) {
        if (!(file.get("config_version") instanceof JsonPrimitive version
                && version.getAsInt() >= 3)) {
            Reward.addWeapons(file);
        }
        SizeSettings.resize(file);
        OldDefaults.forget(file);
        Reward.askByScore(file);
        Reward.shareWithBags(file);
        OldDefaults.uniques(file);
    }

    public static final AffixConfig DEFAULT =
            new AffixConfig(
                    UPGRADE.version(),
                    true,
                    0.3,
                    List.of(
                            ResourceLocation.withDefaultNamespace("ender_dragon"),
                            ResourceLocation.withDefaultNamespace("wither"),
                            ResourceLocation.withDefaultNamespace("warden"),
                            ResourceLocation.withDefaultNamespace("elder_guardian")),
                    List.of(),
                    60,
                    UnlockRules.DEFAULT,
                    MinibossRules.DEFAULT,
                    CosmeticSettings.DEFAULT,
                    AggroSettings.DEFAULT,
                    Tiers.DEFAULT,
                    Reward.DEFAULT,
                    KeywordSettings.DEFAULTS,
                    SizeRules.DEFAULT,
                    GiantRules.DEFAULT,
                    BodyRules.DEFAULT,
                    FarmRules.DEFAULT);

    public static final Codec<AffixConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("config_version", Codec.INT, DEFAULT.version)
                                            .forGetter(AffixConfig::version),
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(AffixConfig::enabled),
                                    Settings.setting(
                                                    "specific_keyword_chance",
                                                    Numbers.FRACTION,
                                                    DEFAULT.specificKeywordChance)
                                            .forGetter(AffixConfig::specificKeywordChance),
                                    Settings.setting(
                                                    "excluded_entities",
                                                    ResourceLocation.CODEC.listOf(),
                                                    DEFAULT.excludedEntities)
                                            .forGetter(AffixConfig::excludedEntities),
                                    Settings.setting(
                                                    "excluded_mods",
                                                    Codec.STRING.listOf(),
                                                    DEFAULT.excludedMods)
                                            .forGetter(AffixConfig::excludedMods),
                                    Settings.setting(
                                                    "max_blast_damage",
                                                    Numbers.POSITIVE,
                                                    DEFAULT.maxBlastDamage)
                                            .forGetter(AffixConfig::maxBlastDamage),
                                    Settings.setting("unlocks", UnlockRules.CODEC, DEFAULT.unlocks)
                                            .forGetter(AffixConfig::unlocks),
                                    Settings.setting(
                                                    "minibosses",
                                                    MinibossRules.CODEC,
                                                    DEFAULT.minibosses)
                                            .forGetter(AffixConfig::minibosses),
                                    Settings.setting(
                                                    "cosmetics",
                                                    CosmeticSettings.CODEC,
                                                    DEFAULT.cosmetics)
                                            .forGetter(AffixConfig::cosmetics),
                                    Settings.setting("aggro", AggroSettings.CODEC, DEFAULT.aggro)
                                            .forGetter(AffixConfig::aggro),
                                    Settings.setting("tiers", Tiers.CODEC, DEFAULT.tiers)
                                            .forGetter(AffixConfig::tiers),
                                    Settings.setting("rewards", Reward.BY_TIER, DEFAULT.rewards)
                                            .forGetter(AffixConfig::rewards),
                                    Settings.setting(
                                                    "keywords",
                                                    KeywordSettings.ALL,
                                                    DEFAULT.keywords)
                                            .forGetter(AffixConfig::keywords),
                                    Last.CODEC.forGetter(c ->
                                            new Last(c.sizes, c.giants, c.bodies, c.farmLimit)))
                            .apply(i, AffixConfig::of));

    /** The settings at the end of the file, as a codec takes no more than 16 at once. */
    private record Last(SizeRules sizes, GiantRules giants, BodyRules bodies, FarmRules farm) {
        static final MapCodec<Last> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Settings.setting("sizes", SizeRules.CODEC, DEFAULT.sizes)
                                                .forGetter(Last::sizes),
                                        Settings.setting("giants", GiantRules.CODEC, DEFAULT.giants)
                                                .forGetter(Last::giants),
                                        Settings.setting("bodies", BodyRules.CODEC, DEFAULT.bodies)
                                                .forGetter(Last::bodies),
                                        Settings.setting(
                                                        "farm_limit",
                                                        FarmRules.CODEC,
                                                        DEFAULT.farmLimit)
                                                .forGetter(Last::farm))
                                .apply(i, Last::new));
    }

    private static AffixConfig of(
            int version,
            boolean enabled,
            double specificKeywordChance,
            List<ResourceLocation> excludedEntities,
            List<String> excludedMods,
            double maxBlastDamage,
            UnlockRules unlocks,
            MinibossRules minibosses,
            CosmeticSettings cosmetics,
            AggroSettings aggro,
            Tiers tiers,
            Map<Tier, List<Reward>> rewards,
            Map<String, KeywordSettings> keywords,
            Last last) {
        return new AffixConfig(
                version,
                enabled,
                specificKeywordChance,
                excludedEntities,
                excludedMods,
                maxBlastDamage,
                unlocks,
                minibosses,
                cosmetics,
                aggro,
                tiers,
                rewards,
                keywords,
                last.sizes,
                last.giants,
                last.bodies,
                last.farm);
    }

    public boolean excludes(ResourceLocation entity) {
        return excludedEntities.contains(entity) || excludedMods.contains(entity.getNamespace());
    }

    public KeywordSettings keyword(Keyword keyword) {
        KeywordSettings found = keywords.get(keyword.id());
        return found != null ? found : KeywordSettings.defaults(keyword);
    }

    public double value(Keyword keyword, String name) {
        Double value = keyword(keyword).values().get(name);
        if (value == null) {
            throw new IllegalArgumentException(keyword.id() + " has no value " + name);
        }
        return value;
    }
}
