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
        FollowerSettings placeholderShade) {

    public static final FollowerConfig DEFAULT =
            new FollowerConfig(
                    new TroopSettings(1, 2, 3, 0.05, 10, 3, 5),
                    new FollowerSettings(1, 30, 25, 0.5, 10),
                    new FollowerSettings(1, 20, 25, 0.5, 8));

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
                                            .forGetter(FollowerConfig::placeholderShade))
                            .apply(i, FollowerConfig::new));

    /**
     * How the followers of this boss act together. Only the placeholder has any yet; a boss that
     * gets some gets a field here and a line in this.
     */
    TroopSettings troop(String boss) {
        return placeholder;
    }
}
