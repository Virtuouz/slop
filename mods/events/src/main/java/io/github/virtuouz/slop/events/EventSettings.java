package io.github.virtuouz.slop.events;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

record EventSettings(
        List<ResourceLocation> disabled,
        int maxMobs,
        int participation,
        DirectorSettings director,
        boolean faces) {
    EventSettings(List<ResourceLocation> disabled, int maxMobs, int participation) {
        this(disabled, maxMobs, participation, DirectorSettings.DEFAULTS);
    }

    EventSettings(
            List<ResourceLocation> disabled,
            int maxMobs,
            int participation,
            DirectorSettings director) {
        this(disabled, maxMobs, participation, director, true);
    }

    static final EventSettings DEFAULTS =
            new EventSettings(List.of(SlopEvents.id("example"), SlopEvents.id("swarm")), 16, 100);
    static final Codec<EventSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "disabled",
                                                    ResourceLocation.CODEC.listOf(),
                                                    DEFAULTS.disabled())
                                            .forGetter(EventSettings::disabled),
                                    Settings.setting(
                                                    "max_mobs",
                                                    Codec.intRange(1, 128),
                                                    DEFAULTS.maxMobs())
                                            .forGetter(EventSettings::maxMobs),
                                    Settings.setting(
                                                    "participation_ticks",
                                                    Codec.intRange(1, 72000),
                                                    DEFAULTS.participation())
                                            .forGetter(EventSettings::participation),
                                    Settings.setting(
                                                    "director",
                                                    DirectorSettings.CODEC,
                                                    DEFAULTS.director())
                                            .forGetter(EventSettings::director),
                                    Settings.setting(
                                                    "borrow_player_skins",
                                                    Codec.BOOL,
                                                    DEFAULTS.faces())
                                            .forGetter(EventSettings::faces))
                            .apply(i, EventSettings::new));
}
