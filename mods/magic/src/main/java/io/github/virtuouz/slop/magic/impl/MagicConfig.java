package io.github.virtuouz.slop.magic.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.Rules;

/**
 * {@code config/slop_magic.json}. Players get the server's values.
 *
 * @param traceSeconds how long a sigil may take, from the key to its end
 * @param waitSeconds how long the finished spell waits in the hand
 * @param fizzleSeconds the cooldown of a spell that failed or was never released
 * @param cooldownFactor multiplies the cooldown of every spell
 * @param walkSpeed how fast one walks while tracing, where 1 is normal
 * @param staffStrength what a spell from a staff is worth, where 1 is a clean trace
 * @param blow the damage that spells of the one wand and book count in, that of a sword's light hit
 */
public record MagicConfig(
        Rules judging,
        double traceSeconds,
        double waitSeconds,
        double fizzleSeconds,
        double cooldownFactor,
        double walkSpeed,
        double roughStrength,
        double cleanStrength,
        double flawlessStrength,
        double staffStrength,
        double blow,
        Bolt bolt,
        Force force) {
    public record Force(
            double first,
            double second,
            double third,
            double beam,
            double push1,
            double push2,
            double push3,
            double boss,
            double bossDamage) {
        public static final Force DEFAULT = new Force(.25, .4, .9, 2.5, 2.25, 3.5, 5, .15, .6);

        static Codec<Force> codec() {
            return RecordCodecBuilder.create(i ->
                    i.group(
                                    setting("first", 0, 8, DEFAULT.first).forGetter(Force::first),
                                    setting("second", 0, 8, DEFAULT.second)
                                            .forGetter(Force::second),
                                    setting("third", 0, 8, DEFAULT.third).forGetter(Force::third),
                                    setting("beam", 0, 8, DEFAULT.beam).forGetter(Force::beam),
                                    setting("push1", 0, 8, DEFAULT.push1).forGetter(Force::push1),
                                    setting("push2", 0, 8, DEFAULT.push2).forGetter(Force::push2),
                                    setting("push3", 0, 8, DEFAULT.push3).forGetter(Force::push3),
                                    setting("boss", 0, .4, DEFAULT.boss).forGetter(Force::boss),
                                    setting("boss_damage", 0, 2, DEFAULT.bossDamage)
                                            .forGetter(Force::bossDamage))
                            .apply(i, Force::new));
        }

        public double recoil(int index) {
            return index == 0 ? first : index == 1 ? second : third;
        }

        public double throwDistance(int index) {
            return index == 0 ? push1 : index == 1 ? push2 : push3;
        }
    }

    /** What the wand shoots by itself. */
    public record Bolt(double damage, double seconds, double speed, double range) {
        static final Bolt DEFAULT = new Bolt(2.5, 0.6, 40, 24);

        static final Codec<Bolt> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        setting("damage", 0, 1000, DEFAULT.damage)
                                                .forGetter(Bolt::damage),
                                        setting("seconds", 0.05, 60, DEFAULT.seconds)
                                                .forGetter(Bolt::seconds),
                                        setting("speed", 1, 200, DEFAULT.speed)
                                                .forGetter(Bolt::speed),
                                        setting("range", 1, 64, DEFAULT.range)
                                                .forGetter(Bolt::range))
                                .apply(i, Bolt::new));

        public int ticks() {
            return MagicConfig.ticks(seconds);
        }
    }

    public static final MagicConfig DEFAULT =
            new MagicConfig(
                    Rules.DEFAULT,
                    8,
                    4,
                    1.5,
                    1,
                    0.4,
                    0.7,
                    1,
                    1.25,
                    0.75,
                    6,
                    Bolt.DEFAULT,
                    Force.DEFAULT);

    public static final Codec<MagicConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("judging", Rules.CODEC, DEFAULT.judging)
                                            .forGetter(MagicConfig::judging),
                                    setting("trace_seconds", 1, 60, DEFAULT.traceSeconds)
                                            .forGetter(MagicConfig::traceSeconds),
                                    setting("wait_seconds", 0.5, 60, DEFAULT.waitSeconds)
                                            .forGetter(MagicConfig::waitSeconds),
                                    setting("fizzle_seconds", 0, 60, DEFAULT.fizzleSeconds)
                                            .forGetter(MagicConfig::fizzleSeconds),
                                    setting("cooldown_factor", 0, 10, DEFAULT.cooldownFactor)
                                            .forGetter(MagicConfig::cooldownFactor),
                                    setting("walk_speed", 0, 1, DEFAULT.walkSpeed)
                                            .forGetter(MagicConfig::walkSpeed),
                                    setting("rough_strength", 0, 10, DEFAULT.roughStrength)
                                            .forGetter(MagicConfig::roughStrength),
                                    setting("clean_strength", 0, 10, DEFAULT.cleanStrength)
                                            .forGetter(MagicConfig::cleanStrength),
                                    setting("flawless_strength", 0, 10, DEFAULT.flawlessStrength)
                                            .forGetter(MagicConfig::flawlessStrength),
                                    setting("staff_strength", 0, 10, DEFAULT.staffStrength)
                                            .forGetter(MagicConfig::staffStrength),
                                    setting("blow", 0, 1000, DEFAULT.blow)
                                            .forGetter(MagicConfig::blow),
                                    Settings.setting("bolt", Bolt.CODEC, DEFAULT.bolt)
                                            .forGetter(MagicConfig::bolt),
                                    Settings.setting("staff_force", Force.codec(), DEFAULT.force)
                                            .forGetter(MagicConfig::force))
                            .apply(i, MagicConfig::new));

    private static ConfigFile<MagicConfig> file;

    public static void register() {
        file = ConfigFile.register(SlopMagic.MOD_ID, CODEC, DEFAULT);
    }

    public static ConfigFile<MagicConfig> file() {
        return file;
    }

    public static MagicConfig get() {
        return file.get();
    }

    private static MapCodec<Double> setting(String name, double min, double max, double value) {
        return Settings.setting(name, DataCodecs.number(name, min, max), value);
    }

    public static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    public double strength(Grade grade) {
        return switch (grade) {
            case FAILED -> 0;
            case ROUGH -> roughStrength;
            case CLEAN -> cleanStrength;
            case FLAWLESS -> flawlessStrength;
        };
    }
}
