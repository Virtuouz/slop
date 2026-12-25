package io.github.virtuouz.slop.bosses.follower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The part {@code followers} of the config: for each boss with followers how they act together, and
 * for each follower kind its numbers.
 */
public record FollowerConfig(
        TroopSettings placeholder,
        FollowerSettings placeholderGuard,
        FollowerSettings placeholderShade,
        TroopSettings morwenna,
        FollowerSettings nunEmber,
        FollowerSettings nunChain,
        FollowerSettings nunVeil) {

    public static final FollowerConfig DEFAULT =
            new FollowerConfig(
                    new TroopSettings(1, 2, 3, 0.05, 10, 3, 5),
                    new FollowerSettings(1, 30, 25, 0.5, 10),
                    new FollowerSettings(1, 20, 25, 0.5, 8),
                    // One nun casts at a time; raising one takes 3 s, at most every 25 s.
                    new TroopSettings(1, 2.5, 3, 0.04, 25, 8, 6),
                    new FollowerSettings(1, 30, 25, 0.5, 10),
                    new FollowerSettings(1, 30, 25, 0.5, 10),
                    new FollowerSettings(1, 30, 25, 0.5, 10));

    public static final Codec<FollowerConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "placeholder",
                                                    TroopSettings.codec(DEFAULT.placeholder),
                                                    DEFAULT.placeholder)
                                            .forGetter(FollowerConfig::placeholder),
                                    Settings.setting(
                                                    "placeholder_guard",
                                                    FollowerSettings.codec(
                                                            DEFAULT.placeholderGuard),
                                                    DEFAULT.placeholderGuard)
                                            .forGetter(FollowerConfig::placeholderGuard),
                                    Settings.setting(
                                                    "placeholder_shade",
                                                    FollowerSettings.codec(
                                                            DEFAULT.placeholderShade),
                                                    DEFAULT.placeholderShade)
                                            .forGetter(FollowerConfig::placeholderShade),
                                    Settings.setting(
                                                    "morwenna",
                                                    TroopSettings.codec(DEFAULT.morwenna),
                                                    DEFAULT.morwenna)
                                            .forGetter(FollowerConfig::morwenna),
                                    Settings.setting(
                                                    "nun_ember",
                                                    FollowerSettings.codec(DEFAULT.nunEmber),
                                                    DEFAULT.nunEmber)
                                            .forGetter(FollowerConfig::nunEmber),
                                    Settings.setting(
                                                    "nun_chain",
                                                    FollowerSettings.codec(DEFAULT.nunChain),
                                                    DEFAULT.nunChain)
                                            .forGetter(FollowerConfig::nunChain),
                                    Settings.setting(
                                                    "nun_veil",
                                                    FollowerSettings.codec(DEFAULT.nunVeil),
                                                    DEFAULT.nunVeil)
                                            .forGetter(FollowerConfig::nunVeil))
                            .apply(i, FollowerConfig::new));

    /**
     * How the followers of this boss act together. A boss that gets some gets a field here and a
     * line in this.
     */
    TroopSettings troop(String boss) {
        return boss.equals("morwenna") ? morwenna : placeholder;
    }
}
