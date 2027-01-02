package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Finds the space inside a house that belongs to no room and that nobody can get into. */
final class Hollow {
    /**
     * So many blocks of floor are noticed, by whoever breaks a wall or looks at the house's size.
     */
    static final int SEEN = 8;

    private Hollow() {}

    /** The blocks of floor of the largest one. */
    static int largest(Plan plan) {
        return largest(plan.volumes(), plan.rooms(), plan.doors(), plan.stairs());
    }

    static int largest(
            List<Volume> volumes, List<Room> rooms, List<Door> doors, List<Stairs> stairs) {
        List<Box> taken = new ArrayList<>();
        rooms.forEach(room -> taken.add(room.box()));
        doors.forEach(door -> taken.addAll(door.passage()));
        stairs.forEach(flight -> taken.add(flight.box()));
        Set<Integer> storeys = new TreeSet<>();
        for (Room room : rooms) {
            storeys.add(room.box().from().y());
        }
        int largest = 0;
        for (Volume volume : volumes) {
            Box house = volume.box();
            for (int y : storeys) {
                if (y > house.from().y() && y + 1 < house.from().y() + house.height()
                        || y == house.from().y()) {
                    largest = Math.max(largest, largest(house, y, taken, volumes));
                }
            }
        }
        return largest;
    }

    private static int largest(Box house, int y, List<Box> taken, List<Volume> houses) {
        boolean[][] empty = new boolean[house.width()][house.length()];
        for (int i = 1; i < house.width() - 1; i++) {
            for (int j = 1; j < house.length() - 1; j++) {
                int x = house.from().x() + i;
                int z = house.from().z() + j;
                empty[i][j] =
                        taken.stream().noneMatch(box -> near(box, x, y, z))
                                && houses.stream()
                                        .noneMatch(other ->
                                                other.box() != house && near(other.box(), x, y, z));
            }
        }
        int largest = 0;
        for (int i = 0; i < empty.length; i++) {
            for (int j = 0; j < empty[i].length; j++) {
                largest = Math.max(largest, flood(empty, i, j));
            }
        }
        return largest;
    }

    private static int flood(boolean[][] empty, int i, int j) {
        int size = 0;
        Deque<int[]> open = new ArrayDeque<>(List.of(new int[] {i, j}));
        while (!open.isEmpty()) {
            int[] at = open.pop();
            if (at[0] < 0
                    || at[1] < 0
                    || at[0] >= empty.length
                    || at[1] >= empty[0].length
                    || !empty[at[0]][at[1]]) {
                continue;
            }
            empty[at[0]][at[1]] = false;
            size++;
            open.push(new int[] {at[0] + 1, at[1]});
            open.push(new int[] {at[0] - 1, at[1]});
            open.push(new int[] {at[0], at[1] + 1});
            open.push(new int[] {at[0], at[1] - 1});
        }
        return size;
    }

    /** In the box or its walls. */
    private static boolean near(Box box, int x, int y, int z) {
        return x >= box.from().x() - 1
                && x <= box.from().x() + box.width()
                && z >= box.from().z() - 1
                && z <= box.from().z() + box.length()
                && y >= box.from().y() - 1
                && y <= box.from().y() + box.height();
    }
}
