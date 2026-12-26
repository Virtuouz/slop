package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The part {@code morwenna} that {@code config/slop_bosses.json} had before her numbers moved into
 * {@code data/slop_bosses/boss_fight/morwenna.json}. {@link OldSettings} takes over what a server's
 * owner changed in it, which is what differs from the defaults here. So these defaults stay as they
 * were then, whatever becomes of her fight.
 */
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
