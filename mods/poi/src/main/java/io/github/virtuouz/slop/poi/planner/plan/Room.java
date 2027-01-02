package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * The space of a spot on the room map, inside its walls.
 *
 * @param floor the storey: 0 is the entrance's, above it counts up and below it down
 * @param outer the sides with a wall that has the open air beyond, at least in part; none below
 *     ground
 * @param open how high it is open over each block of its floor, x by x and then z by z, as one
 *     digit to base 36; none for a box
 */
public record Room(int spot, Box box, int floor, List<Facing> outer, Optional<String> open) {
    public Room {
        outer = List.copyOf(outer);
    }

    public Room(int spot, Box box, int floor, List<Facing> outer) {
        this(spot, box, floor, outer, Optional.empty());
    }

    /** The same with other walls and another ceiling: how high it is open at each x and z. */
    public Room cut(int[][] high) {
        StringBuilder digits = new StringBuilder();
        for (int z = 0; z < box.length(); z++) {
            for (int x = 0; x < box.width(); x++) {
                digits.append(Character.forDigit(high[x][z], 36));
            }
        }
        return new Room(spot, box, floor, outer, Optional.of(digits.toString()));
    }

    /** How many blocks are open over its floor there, which is in the place's coordinates. */
    public int open(int x, int z) {
        int at = (z - box.from().z()) * box.width() + x - box.from().x();
        return open.map(digits -> Character.digit(digits.charAt(at), 36)).orElse(box.height());
    }

    static final Codec<Room> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.INT.fieldOf("spot").forGetter(Room::spot),
                                    Box.CODEC.fieldOf("box").forGetter(Room::box),
                                    Codec.INT.fieldOf("floor").forGetter(Room::floor),
                                    Facing.CODEC.listOf().fieldOf("outer").forGetter(Room::outer),
                                    Codec.STRING.optionalFieldOf("open").forGetter(Room::open))
                            .apply(instance, Room::new));
}
