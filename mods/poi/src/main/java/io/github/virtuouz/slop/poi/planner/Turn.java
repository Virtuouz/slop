package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns what was planned with its front to the south so that the front is where the site wants it.
 *
 * @param quarters clockwise quarter turns, as seen from above
 * @param width of the ground plan before it is turned, and so is {@code length}
 */
record Turn(int quarters, int width, int length) {
    /** From the south to this side. */
    static Turn to(Facing front, int width, int length) {
        return new Turn(Math.floorMod(front.ordinal() - Facing.SOUTH.ordinal(), 4), width, length);
    }

    private int x(int x, int z) {
        return switch (quarters) {
            case 0 -> x;
            case 1 -> length - 1 - z;
            case 2 -> width - 1 - x;
            default -> z;
        };
    }

    private int z(int x, int z) {
        return switch (quarters) {
            case 0 -> z;
            case 1 -> x;
            case 2 -> length - 1 - z;
            default -> width - 1 - x;
        };
    }

    Pos of(Pos pos) {
        return new Pos(x(pos.x(), pos.z()), pos.y(), z(pos.x(), pos.z()));
    }

    Facing of(Facing side) {
        return Facing.values()[(side.ordinal() + quarters) % 4];
    }

    Box of(Box box) {
        int farX = box.from().x() + box.width() - 1;
        int farZ = box.from().z() + box.length() - 1;
        Pos a = of(box.from());
        Pos b = of(new Pos(farX, box.from().y(), farZ));
        return new Box(
                new Pos(Math.min(a.x(), b.x()), a.y(), Math.min(a.z(), b.z())),
                Math.abs(a.x() - b.x()) + 1,
                box.height(),
                Math.abs(a.z() - b.z()) + 1);
    }

    Room of(Room room) {
        return new Room(
                room.spot(),
                of(room.box()),
                room.floor(),
                room.outer().stream().map(this::of).toList());
    }

    Door of(Door door) {
        return new Door(
                door.from(),
                door.to(),
                door.mark(),
                of(door.box()),
                door.passage().stream().map(this::of).toList(),
                of(door.facing()));
    }

    Stairs of(Stairs stairs) {
        return new Stairs(
                stairs.from(),
                stairs.to(),
                stairs.mark(),
                stairs.kind(),
                of(stairs.box()),
                of(stairs.facing()));
    }

    Opening of(Opening opening) {
        return new Opening(opening.kind(), of(opening.box()), of(opening.facing()));
    }

    Volume of(Volume volume) {
        return new Volume(volume.kind(), of(volume.box()));
    }

    Grounds of(Grounds grounds) {
        return new Grounds(
                grounds.storey(),
                of(grounds.area()),
                grounds.open().stream().map(this::of).toList(),
                grounds.walls().stream().map(this::of).toList(),
                grounds.parts().stream()
                        .map(part ->
                                new Grounds.Part(
                                        part.name(), part.first(), part.spots(), of(part.box())))
                        .toList(),
                grounds.posts().stream()
                        .map(post ->
                                new Grounds.Post(
                                        post.kind(),
                                        of(post.pos()),
                                        of(post.facing()),
                                        post.spot()))
                        .toList());
    }

    private Grounds.Open of(Grounds.Open open) {
        Box turned = of(open.box());
        if (open.feet().isEmpty()) {
            return new Grounds.Open(open.spot(), open.kind(), turned, List.of());
        }
        Box box = open.box();
        Integer[] feet = new Integer[open.feet().size()];
        for (int z = box.from().z(); z < box.from().z() + box.length(); z++) {
            for (int x = box.from().x(); x < box.from().x() + box.width(); x++) {
                int atX = x(x, z) - turned.from().x();
                int atZ = z(x, z) - turned.from().z();
                feet[atZ * turned.width() + atX] = open.feetAt(x, z);
            }
        }
        return new Grounds.Open(open.spot(), open.kind(), turned, List.of(feet));
    }

    /** A height for every column of the turned site, as the unturned one sees them. */
    List<Integer> back(List<Integer> turned) {
        if (turned.isEmpty()) {
            return turned;
        }
        int across = quarters % 2 == 0 ? width : length;
        List<Integer> heights = new ArrayList<>(turned.size());
        for (int z = 0; z < length; z++) {
            for (int x = 0; x < width; x++) {
                heights.add(turned.get(z(x, z) * across + x(x, z)));
            }
        }
        return heights;
    }
}
