package io.github.virtuouz.slop.titles.impl;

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
 * {@code config/slop_titles.json}: what each player wants to see. The mod stands alone, so it
 * doesn't use the core's config files.
 *
 * @param size of cards and bars, as a factor
 * @param position how much lower cards appear than their style says, in pixels of the interface
 * @param duration of cards, as a factor
 * @param lessMotion cards and bars only fade, and nothing in them moves
 * @param biomes whether biomes get cards, and the same for the others
 * @param cards whether any cards show
 * @param bossBars whether boss bars are restyled
 * @param seconds the least time between two cards for the same thing
 */
public record Settings(
        double size,
        int position,
        double duration,
        boolean lessMotion,
        boolean cards,
        boolean biomes,
        boolean dimensions,
        boolean places,
        boolean bosses,
        boolean mobs,
        boolean others,
        boolean bossBars,
        double seconds) {
    public static final Settings DEFAULTS =
            new Settings(1, 0, 1, false, true, true, true, true, true, true, true, true, 60);

    private static final Logger LOGGER = LoggerFactory.getLogger("slop_titles");

    private static final Codec<Settings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.doubleRange(0.25, 3)
                                            .optionalFieldOf("size", DEFAULTS.size)
                                            .forGetter(Settings::size),
                                    Codec.intRange(-100, 200)
                                            .optionalFieldOf("position", DEFAULTS.position)
                                            .forGetter(Settings::position),
                                    Codec.doubleRange(0.25, 5)
                                            .optionalFieldOf("duration", DEFAULTS.duration)
                                            .forGetter(Settings::duration),
                                    toggle("less_motion", DEFAULTS.lessMotion)
                                            .forGetter(Settings::lessMotion),
                                    toggle("cards", DEFAULTS.cards).forGetter(Settings::cards),
                                    toggle("biomes", DEFAULTS.biomes).forGetter(Settings::biomes),
                                    toggle("dimensions", DEFAULTS.dimensions)
                                            .forGetter(Settings::dimensions),
                                    toggle("places", DEFAULTS.places).forGetter(Settings::places),
                                    toggle("bosses", DEFAULTS.bosses).forGetter(Settings::bosses),
                                    toggle("mobs", DEFAULTS.mobs).forGetter(Settings::mobs),
                                    toggle("others", DEFAULTS.others).forGetter(Settings::others),
                                    toggle("boss_bars", DEFAULTS.bossBars)
                                            .forGetter(Settings::bossBars),
                                    Codec.doubleRange(0, 86_400)
                                            .optionalFieldOf("min_repeat_seconds", DEFAULTS.seconds)
                                            .forGetter(Settings::seconds))
                            .apply(i, Settings::new));

    private static com.mojang.serialization.MapCodec<Boolean> toggle(String name, boolean usual) {
        return Codec.BOOL.optionalFieldOf(name, usual);
    }

    /** Whether cards of this kind of trigger may show. */
    public boolean allows(String kind) {
        return cards
                && switch (kind) {
                    case "slop_titles:biome" -> biomes;
                    case "slop_titles:dimension" -> dimensions;
                    case "slop_titles:place" -> places;
                    case "slop_titles:boss_bar" -> bosses;
                    case "slop_titles:mob" -> mobs;
                    default -> others;
                };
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
            JsonObject all = settings.whole();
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

    /** With the defaults too, which the codec leaves out. */
    private JsonObject whole() {
        JsonObject all = new JsonObject();
        all.addProperty("size", size);
        all.addProperty("position", position);
        all.addProperty("duration", duration);
        all.addProperty("less_motion", lessMotion);
        all.addProperty("cards", cards);
        all.addProperty("biomes", biomes);
        all.addProperty("dimensions", dimensions);
        all.addProperty("places", places);
        all.addProperty("bosses", bosses);
        all.addProperty("mobs", mobs);
        all.addProperty("others", others);
        all.addProperty("boss_bars", bossBars);
        all.addProperty("min_repeat_seconds", seconds);
        return all;
    }
}
