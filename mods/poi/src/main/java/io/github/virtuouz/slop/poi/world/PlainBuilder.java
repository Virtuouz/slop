package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Plain boxes: the volumes as shells, the rooms and doors cut out of them, and one block for each
 * marker. Enough to see and check a plan until there is a better builder.
 *
 * <p>Besides the style's roles it knows {@code window}, {@code fence}, {@code rail}, {@code stair}
 * and {@code light}, which have a default.
 */
final class PlainBuilder implements Builder {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    @Override
    public void build(Prepared place, Canvas canvas) {
        Plan plan = place.saved().plan();
        Draw draw = new Draw(place, canvas);
        for (Volume volume : plan.volumes()) {
            draw.shell(volume.box());
        }
        for (Room room : plan.rooms()) {
            draw.clear(room.box());
        }
        for (Door door : plan.doors()) {
            draw.clear(door.box());
        }
        for (Opening opening : plan.openings()) {
            if (opening.kind().equals("window")) {
                draw.fill(opening.box(), "window", Blocks.IRON_BARS);
            } else {
                draw.clear(opening.box());
            }
        }
        for (Stairs stairs : plan.stairs()) {
            draw.stairs(stairs);
        }
        for (Marker marker : plan.markers()) {
            draw.marker(marker);
        }
    }

    private record Draw(Prepared place, Canvas canvas) {
        void shell(Box box) {
            Pos from = box.from();
            int lastX = from.x() + box.width() - 1;
            int lastZ = from.z() + box.length() - 1;
            int roof = from.y() + box.height() - 1;
            double damage = place.saved().history().damage();
            for (int x = first(from.x()); x <= Math.min(lastX, canvas.maxX()); x++) {
                for (int z = Math.max(from.z(), canvas.minZ());
                        z <= Math.min(lastZ, canvas.maxZ());
                        z++) {
                    boolean sideX = x == from.x() || x == lastX;
                    boolean sideZ = z == from.z() || z == lastZ;
                    for (int y = from.y(); y <= roof; y++) {
                        String role = null;
                        if (y == from.y()) {
                            role = "floor";
                        } else if (y == roof) {
                            role = "roof";
                        } else if (sideX && sideZ) {
                            role = "trim";
                        } else if (sideX || sideZ) {
                            role = y == from.y() + 1 ? "base" : "wall";
                        }
                        boolean broken = y > from.y() + 2 && share(x, y, z, 1) < damage * 0.5;
                        block(x, y, z, role == null || broken ? null : role, Blocks.STONE_BRICKS);
                    }
                    if ((sideX || sideZ) && share(x, roof + 1, z, 1) >= damage) {
                        block(x, roof + 1, z, "rail", Blocks.COBBLESTONE_WALL);
                    }
                }
            }
        }

        private int first(int x) {
            return Math.max(x, canvas.minX());
        }

        void clear(Box box) {
            fill(box, null, Blocks.AIR);
        }

        void fill(Box box, String role, net.minecraft.world.level.block.Block fallback) {
            Pos from = box.from();
            for (int x = first(from.x());
                    x <= Math.min(from.x() + box.width() - 1, canvas.maxX());
                    x++) {
                for (int z = Math.max(from.z(), canvas.minZ());
                        z <= Math.min(from.z() + box.length() - 1, canvas.maxZ());
                        z++) {
                    for (int y = from.y(); y < from.y() + box.height(); y++) {
                        block(x, y, z, role, fallback);
                    }
                }
            }
        }

        /** A straight flight, one block up for each step away from the side it is entered from. */
        void stairs(Stairs stairs) {
            Box box = stairs.box();
            Direction up = direction(stairs.facing()).getOpposite();
            boolean alongX = up.getAxis() == Direction.Axis.X;
            int steps = Math.min(alongX ? box.width() : box.length(), box.height());
            for (int i = 0; i < steps; i++) {
                int x = box.from().x();
                int z = box.from().z();
                if (alongX) {
                    x += up.getStepX() > 0 ? i : box.width() - 1 - i;
                } else {
                    z += up.getStepZ() > 0 ? i : box.length() - 1 - i;
                }
                int y = box.from().y() + i;
                BlockState state = state(x, y, z, "stair", Blocks.STONE_BRICK_STAIRS);
                if (state.getBlock() instanceof StairBlock) {
                    state = state.setValue(StairBlock.FACING, up);
                }
                canvas.set(x, y, z, state);
                canvas.set(x, y + 1, z, AIR);
                canvas.set(x, y + 2, z, AIR);
            }
        }

        void marker(Marker marker) {
            Pos pos = marker.pos();
            Direction facing = direction(marker.facing());
            switch (marker.kind()) {
                case LOOT -> canvas.chest(pos.x(), pos.y(), pos.z(), facing, marker.id());
                case MOB, BOSS -> canvas.mob(pos.x(), pos.y(), pos.z(), facing, marker.id());
                case FURNITURE -> furniture(marker.id(), pos);
            }
        }

        private void furniture(String id, Pos pos) {
            switch (id) {
                case TestBuildingStep.FENCE ->
                        block(pos.x(), pos.y(), pos.z(), "fence", Blocks.OAK_FENCE);
                case TestBuildingStep.WATER ->
                        canvas.set(pos.x(), pos.y(), pos.z(), Blocks.WATER.defaultBlockState());
                case TestBuildingStep.LIGHT -> {
                    if (share(pos.x(), pos.y(), pos.z(), 2) < place.saved().history().light()) {
                        block(pos.x(), pos.y(), pos.z(), "light", Blocks.LANTERN);
                    }
                }
                default -> {} // hand-built pieces come later
            }
        }

        /** Air for no role. */
        private void block(
                int x, int y, int z, String role, net.minecraft.world.level.block.Block fallback) {
            canvas.set(x, y, z, role == null ? AIR : state(x, y, z, role, fallback));
        }

        private BlockState state(
                int x, int y, int z, String role, net.minecraft.world.level.block.Block fallback) {
            List<Prepared.Choice> choices = place.blocks().get(role);
            if (choices == null) {
                return fallback.defaultBlockState();
            }
            int total = 0;
            for (Prepared.Choice choice : choices) {
                total += choice.weight();
            }
            double left = share(x, y, z, 0) * total;
            for (Prepared.Choice choice : choices) {
                left -= choice.weight();
                if (left < 0) {
                    return choice.state();
                }
            }
            return choices.get(choices.size() - 1).state();
        }

        /** A number from 0 to 1 that belongs to this spot of this place. */
        private double share(int x, int y, int z, int use) {
            long value = place.saved().plan().seed() + use;
            for (int part : new int[] {x, y, z}) {
                value = (value ^ part) * 0xBF58476D1CE4E5B9L;
                value ^= value >>> 31;
            }
            return (value >>> 11) * 0x1.0p-53;
        }

        private static Direction direction(Facing facing) {
            return switch (facing) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
            };
        }
    }
}
