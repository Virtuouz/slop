package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.world.outside.Shaping.Joint;

/** The ground between the buildings of a place, and the wall around them. */
final class Yard {
    private Yard() {}

    /** Before the buildings, whose doors are then cut into the wall. */
    static void ground(Job job, Grounds grounds) {
        Pen pen = job.pen();
        Palette paint = job.paint();
        Grounds.Open yard = grounds.open().get(0);
        Box box = yard.box();
        // The land's own ground is left where the style has nothing to put on it.
        if (job.setting().relief().isEmpty() || paint.has(Palette.YARD)) {
            for (int x = box.from().x(); x < Joint.endX(box); x++) {
                for (int z = box.from().z(); z < Joint.endZ(box); z++) {
                    if (pen.reaches(x, z)) {
                        int y = yard.feetAt(x, z) - 1;
                        pen.set(x, y, z, paint.state(x, y, z, Palette.YARD));
                    }
                }
            }
        }
        for (Box wall : grounds.walls()) {
            for (int x = wall.from().x(); x < Joint.endX(wall); x++) {
                for (int z = wall.from().z(); z < Joint.endZ(wall); z++) {
                    if (!pen.reaches(x, z)) {
                        continue;
                    }
                    for (int y = wall.from().y(); y < Joint.endY(wall); y++) {
                        pen.set(x, y, z, paint.state(x, y, z, Palette.RAMPART));
                    }
                }
            }
        }
    }

    /** What keeps one from falling off a wall or a roof that is walked on. */
    static void battlements(Job job, Grounds grounds) {
        Box area = grounds.area();
        for (Grounds.Open open : grounds.open()) {
            if (open.kind().equals(Grounds.TOP)) {
                around(job, open.box());
            } else if (open.kind().equals(Grounds.WALK)) {
                Box box = open.box();
                boolean alongX = box.width() > box.length();
                int middle =
                        alongX
                                ? 2 * box.from().z() + box.length() - area.length()
                                : 2 * box.from().x() + box.width() - area.width();
                int size = alongX ? box.width() : box.length();
                for (int i = 0; i < size; i++) {
                    for (int side = -1; side <= 1; side += 2) {
                        int off = side < 0 ? -1 : alongX ? box.length() : box.width();
                        int x = box.from().x() + (alongX ? i : off);
                        int z = box.from().z() + (alongX ? off : i);
                        boolean outer = side < 0 == middle < 0;
                        stack(job, x, box.from().y(), z, outer && i / 2 % 2 == 0 ? 2 : 1);
                    }
                }
            }
        }
        boolean walk = grounds.open().stream().anyMatch(open -> open.kind().equals(Grounds.WALK));
        for (Box wall : walk ? java.util.List.<Box>of() : grounds.walls()) {
            boolean alongX = wall.width() > wall.length();
            for (int i = 0; i < Math.max(wall.width(), wall.length()); i++) {
                if ((wall.from().x() + wall.from().z() + i) % 2 == 0) {
                    for (int j = 0; j < Math.min(wall.width(), wall.length()); j++) {
                        int x = wall.from().x() + (alongX ? i : j);
                        int z = wall.from().z() + (alongX ? j : i);
                        stack(job, x, Joint.endY(wall), z, 1);
                    }
                }
            }
        }
    }

    private static void around(Job job, Box box) {
        for (int i = -1; i <= box.width(); i++) {
            for (int j = -1; j <= box.length(); j++) {
                if (i == -1 || j == -1 || i == box.width() || j == box.length()) {
                    boolean high = Math.floorDiv(i + j + 2, 2) % 2 == 0;
                    int x = box.from().x() + i;
                    int z = box.from().z() + j;
                    stack(job, x, box.from().y(), z, high ? 2 : 1);
                }
            }
        }
    }

    private static void stack(Job job, int x, int from, int z, int high) {
        for (int y = from; y < from + high; y++) {
            job.pen().set(x, y, z, job.paint().state(x, y, z, Palette.BATTLEMENT));
        }
    }
}
