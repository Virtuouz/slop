package io.github.virtuouz.slop.combat.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.StringRepresentable;

/** Keys are damage types, named weapon strokes or named affix moves. */
public record BossRules(
        int quick,
        int strong,
        double ceiling,
        int protection,
        int minimumWarning,
        int followDelay,
        Map<String, Kind> attacks) {
    public enum Kind implements StringRepresentable {
        QUICK,
        STRONG,
        KNOCKDOWN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    double gain(String key, double size, double current, boolean brokenGuard) {
        Kind kind = attacks.getOrDefault(key, Kind.QUICK);
        double limit = kind == Kind.KNOCKDOWN ? size : size * ceiling;
        double amount =
                brokenGuard
                        ? size * .5
                        : switch (kind) {
                            case KNOCKDOWN -> size;
                            case STRONG -> strong;
                            case QUICK -> quick;
                        };
        // A different source may have put the bar above the boss ceiling already.
        return Math.max(0, Math.min(amount, limit - current));
    }

    private static Map<String, Kind> defaults() {
        Map<String, Kind> map = new HashMap<>();
        for (String id :
                List.of(
                        "aveline/fall",
                        "aveline/split",
                        "giant_fist",
                        "black_flame",
                        "wound_fist",
                        "vortex_of_will",
                        "eclipse_dash")) map.put("slop_bosses:" + id, Kind.KNOCKDOWN);
        for (String id :
                List.of(
                        "aveline/verdict",
                        "aveline/leap",
                        "aveline/long_leap",
                        "aveline/fullmoon",
                        "aveline/hook",
                        "aveline/parting",
                        "aveline/harvest",
                        "eclipse_rising")) map.put("slop_bosses:" + id, Kind.STRONG);
        for (String id :
                List.of(
                        "cleave",
                        "soul_lance",
                        "cataclysm",
                        "web_pounce",
                        "void_gaze",
                        "triple_hex",
                        "blood_sigil",
                        "grave_slam",
                        "rune_circle",
                        "snare_leap",
                        "lesser_hex",
                        "single_verdict",
                        "glance",
                        "cinder_dash")) map.put("affix:" + id, Kind.KNOCKDOWN);
        for (String id :
                List.of(
                        "chain_drag",
                        "bone_prison",
                        "silk_lash",
                        "lunge",
                        "iron_halo",
                        "short_chain",
                        "rusted_halo")) map.put("affix:" + id, Kind.STRONG);
        map.put("minecraft:sonic_boom", Kind.KNOCKDOWN);
        map.put("minecraft:wither_spawn", Kind.KNOCKDOWN);
        map.put("minecraft:wither_skull", Kind.STRONG);
        return Map.copyOf(map);
    }

    static final BossRules DEFAULT = new BossRules(8, 25, .9, 240, 20, 11, defaults());
    static final Codec<BossRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("quick", Codec.intRange(5, 10), DEFAULT.quick)
                                            .forGetter(BossRules::quick),
                                    Settings.setting(
                                                    "strong",
                                                    Codec.intRange(20, 30),
                                                    DEFAULT.strong)
                                            .forGetter(BossRules::strong),
                                    Settings.setting(
                                                    "ceiling",
                                                    Codec.doubleRange(0, .9),
                                                    DEFAULT.ceiling)
                                            .forGetter(BossRules::ceiling),
                                    Settings.setting(
                                                    "protection_ticks",
                                                    Codec.intRange(1, 72000),
                                                    DEFAULT.protection)
                                            .forGetter(BossRules::protection),
                                    Settings.setting(
                                                    "minimum_warning_ticks",
                                                    Codec.intRange(20, 72000),
                                                    DEFAULT.minimumWarning)
                                            .forGetter(BossRules::minimumWarning),
                                    Settings.setting(
                                                    "follow_delay_ticks",
                                                    Codec.intRange(0, 72000),
                                                    DEFAULT.followDelay)
                                            .forGetter(BossRules::followDelay),
                                    Settings.setting(
                                                    "attacks",
                                                    Codec.unboundedMap(
                                                            Codec.STRING,
                                                            StringRepresentable.fromEnum(
                                                                    Kind::values)),
                                                    DEFAULT.attacks)
                                            .forGetter(BossRules::attacks))
                            .apply(i, BossRules::new));
}
