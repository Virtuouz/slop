package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import net.minecraft.core.Direction;

/**
 * The way in as the outside sees it: positions counted by steps away from it and to its sides.
 *
 * @param x the middle of the outermost blocks of the doorway, and so is {@code z}
 * @param y the height a player walks at there
 * @param front the direction that leads away
 */
record Way(int x, int y, int z, Direction front, int width, int height) {
    static Way of(Plan plan) {
        Opening opening =
                plan.openings().stream()
                        .filter(o -> o.kind().equals("doorway"))
                        .findFirst()
                        .orElse(null);
        if (opening == null) {
            return null;
        }
        Direction front = Palette.direction(opening.facing());
        Box box = opening.box();
        Pos from = box.from();
        boolean alongX = front.getAxis() == Direction.Axis.Z;
        int x =
                alongX
                        ? from.x() + box.width() / 2
                        : front == Direction.EAST ? from.x() + box.width() - 1 : from.x();
        int z =
                alongX
                        ? front == Direction.SOUTH ? from.z() + box.length() - 1 : from.z()
                        : from.z() + box.length() / 2;
        return new Way(
                x, from.y(), z, front, alongX ? box.width() : box.length(), box.height());
    }

    int x(int away, int side) {
        return x + front.getStepX() * away + front.getClockWise().getStepX() * side;
    }

    int z(int away, int side) {
        return z + front.getStepZ() * away + front.getClockWise().getStepZ() * side;
    }

    /** Whether the spot is in the space that has to stay free before the door. */
    boolean before(int atX, int atY, int atZ) {
        int away = (atX - x) * front.getStepX() + (atZ - z) * front.getStepZ();
        Direction side = front.getClockWise();
        int off = (atX - x) * side.getStepX() + (atZ - z) * side.getStepZ();
        return away >= 1 && away <= 3 && Math.abs(off) <= width / 2 && atY >= y && atY < y + height;
    }
}
