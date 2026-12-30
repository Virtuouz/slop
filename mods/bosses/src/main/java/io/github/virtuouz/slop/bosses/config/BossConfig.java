package io.github.virtuouz.slop.bosses.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.follower.FollowerConfig;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaConfig;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code config/slop_bosses.json}.
 *
 * @param version of the file, which {@link #UPGRADE} goes by
 * @param weaponDropPercent how often a boss drops its weapon, with Slop Weapons. Each player's bag
 *     may hold another
 * @param morwenna only in files from before her numbers moved to {@code
 *     data/slop_bosses/boss_fight/morwenna.json}. What was changed there still counts
 * @param doom the same for Celophane, whose numbers moved to {@code celophane.json} beside it
 * @param lightning also Celophane's
 */
public record BossConfig(
        int version,
        GroupRules group,
        double weaponDropPercent,
        Numbers bosses,
        FollowerConfig followers,
        Optional<MorwennaConfig> morwenna,
        Optional<DoomSettings> doom,
        Optional<LightningSettings> lightning,
        WanderSettings bula,
        boolean breakOut) {
    private static final List<Double> TWO_PHASES = List.of(0.66, 0.33);

    /**
     * Those of Morwenna's last form, which is only summoned by command as yet. They get a place in
     * the file once she is part of the fight.
     */
    public static final BossSettings MORWENNA_BEAST =
            new BossSettings(
                    800,
                    8,
                    1,
                    1.6,
                    List.of(),
                    6,
                    1.5,
                    25,
                    250,
                    0,
                    new ScoreRange(0, 0),
                    48,
                    32,
                    64,
                    3.4);

    /** A field for each boss, so that each has its own defaults. */
    public record Numbers(
            BossSettings aveline,
            BossSettings morwenna,
            BossSettings celophane,
            BossSettings ondine,
            BossSettings frater,
            BossSettings bula,
            BossSettings placeholder) {
        // As the bosses of Mob Affixes in Netherite and Nether Star.
        private static final ScoreRange GOOD = new ScoreRange(145, 210);
        private static final ScoreRange BEST = new ScoreRange(170, 265);
        private static final ScoreRange NONE = new ScoreRange(0, 0);

        static final Numbers DEFAULT =
                new Numbers(
                        big(600, 8, TWO_PHASES, 48, 32, 64, 7.9),
                        big(800, 8, TWO_PHASES, 48, 32, 64, 3.4),
                        // Her last phase, and with it Doom, starts at 30 %.
                        big(1500, 10, List.of(0.66, 0.3), 128, 64, 128, 1),
                        big(700, 6, TWO_PHASES, 64, 32, 64, 3),
                        new BossSettings(
                                300,
                                4,
                                1,
                                2.5,
                                List.of(0.5),
                                6,
                                1.5,
                                25,
                                150,
                                150,
                                GOOD,
                                48,
                                32,
                                64,
                                3.5),
                        // So large, he needs longer to arrive. He is in reach of swords for a part
                        // of his fight only, so his weak state counts for more.
                        new BossSettings(
                                2400,
                                6,
                                1,
                                4.2,
                                TWO_PHASES,
                                8,
                                1.75,
                                25,
                                250,
                                500,
                                BEST,
                                64,
                                32,
                                64,
                                3.4),
                        new BossSettings(
                                200,
                                0,
                                1,
                                2.5,
                                TWO_PHASES,
                                6,
                                1.5,
                                25,
                                150,
                                0,
                                NONE,
                                48,
                                32,
                                64,
                                1));

        private static BossSettings big(
                double health,
                double armor,
                List<Double> phases,
                double bar,
                double aggro,
                double calm,
                double death) {
            return new BossSettings(
                    health, armor, 1, 2.5, phases, 6, 1.5, 25, 250, 500, BEST, bar, aggro, calm,
                    death);
        }

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        boss("aveline", DEFAULT.aveline)
                                                .forGetter(Numbers::aveline),
                                        boss("morwenna", DEFAULT.morwenna)
                                                .forGetter(Numbers::morwenna),
                                        boss("celophane", DEFAULT.celophane)
                                                .forGetter(Numbers::celophane),
                                        boss("ondine", DEFAULT.ondine).forGetter(Numbers::ondine),
                                        boss("frater", DEFAULT.frater).forGetter(Numbers::frater),
                                        boss("bula", DEFAULT.bula).forGetter(Numbers::bula),
                                        boss("placeholder", DEFAULT.placeholder)
                                                .forGetter(Numbers::placeholder))
                                .apply(i, Numbers::new));

        private static com.mojang.serialization.MapCodec<BossSettings> boss(
                String name, BossSettings defaults) {
            return Settings.setting(name, BossSettings.codec(defaults), defaults);
        }
    }

    /**
     * Version 1 has bags for everyone in place of a set of drops for a share of the damage. Version
     * 2 adds less health for each further player with Slop Combat, where the file has the old
     * default. Version 3 asks for a weapon by {@code weapon_score}. Version 4 has a longer death
     * for Aveline.
     */
    static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(4, Set.of(), 0, BossConfig::change);

    private static void change(JsonObject file) {
        if (file.get("group") instanceof JsonObject group) {
            group.remove("reward_min_damage_percent");
            // Without Slop Combat the default is what it always was.
            String combat = "combat_health_percent_per_extra_player";
            if (group.get(combat) instanceof JsonPrimitive health
                    && health.isNumber()
                    && health.getAsDouble() == 75) {
                group.remove(combat);
            }
        }
        if (file.get("bosses") instanceof JsonObject bosses) {
            bosses.asMap().values().stream()
                    .filter(JsonElement::isJsonObject)
                    .forEach(boss -> weaponScore(boss.getAsJsonObject()));
            // Her new death was cut off half way at the old default.
            if (bosses.get("aveline") instanceof JsonObject aveline
                    && aveline.get("death_seconds") instanceof JsonPrimitive death
                    && death.isNumber()
                    && death.getAsDouble() == 3) {
                aveline.remove("death_seconds");
            }
        }
    }

    /** The steps from 0 to 5 that said how good its weapon is. */
    private static void weaponScore(JsonObject boss) {
        JsonElement least = boss.remove("weapon_min_tier");
        JsonElement most = boss.remove("weapon_max_tier");
        if (boss.has("weapon_score")
                || !(least instanceof JsonPrimitive min && min.isNumber())
                || !(most instanceof JsonPrimitive max && max.isNumber())) {
            return;
        }
        int highest = Math.clamp(max.getAsInt(), 0, 5);
        int lowest = Math.min(Math.clamp(min.getAsInt(), 0, 5), highest);
        ScoreRange score = lowest == 0 ? Numbers.NONE : ScoreRange.old(lowest, highest);
        boss.add(
                "weapon_score", ScoreRange.CODEC.encodeStart(JsonOps.INSTANCE, score).getOrThrow());
    }

    public static final BossConfig DEFAULT =
            new BossConfig(
                    UPGRADE.version(),
                    GroupRules.DEFAULT,
                    40,
                    Numbers.DEFAULT,
                    FollowerConfig.DEFAULT,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    WanderSettings.DEFAULT,
                    true);

    static final Codec<BossConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("config_version", Codec.INT, DEFAULT.version)
                                            .forGetter(BossConfig::version),
                                    Settings.setting("group", GroupRules.CODEC, DEFAULT.group)
                                            .forGetter(BossConfig::group),
                                    Settings.setting(
                                                    "weapon_drop_percent",
                                                    number(0, 100),
                                                    DEFAULT.weaponDropPercent)
                                            .forGetter(BossConfig::weaponDropPercent),
                                    Settings.setting("bosses", Numbers.CODEC, DEFAULT.bosses)
                                            .forGetter(BossConfig::bosses),
                                    Settings.setting(
                                                    "followers",
                                                    FollowerConfig.CODEC,
                                                    DEFAULT.followers)
                                            .forGetter(BossConfig::followers),
                                    MorwennaConfig.CODEC
                                            .optionalFieldOf("morwenna")
                                            .forGetter(BossConfig::morwenna),
                                    DoomSettings.CODEC
                                            .optionalFieldOf("doom")
                                            .forGetter(BossConfig::doom),
                                    LightningSettings.CODEC
                                            .optionalFieldOf("lightning")
                                            .forGetter(BossConfig::lightning),
                                    Settings.setting("bula", WanderSettings.CODEC, DEFAULT.bula)
                                            .forGetter(BossConfig::bula),
                                    Settings.setting("break_out", Codec.BOOL, DEFAULT.breakOut)
                                            .forGetter(BossConfig::breakOut))
                            .apply(i, BossConfig::new));

    private static ConfigFile<BossConfig> file;

    public static void register() {
        file = ConfigFile.register(SlopBosses.MOD_ID, CODEC, DEFAULT, UPGRADE);
    }

    public static BossConfig get() {
        return file.get();
    }

    static Codec<Double> number(double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(
                                () -> "must be from " + min + " to " + max + ", but is " + value));
    }
}
