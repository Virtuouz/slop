package io.github.virtuouz.slop.events;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

record EventSettings(
        int version,
        List<ResourceLocation> disabled,
        int maxMobs,
        int participation,
        MoonLook bloodMoon,
        DirectorSettings director,
        boolean faces) {
    /** The looks an event with the sky {@code slop_events:blood_moon} can have. */
    enum MoonLook implements StringRepresentable {
        WOUND,
        RING;

        static final Codec<MoonLook> CODEC = StringRepresentable.fromEnum(MoonLook::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    EventSettings(List<ResourceLocation> disabled, int maxMobs, int participation) {
        this(disabled, maxMobs, participation, DirectorSettings.DEFAULTS);
    }

    // An existing server may already have automatic starts enabled.
    static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(
                    3,
                    Set.of(),
                    1,
                    file -> {
                        if (file.has("disabled") && file.get("disabled").isJsonArray()) {
                            var disabled = file.getAsJsonArray("disabled");
                            var moon = new JsonPrimitive(SlopEvents.id("blood_moon").toString());
                            if ((!file.has("config_version")
                                            || file.get("config_version").getAsInt() < 1)
                                    && !disabled.contains(moon)) disabled.add(moon);
                            var camp =
                                    new JsonPrimitive(SlopEvents.id("second_campfire").toString());
                            if ((!file.has("config_version")
                                            || file.get("config_version").getAsInt() < 2)
                                    && !disabled.contains(camp)) disabled.add(camp);
                            var host = new JsonPrimitive(SlopEvents.id("host").toString());
                            if (!disabled.contains(host)) disabled.add(host);
                        }
                    });

    EventSettings(
            List<ResourceLocation> disabled,
            int maxMobs,
            int participation,
            DirectorSettings director) {
        this(UPGRADE.version(), disabled, maxMobs, participation, MoonLook.WOUND, director, true);
    }

    static final EventSettings DEFAULTS =
            new EventSettings(
                    List.of(
                            SlopEvents.id("host"),
                            SlopEvents.id("example"),
                            SlopEvents.id("swarm"),
                            SlopEvents.id("blood_moon"),
                            SlopEvents.id("second_campfire")),
                    16,
                    100);
    static final Codec<EventSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "config_version", Codec.INT, DEFAULTS.version())
                                            .forGetter(EventSettings::version),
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
                                                    "blood_moon_sky",
                                                    MoonLook.CODEC,
                                                    DEFAULTS.bloodMoon())
                                            .forGetter(EventSettings::bloodMoon),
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
