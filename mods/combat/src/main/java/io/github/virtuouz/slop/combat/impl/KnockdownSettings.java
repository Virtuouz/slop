package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

public record KnockdownSettings(
        int playerBar,
        int armoredBar,
        int mobBar,
        int largestBar,
        int drainPerSecond,
        int drainDelay,
        int playerProtection,
        int mobProtection,
        int fallTicks,
        int lieTicks,
        int riseTicks,
        int rollFromTicks,
        int rollThroughTicks,
        Sources sources,
        Throw flight) {
    public record Throw(double base, double perPoint, double cap, boolean playersThrownOverEdges) {
        static final Throw DEFAULT = new Throw(.5, .15, 6, true);
        static final com.mojang.serialization.MapCodec<Throw> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Settings.setting("push_base", Codec.doubleRange(0, 1), .5)
                                                .forGetter(Throw::base),
                                        Settings.setting(
                                                        "push_per_point",
                                                        Codec.doubleRange(0, 1),
                                                        .15)
                                                .forGetter(Throw::perPoint),
                                        Settings.setting("push_cap", Codec.doubleRange(0, 16), 6.0)
                                                .forGetter(Throw::cap),
                                        Settings.setting(
                                                        "players_thrown_over_edges",
                                                        Codec.BOOL,
                                                        true)
                                                .forGetter(Throw::playersThrownOverEdges))
                                .apply(i, Throw::new));
    }

    double distance(double excess) {
        return Math.min(flight.cap(), flight.base + flight.perPoint * excess);
    }

    int duration(double distance) {
        if (distance <= 1.5) return fallTicks;
        // Leave at least one airborne step before the two-tick slide.
        return Math.max(3, fallTicks + (int) Math.round(Math.min(1, (distance - 1.5) / 4.5) * 8));
    }

    static final KnockdownSettings DEFAULT =
            new KnockdownSettings(
                    60,
                    100,
                    30,
                    80,
                    20,
                    40,
                    160,
                    60,
                    8,
                    12,
                    10,
                    10,
                    4,
                    Sources.DEFAULT,
                    Throw.DEFAULT);
    static final Codec<KnockdownSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "player_bar",
                                                    Codec.intRange(1, 100000),
                                                    DEFAULT.playerBar())
                                            .forGetter(KnockdownSettings::playerBar),
                                    Settings.setting(
                                                    "armored_bar",
                                                    Codec.intRange(1, 100000),
                                                    DEFAULT.armoredBar())
                                            .forGetter(KnockdownSettings::armoredBar),
                                    Settings.setting(
                                                    "mob_bar",
                                                    Codec.intRange(1, 100000),
                                                    DEFAULT.mobBar())
                                            .forGetter(KnockdownSettings::mobBar),
                                    Settings.setting(
                                                    "largest_bar",
                                                    Codec.intRange(1, 100000),
                                                    DEFAULT.largestBar())
                                            .forGetter(KnockdownSettings::largestBar),
                                    Settings.setting(
                                                    "drain_per_second",
                                                    Codec.intRange(1, 100000),
                                                    DEFAULT.drainPerSecond())
                                            .forGetter(KnockdownSettings::drainPerSecond),
                                    Settings.setting(
                                                    "drain_delay",
                                                    Codec.intRange(0, 7200),
                                                    DEFAULT.drainDelay())
                                            .forGetter(KnockdownSettings::drainDelay),
                                    Settings.setting(
                                                    "player_protection",
                                                    Codec.intRange(0, 7200),
                                                    DEFAULT.playerProtection())
                                            .forGetter(KnockdownSettings::playerProtection),
                                    Settings.setting(
                                                    "mob_protection",
                                                    Codec.intRange(0, 7200),
                                                    DEFAULT.mobProtection())
                                            .forGetter(KnockdownSettings::mobProtection),
                                    Settings.setting(
                                                    "fall_ticks",
                                                    Codec.intRange(1, 7200),
                                                    DEFAULT.fallTicks())
                                            .forGetter(KnockdownSettings::fallTicks),
                                    Settings.setting(
                                                    "lie_ticks",
                                                    Codec.intRange(1, 7200),
                                                    DEFAULT.lieTicks())
                                            .forGetter(KnockdownSettings::lieTicks),
                                    Settings.setting(
                                                    "rise_ticks",
                                                    Codec.intRange(1, 7200),
                                                    DEFAULT.riseTicks())
                                            .forGetter(KnockdownSettings::riseTicks),
                                    Settings.setting(
                                                    "roll_from_ticks",
                                                    Codec.intRange(1, 7200),
                                                    DEFAULT.rollFromTicks())
                                            .forGetter(KnockdownSettings::rollFromTicks),
                                    Settings.setting(
                                                    "roll_through_ticks",
                                                    Codec.intRange(1, 7200),
                                                    DEFAULT.rollThroughTicks())
                                            .forGetter(KnockdownSettings::rollThroughTicks),
                                    Settings.setting("sources", Sources.CODEC, DEFAULT.sources())
                                            .forGetter(KnockdownSettings::sources),
                                    Throw.CODEC.forGetter(KnockdownSettings::flight))
                            .apply(i, KnockdownSettings::new));

    public record Sources(
            int melee,
            int tierMax,
            int arrow,
            int explosionCap,
            boolean bossesGivePoints,
            BossRules bosses) {
        static final Sources DEFAULT = new Sources(15, 30, 5, 60, true, BossRules.DEFAULT);
        static final Codec<Sources> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "melee",
                                                        Codec.intRange(0, 100000),
                                                        DEFAULT.melee())
                                                .forGetter(Sources::melee),
                                        Settings.setting(
                                                        "tier_max",
                                                        Codec.intRange(0, 100000),
                                                        DEFAULT.tierMax())
                                                .forGetter(Sources::tierMax),
                                        Settings.setting(
                                                        "arrow",
                                                        Codec.intRange(0, 100000),
                                                        DEFAULT.arrow())
                                                .forGetter(Sources::arrow),
                                        Settings.setting(
                                                        "explosion_cap",
                                                        Codec.intRange(0, 100000),
                                                        DEFAULT.explosionCap())
                                                .forGetter(Sources::explosionCap),
                                        Settings.setting(
                                                        "bosses_give_points",
                                                        Codec.BOOL,
                                                        DEFAULT.bossesGivePoints())
                                                .forGetter(Sources::bossesGivePoints),
                                        Settings.setting(
                                                        "bosses",
                                                        BossRules.CODEC,
                                                        BossRules.DEFAULT)
                                                .forGetter(Sources::bosses))
                                .apply(i, Sources::new));
    }
}
