package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/** The part {@code morwenna} of the config: the numbers of her moves. */
public record MorwennaConfig(DanceSettings dance, TeleportSettings teleport, NunSettings nuns) {
    public static final MorwennaConfig DEFAULT =
            new MorwennaConfig(
                    DanceSettings.DEFAULT, TeleportSettings.DEFAULT, NunSettings.DEFAULT);

    public static final Codec<MorwennaConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("dance", DanceSettings.CODEC, DEFAULT.dance)
                                            .forGetter(MorwennaConfig::dance),
                                    Settings.setting(
                                                    "teleport",
                                                    TeleportSettings.CODEC,
                                                    DEFAULT.teleport)
                                            .forGetter(MorwennaConfig::teleport),
                                    Settings.setting("nuns", NunSettings.CODEC, DEFAULT.nuns)
                                            .forGetter(MorwennaConfig::nuns))
                            .apply(i, MorwennaConfig::new));
}
