package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.List;

/**
 * The parts of a biome. Each is a field of the biome's file and a folder of files of its own.
 *
 * @param <T> what a part's file says
 */
public final class PartKind<T> {
    public static final PartKind<Ground> GROUND = new PartKind<>("ground", Ground.CODEC);
    public static final PartKind<Growth> GROWTH = new PartKind<>("growth", Growth.CODEC);
    public static final PartKind<Mood> MOOD = new PartKind<>("mood", Mood.CODEC);
    public static final PartKind<Life> LIFE = new PartKind<>("life", Life.CODEC);
    public static final PartKind<Places> PLACES = new PartKind<>("places", Places.CODEC);
    public static final PartKind<Location> LOCATION = new PartKind<>("location", Location.CODEC);

    public static final List<PartKind<?>> ALL =
            List.of(GROUND, GROWTH, MOOD, LIFE, PLACES, LOCATION);

    private final String name;
    private final Codec<T> codec;

    private PartKind(String name, Codec<T> codec) {
        this.name = name;
        this.codec = codec;
    }

    public String folder() {
        return name;
    }

    public T read(JsonObject json) {
        return codec.parse(JsonOps.INSTANCE, json).getOrThrow(PartKind::mistake);
    }

    /** Without the piece of the file that the game's messages end with. */
    private static Mistake mistake(String message) {
        return new Mistake(message.replaceAll(" missed input: .*", ""));
    }

    @Override
    public String toString() {
        return name;
    }
}
