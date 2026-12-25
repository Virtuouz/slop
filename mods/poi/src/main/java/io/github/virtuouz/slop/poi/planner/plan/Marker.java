package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A place for something that goes into a room.
 *
 * @param id what goes there: a piece, a loot table, a mob or what a boss slot asks for
 */
public record Marker(Kind kind, String id, Pos pos, Facing facing, int spot) {
    /** A fire against a wall, above which the outside may put a chimney. */
    public static final String FIREPLACE = "slop_poi:fireplace";

    public enum Kind {
        FURNITURE,
        LOOT,
        MOB,
        BOSS,
        /** Carpets, hanging lamps and the like, which are in nobody's way. */
        DECOR;

        static final Codec<Kind> CODEC = Names.of(Kind.class);
    }

    static final Codec<Marker> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Kind.CODEC.fieldOf("kind").forGetter(Marker::kind),
                                    Codec.STRING.fieldOf("id").forGetter(Marker::id),
                                    Pos.CODEC.fieldOf("pos").forGetter(Marker::pos),
                                    Facing.CODEC.fieldOf("facing").forGetter(Marker::facing),
                                    Codec.INT.fieldOf("spot").forGetter(Marker::spot))
                            .apply(instance, Marker::new));
}
