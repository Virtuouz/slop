package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.util.ExtraCodecs;

/**
 * How it feels to stand there. All but client goes to every player through the game.
 *
 * @param weather temperature below 0.15 brings snow and ice
 * @param particles the game's particle with its options, and {@code chance}
 */
public record Mood(
        Weather weather,
        Colors colors,
        Optional<JsonElement> particles,
        Sounds sounds,
        Atmosphere client) {
    public record Weather(float temperature, float downfall, boolean precipitation) {}

    /** Those left out are the game's usual ones. */
    public record Colors(
            Optional<Integer> sky,
            int fog,
            int water,
            int waterFog,
            Optional<Integer> grass,
            Optional<Integer> leaves) {}

    /**
     * @param loop always to be heard
     * @param mood now and then in the dark, by default the game's cave sounds
     * @param extra at random
     */
    public record Sounds(
            Optional<String> loop,
            Optional<String> mood,
            Optional<Extra> extra,
            Optional<String> music) {
        private static final Sounds NONE =
                new Sounds(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        private static final Codec<Sounds> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Fields.ID, "loop")
                                                        .forGetter(Sounds::loop),
                                                Fields.optional(Fields.ID, "mood")
                                                        .forGetter(Sounds::mood),
                                                Fields.optional(Extra.CODEC, "extra")
                                                        .forGetter(Sounds::extra),
                                                Fields.optional(Fields.ID, "music")
                                                        .forGetter(Sounds::music))
                                        .apply(instance, Sounds::new)));
    }

    /**
     * @param chance in each tick
     */
    public record Extra(String sound, double chance) {
        private static final Codec<Extra> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.ID.fieldOf("sound").forGetter(Extra::sound),
                                                Fields.optional(
                                                                Codec.doubleRange(0, 1),
                                                                "chance",
                                                                0.0111)
                                                        .forGetter(Extra::chance))
                                        .apply(instance, Extra::new)));
    }

    private static final int FOG = 0xC0D8FF;
    private static final int WATER = 0x3F76E4;
    private static final int WATER_FOG = 0x050533;

    static final Codec<Mood> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Codec.floatRange(-2, 2),
                                                            "temperature",
                                                            0.8F)
                                                    .forGetter(m -> m.weather.temperature),
                                            Fields.optional(
                                                            Codec.floatRange(0, 1),
                                                            "downfall",
                                                            0.4F)
                                                    .forGetter(m -> m.weather.downfall),
                                            Fields.optional(Codec.BOOL, "precipitation", true)
                                                    .forGetter(m -> m.weather.precipitation),
                                            Fields.optional(Fields.COLOR, "sky")
                                                    .forGetter(m -> m.colors.sky),
                                            Fields.optional(Fields.COLOR, "fog", FOG)
                                                    .forGetter(m -> m.colors.fog),
                                            Fields.optional(Fields.COLOR, "water", WATER)
                                                    .forGetter(m -> m.colors.water),
                                            Fields.optional(Fields.COLOR, "water_fog", WATER_FOG)
                                                    .forGetter(m -> m.colors.waterFog),
                                            Fields.optional(Fields.COLOR, "grass")
                                                    .forGetter(m -> m.colors.grass),
                                            Fields.optional(Fields.COLOR, "leaves")
                                                    .forGetter(m -> m.colors.leaves),
                                            Fields.optional(ExtraCodecs.JSON, "particles")
                                                    .forGetter(Mood::particles),
                                            Fields.optional(Sounds.CODEC, "sounds", Sounds.NONE)
                                                    .forGetter(Mood::sounds),
                                            Fields.optional(
                                                            Atmosphere.CODEC,
                                                            "client",
                                                            Atmosphere.NONE)
                                                    .forGetter(Mood::client))
                                    .apply(
                                            instance,
                                            (temperature,
                                                    downfall,
                                                    precipitation,
                                                    sky,
                                                    fog,
                                                    water,
                                                    waterFog,
                                                    grass,
                                                    leaves,
                                                    particles,
                                                    sounds,
                                                    client) ->
                                                    new Mood(
                                                            new Weather(
                                                                    temperature,
                                                                    downfall,
                                                                    precipitation),
                                                            new Colors(
                                                                    sky, fog, water, waterFog,
                                                                    grass, leaves),
                                                            particles,
                                                            sounds,
                                                            client))));
}
