package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.world.Canvas;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws on the canvas but never into the space of a room, doorway, corridor or flight of stairs, so
 * that nothing the outside does can shut a way that the plan was walked on.
 */
final class Pen {
    private final Canvas canvas;
    private final List<Box> inside = new ArrayList<>();
    private final List<Box> stairs = new ArrayList<>();

    Pen(Canvas canvas, Plan plan) {
        this.canvas = canvas;
        plan.rooms().forEach(room -> inside.add(room.box()));
        plan.doors()
                .forEach(door -> {
                    inside.add(door.box());
                    inside.addAll(door.passage());
                });
        plan.openings().stream()
                .filter(opening -> plan.damage().isEmpty() || !opening.kind().equals("breach"))
                .forEach(opening -> inside.add(opening.box()));
        plan.stairs().forEach(flight -> stairs.add(flight.box()));
        inside.addAll(stairs);
        // A place of parts has hundreds of them, and each block that is drawn asks all.
        inside.removeIf(box -> !near(box));
        stairs.removeIf(box -> !near(box));
    }

    /** Whether a box, or a wall around it, is in the columns that can be drawn on. */
    private boolean near(Box box) {
        Pos from = box.from();
        return from.x() - 1 <= canvas.maxX()
                && from.x() + box.width() >= canvas.minX()
                && from.z() - 1 <= canvas.maxZ()
                && from.z() + box.length() >= canvas.minZ();
    }

    Canvas canvas() {
        return canvas;
    }

    /** Whether the column is in the chunk, to leave out work early. */
    boolean reaches(int x, int z) {
        return x >= canvas.minX() && x <= canvas.maxX() && z >= canvas.minZ() && z <= canvas.maxZ();
    }

    void set(int x, int y, int z, BlockState state) {
        if (reaches(x, z) && !walked(x, y, z)) {
            canvas.set(x, y, z, state);
        }
    }

    /** Cuts away the land or a tree, see {@link Canvas#clear}. */
    void cut(int x, int y, int z) {
        if (reaches(x, z) && !walked(x, y, z)) {
            canvas.clear(x, y, z);
        }
    }

    private boolean walked(int x, int y, int z) {
        for (Box box : inside) {
            if (contains(box, x, y, z)) {
                return true;
            }
        }
        return false;
    }

    void air(int x, int y, int z) {
        set(x, y, z, Blocks.AIR.defaultBlockState());
    }

    /** Breaks a block of a wall, unless it is walked on or stands around stairs. */
    void broken(int x, int y, int z) {
        for (Box box : inside) {
            Pos from = box.from();
            if (y == from.y() - 1 && around(box, x, z)) {
                return;
            }
        }
        for (Box box : stairs) {
            if (around(box, x, z)
                    && y >= box.from().y() - 1
                    && y <= box.from().y() + box.height()) {
                return;
            }
        }
        air(x, y, z);
    }

    static boolean contains(Box box, int x, int y, int z) {
        Pos from = box.from();
        return x >= from.x()
                && x < from.x() + box.width()
                && y >= from.y()
                && y < from.y() + box.height()
                && z >= from.z()
                && z < from.z() + box.length();
    }

    private static boolean around(Box box, int x, int z) {
        Pos from = box.from();
        return x >= from.x() - 1
                && x <= from.x() + box.width()
                && z >= from.z() - 1
                && z <= from.z() + box.length();
    }
}
