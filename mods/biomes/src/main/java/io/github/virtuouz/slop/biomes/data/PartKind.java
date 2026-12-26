package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.stream.Stream;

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

    public static final PartKind<Location> LOCATION = new PartKind<>("location", Location.CODEC);

    /**
     * Which places stand there (#385). Nothing reads this yet. It is put together like every part
     * and kept with the biome, but its fields aren't checked: give it a record and a codec like the
     * others when it is built.
     */
    public static final PartKind<JsonObject> PLACES = new PartKind<>("places", null);

    /** Not a part of a biome itself: {@code growth} names them. */
    public static final PartKind<Thing> THING = new PartKind<>("thing", Thing.CODEC);

    /** What a biome's file can have. */
    public static final List<PartKind<?>> ALL =
            List.of(GROUND, GROWTH, MOOD, LIFE, PLACES, LOCATION);

    /** What has files of its own. */
    public static final List<PartKind<?>> FILES =
            Stream.concat(ALL.stream(), Stream.of(THING)).toList();

    private final String name;
    private final Codec<T> codec;

    private PartKind(String name, Codec<T> codec) {
        this.name = name;
        this.codec = codec;
    }

    public String folder() {
        return name;
    }

    /** Whether something reads this part yet. */
    public boolean used() {
        return codec != null;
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
