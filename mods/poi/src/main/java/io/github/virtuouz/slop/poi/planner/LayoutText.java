package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * The floor plans of a plan as text, for debugging, north at the top. {@code #} is wall, a blank is
 * outside the building, a room is filled with the digit or letter of its spot. Doorways are {@code
 * +}, locked {@code L}, hidden {@code ?}, shortcuts {@code !}, a corridor {@code :}, stairs {@code
 * S} (straight), {@code @} (spiral) or {@code H} (ladder), and the way in {@code E}.
 */
public final class LayoutText {
    private static final String SPOTS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDFGIJKMNOPQRTUVWXYZ";

    private LayoutText() {}

    public static String draw(Plan plan) {
        List<Box> all = new ArrayList<>();
        plan.volumes().forEach(volume -> all.add(volume.box()));
        plan.rooms().forEach(room -> all.add(room.box()));
        plan.doors().forEach(door -> all.addAll(door.passage()));
        plan.openings().forEach(opening -> all.add(opening.box()));
        if (all.isEmpty()) {
            return "";
        }
        int x0 = all.stream().mapToInt(box -> box.from().x()).min().orElseThrow() - 1;
        int z0 = all.stream().mapToInt(box -> box.from().z()).min().orElseThrow() - 1;
        int x1 = all.stream().mapToInt(box -> box.from().x() + box.width()).max().orElseThrow();
        int z1 = all.stream().mapToInt(box -> box.from().z() + box.length()).max().orElseThrow();
        StringBuilder text = new StringBuilder();
        TreeSet<Integer> floors = new TreeSet<>();
        plan.rooms().forEach(room -> floors.add(room.floor()));
        for (int floor : floors.descendingSet()) {
            char[][] grid = new char[z1 - z0 + 1][x1 - x0 + 1];
            for (char[] row : grid) {
                java.util.Arrays.fill(row, ' ');
            }
            int here = floor;
            List<Room> rooms = plan.rooms().stream().filter(room -> room.floor() == here).toList();
            int y = rooms.get(0).box().from().y();
            for (Volume volume : plan.volumes()) {
                Box box = volume.box();
                if (y >= box.from().y() && y < box.from().y() + box.height()) {
                    fill(grid, box, x0, z0, '#');
                }
            }
            // Below ground there is only rock, so each room brings its walls.
            for (Room room : rooms) {
                Box box = room.box();
                fill(grid, grown(box), x0, z0, '#');
            }
            for (Door door : plan.doors()) {
                door.passage().stream()
                        .filter(box -> box.from().y() == y)
                        .forEach(box -> fill(grid, grown(box), x0, z0, '#'));
            }
            for (Room room : rooms) {
                fill(grid, room.box(), x0, z0, SPOTS.charAt(room.spot() % SPOTS.length()));
            }
            for (Door door : plan.doors()) {
                if (door.box().from().y() == y) {
                    door.passage().forEach(box -> fill(grid, box, x0, z0, ':'));
                    fill(grid, door.box(), x0, z0, symbol(door.mark()));
                }
            }
            for (Opening opening : plan.openings()) {
                if (opening.box().from().y() == y) {
                    fill(grid, opening.box(), x0, z0, 'E');
                }
            }
            for (Stairs stairs : plan.stairs()) {
                Box box = stairs.box();
                if (y >= box.from().y() && y < box.from().y() + box.height() - 1) {
                    char symbol =
                            switch (stairs.kind()) {
                                case Stairs.STRAIGHT -> 'S';
                                case Stairs.SPIRAL -> '@';
                                default -> 'H';
                            };
                    fill(grid, box, x0, z0, symbol);
                }
            }
            text.append("floor ").append(floor).append('\n');
            for (char[] row : grid) {
                String line = new String(row).stripTrailing();
                if (!line.isEmpty()) {
                    text.append(line).append('\n');
                }
            }
        }
        return text.toString();
    }

    private static char symbol(RoomMap.Mark mark) {
        return switch (mark) {
            case OPEN -> '+';
            case LOCKED -> 'L';
            case SECRET -> '?';
            case SHORTCUT -> '!';
        };
    }

    private static Box grown(Box box) {
        return new Box(
                new io.github.virtuouz.slop.poi.planner.plan.Pos(
                        box.from().x() - 1, box.from().y(), box.from().z() - 1),
                box.width() + 2,
                box.height(),
                box.length() + 2);
    }

    private static void fill(char[][] grid, Box box, int x0, int z0, char with) {
        for (int z = box.from().z() - z0; z < box.from().z() - z0 + box.length(); z++) {
            for (int x = box.from().x() - x0; x < box.from().x() - x0 + box.width(); x++) {
                grid[z][x] = with;
            }
        }
    }
}
