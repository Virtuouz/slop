package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * What a place of several buildings has besides them: its yard, its wall, and who may stand where.
 *
 * @param storey blocks from floor to floor, in every building
 * @param area the ground plan of the whole place, from the lowest floor to the highest ceiling
 * @param open the spots of the map that are under the open sky; they have no {@link Room}
 * @param walls the solid parts of the wall between the buildings that stand in it
 * @param parts the buildings
 * @param posts places to stand at, for whoever puts guards there
 */
public record Grounds(
        int storey,
        Box area,
        List<Open> open,
        List<Box> walls,
        List<Part> parts,
        List<Post> posts) {
    /** The free height that is kept over open ground. */
    public static final int HEADROOM = 4;

    public Grounds {
        open = List.copyOf(open);
        walls = List.copyOf(walls);
        parts = List.copyOf(parts);
        posts = List.copyOf(posts);
    }

    public static final String YARD = "yard";
    public static final String WALK = "walk";
    public static final String TOP = "top";

    /**
     * Open ground. Buildings and walls that stand in a yard take their share of it away.
     *
     * @param kind {@link #YARD}, {@link #WALK} on the wall or the {@link #TOP} of a building
     * @param box the space to walk in, from the lowest height that feet are at
     * @param feet the height that feet are at in each column, row by row along x; empty if it is
     *     the box's lowest everywhere
     */
    public record Open(int spot, String kind, Box box, List<Integer> feet) {
        public Open {
            feet = List.copyOf(feet);
        }

        public boolean covers(int x, int z) {
            return x >= box.from().x()
                    && z >= box.from().z()
                    && x < box.from().x() + box.width()
                    && z < box.from().z() + box.length();
        }

        /** The height that feet are at in a column of the box. */
        public int feetAt(int x, int z) {
            return feet.isEmpty()
                    ? box.from().y()
                    : feet.get((z - box.from().z()) * box.width() + x - box.from().x());
        }

        static final Codec<Open> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Codec.INT.fieldOf("spot").forGetter(Open::spot),
                                        Codec.STRING.fieldOf("kind").forGetter(Open::kind),
                                        Box.CODEC.fieldOf("box").forGetter(Open::box),
                                        Codec.INT.listOf().fieldOf("feet").forGetter(Open::feet))
                                .apply(instance, Open::new));
    }

    /**
     * @param name as in the {@code parts} file; several scattered ones have the same
     * @param first its first spot on the map, and it has {@code spots} of them in a row
     * @param box its outer walls, with the lowest floor and the roof
     */
    public record Part(String name, int first, int spots, Box box) {
        public boolean has(int spot) {
            return spot >= first && spot < first + spots;
        }

        static final Codec<Part> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Codec.STRING.fieldOf("name").forGetter(Part::name),
                                        Codec.INT.fieldOf("first").forGetter(Part::first),
                                        Codec.INT.fieldOf("spots").forGetter(Part::spots),
                                        Box.CODEC.fieldOf("box").forGetter(Part::box))
                                .apply(instance, Part::new));
    }

    /**
     * @param kind {@code wall_walk}, {@code tower_top}, {@code gate} or {@code yard}
     * @param pos where the feet are
     * @param facing what it looks out over
     * @param spot of the map
     */
    public record Post(String kind, Pos pos, Facing facing, int spot) {
        static final Codec<Post> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Codec.STRING.fieldOf("kind").forGetter(Post::kind),
                                        Pos.CODEC.fieldOf("pos").forGetter(Post::pos),
                                        Facing.CODEC.fieldOf("facing").forGetter(Post::facing),
                                        Codec.INT.fieldOf("spot").forGetter(Post::spot))
                                .apply(instance, Post::new));
    }

    static final Codec<Grounds> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("storey").forGetter(Grounds::storey),
                                    Box.CODEC.fieldOf("area").forGetter(Grounds::area),
                                    Open.CODEC.listOf().fieldOf("open").forGetter(Grounds::open),
                                    Box.CODEC.listOf().fieldOf("walls").forGetter(Grounds::walls),
                                    Part.CODEC.listOf().fieldOf("parts").forGetter(Grounds::parts),
                                    Post.CODEC.listOf().fieldOf("posts").forGetter(Grounds::posts))
                            .apply(instance, Grounds::new));
}
