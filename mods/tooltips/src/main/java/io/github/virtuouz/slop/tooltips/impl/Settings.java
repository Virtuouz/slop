package io.github.virtuouz.slop.tooltips.impl;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code config/slop_tooltips.json}. The mod stands alone, so it doesn't use the core's config
 * files.
 *
 * @param wrapShare the widest a line gets, as a part of the window's width
 * @param wrapMinWidth lines may always be this wide, so that small windows don't make them tiny
 * @param details whether marked lines wait for the details key
 * @param styles whether item tooltips get frames and colors
 * @param animate whether animated frames move
 */
public record Settings(
        boolean wrap,
        double wrapShare,
        int wrapMinWidth,
        boolean keepOnScreen,
        boolean scroll,
        boolean details,
        boolean styles,
        boolean animate) {
    public static final Settings DEFAULTS =
            new Settings(true, 0.45, 170, true, true, true, true, true);

    private static final Logger LOGGER = LoggerFactory.getLogger("slop_tooltips");

    private static final Codec<Settings> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.BOOL
                                            .optionalFieldOf("wrap", DEFAULTS.wrap)
                                            .forGetter(Settings::wrap),
                                    Codec.doubleRange(0.1, 1)
                                            .optionalFieldOf("wrap_width_share", DEFAULTS.wrapShare)
                                            .forGetter(Settings::wrapShare),
                                    Codec.intRange(40, 10_000)
                                            .optionalFieldOf(
                                                    "wrap_min_width", DEFAULTS.wrapMinWidth)
                                            .forGetter(Settings::wrapMinWidth),
                                    Codec.BOOL
                                            .optionalFieldOf(
                                                    "keep_on_screen", DEFAULTS.keepOnScreen)
                                            .forGetter(Settings::keepOnScreen),
                                    Codec.BOOL
                                            .optionalFieldOf("scroll", DEFAULTS.scroll)
                                            .forGetter(Settings::scroll),
                                    Codec.BOOL
                                            .optionalFieldOf("details", DEFAULTS.details)
                                            .forGetter(Settings::details),
                                    Codec.BOOL
                                            .optionalFieldOf("styles", DEFAULTS.styles)
                                            .forGetter(Settings::styles),
                                    Codec.BOOL
                                            .optionalFieldOf("animate", DEFAULTS.animate)
                                            .forGetter(Settings::animate))
                            .apply(instance, Settings::new));

    /** The widest a line of text may be in a window of this width. */
    public int wrapWidth(int window) {
        int share = (int) Math.round(window * wrapShare);
        return Math.min(Math.max(share, wrapMinWidth), window - 2 * Placement.FRAME);
    }

    /**
     * Reads the file, and writes it with every setting if it is missing or incomplete. A file that
     * can't be read is left alone and the defaults are used.
     */
    public static Settings load(Path path) {
        try {
            JsonElement found =
                    Files.exists(path) ? JsonParser.parseString(Files.readString(path)) : null;
            Settings settings =
                    found == null
                            ? DEFAULTS
                            : CODEC.parse(JsonOps.INSTANCE, found)
                                    .getOrThrow(JsonParseException::new);
            // The codec leaves out settings at their default, but the file shows every one.
            JsonObject all = new JsonObject();
            all.addProperty("wrap", settings.wrap);
            all.addProperty("wrap_width_share", settings.wrapShare);
            all.addProperty("wrap_min_width", settings.wrapMinWidth);
            all.addProperty("keep_on_screen", settings.keepOnScreen);
            all.addProperty("scroll", settings.scroll);
            all.addProperty("details", settings.details);
            all.addProperty("styles", settings.styles);
            all.addProperty("animate", settings.animate);
            if (found == null || !found.getAsJsonObject().keySet().containsAll(all.keySet())) {
                Files.createDirectories(path.getParent());
                Files.writeString(
                        path, new GsonBuilder().setPrettyPrinting().create().toJson(all) + "\n");
            }
            return settings;
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Could not read or write {}, using the defaults", path, e);
            return DEFAULTS;
        }
    }
}
