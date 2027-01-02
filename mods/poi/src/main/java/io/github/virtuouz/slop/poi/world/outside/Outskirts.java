package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Around;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.world.Canvas;
import io.github.virtuouz.slop.poi.world.Furnishing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Draws the road, the fence and the things around a house, see {@link Surroundings}. */
final class Outskirts {
    /** How high trees are cut away above what is built, so that no crown is left without a stem. */
    private static final int TREES = 9;

    private Outskirts() {}

    static void draw(Job job) {
        Surroundings all = job.setting().around();
        Around look = job.look() == null ? null : job.look().around().orElse(null);
        if (look == null || job.way() == null) {
            return;
        }
        all.road().ifPresent(road -> look.road().ifPresent(as -> road(job, road, as)));
        all.fence().ifPresent(line -> look.fence().ifPresent(as -> fence(job, all, line, as)));
        all.stands().forEach(stand -> stand(job, stand));
    }

    /** The way in, or for a place below the ground the way out of the head of its stair. */
    private static Way door(Job job) {
        return job.setting().up().map(up -> Ground.exit(job.way(), up)).orElse(job.way());
    }

    /** The first free y over the land at a column of the chunk, as it is now. */
    private static int surface(Job job, int x, int z) {
        int known = job.pen().canvas().surface(x, z);
        return known == Canvas.UNKNOWN ? job.setting().groundAt(x, z) : known;
    }

    private static boolean wet(Job job, int x, int z) {
        return job.pen().canvas().wet(x, z);
    }

    private static boolean road(Job job, int x, int z) {
        return job.setting().around().road().filter(box -> Job.covers(box, x, z)).isPresent();
    }

    private static void road(Job job, Box road, Around.Road as) {
        boolean alongX = door(job).front().getAxis() == Direction.Axis.Z;
        int half = Math.max(1, (alongX ? road.width() : road.length()) / 2);
        for (int i = 0; i < road.width(); i++) {
            for (int j = 0; j < road.length(); j++) {
                int x = road.from().x() + i;
                int z = road.from().z() + j;
                if (!job.pen().reaches(x, z)) {
                    continue;
                }
                int off = Math.abs((alongX ? i : j) - half);
                int across = alongX ? j : i;
                int wide = alongX ? road.length() : road.width();
                boolean rim = across == 0 || across == wide - 1;
                // Less and less of it towards the ends, and the rims go first.
                double faded = Math.max(0, (off - half * 0.55) / (half * 0.45));
                double gone =
                        as.worn() * (rim ? 2 : 1) * (off < 4 ? 0 : 1) + faded * (rim ? 1 : 0.7);
                if (job.paint().share(x, 0, z, 71) < gone) {
                    continue;
                }
                int y = surface(job, x, z);
                clear(job, x, y, z, 4);
                BlockState state =
                        wet(job, x, z)
                                ? job.paint().state(x, y - 1, z, Palette.FLOOR)
                                : pick(as.blocks(), job.paint().share(x, 1, z, 72));
                job.pen().set(x, y - 1, z, state);
            }
        }
    }

    private static BlockState pick(List<Weighted> blocks, double share) {
        double left = share * blocks.stream().mapToInt(Weighted::weight).sum();
        for (Weighted block : blocks) {
            left -= block.weight();
            if (left < 0) {
                return Furnishing.read(block.id()).orElse(Blocks.COARSE_DIRT.defaultBlockState());
            }
        }
        return Blocks.COARSE_DIRT.defaultBlockState();
    }

    private static void fence(Job job, Surroundings all, Box line, Around.Fence as) {
        Way door = door(job);
        Direction front = door.front();
        for (String side : as.sides()) {
            Direction out =
                    switch (side) {
                        case "left" -> front.getClockWise();
                        case "right" -> front.getCounterClockWise();
                        case "back" -> front.getOpposite();
                        default -> front;
                    };
            Job.Face face = new Job.Face(line, out);
            for (int i = 0; i < face.length(); i++) {
                int x = face.x(i, 0);
                int z = face.z(i, 0);
                if (!job.pen().reaches(x, z)
                        || wet(job, x, z)
                        || road(job, x, z)
                        || all.stands().stream().anyMatch(s -> Job.covers(s.box(), x, z))) {
                    continue;
                }
                int beside = Integer.MAX_VALUE;
                if (out == front) {
                    beside =
                            Math.abs(
                                    (x - door.x()) * front.getClockWise().getStepX()
                                            + (z - door.z()) * front.getClockWise().getStepZ());
                    if (beside <= 1) {
                        continue;
                    }
                }
                boolean post =
                        !as.post().isEmpty()
                                && (beside == 2
                                        || i == 0
                                        || i == face.length() - 1
                                        || beside > 4 && i % as.every() == 0);
                if (!post && job.paint().share(x, 0, z, 73) < as.gaps()) {
                    continue;
                }
                int y = surface(job, x, z);
                List<String> column = post ? as.post() : as.column();
                clear(job, x, y, z, column.size());
                for (int up = 0; up < column.size(); up++) {
                    put(job, x, y + up, z, column.get(up));
                }
            }
        }
    }

    private static void stand(Job job, Surroundings.Stand stand) {
        Box box = stand.box();
        List<BlockState> states = new ArrayList<>();
        List<String[]> words = new ArrayList<>();
        for (String id : stand.states()) {
            String[] word = id.split("\\|");
            words.add(word);
            states.add(
                    Furnishing.read(word[0])
                            .map(state -> Furnishing.swap(job.paint().place(), state))
                            .orElse(null));
        }
        List<Integer> cells = stand.cells();
        // Every block hangs on the land below it, which changes only from column to column.
        for (int i = 0; i < box.width(); i++) {
            for (int j = 0; j < box.length(); j++) {
                int x = box.from().x() + i;
                int z = box.from().z() + j;
                if (!job.pen().reaches(x, z)) {
                    continue;
                }
                int y = stand.drape() ? surface(job, x, z) : box.from().y();
                if (stand.drape() && wet(job, x, z)) {
                    continue;
                }
                clear(job, x, y, z, stand.drape() ? 2 : box.height());
                for (int n = 0; n < cells.size(); n += 4) {
                    if (cells.get(n) != i || cells.get(n + 2) != j) {
                        continue;
                    }
                    int at = y + cells.get(n + 1);
                    String[] word = words.get(cells.get(n + 3));
                    BlockState state = states.get(cells.get(n + 3));
                    if (word.length == 3) {
                        somebody(job, x, at, z, word);
                    } else if (word.length == 2 && state != null) {
                        job.pen().canvas().container(x, at, z, state, word[1], false);
                    } else if (state != null) {
                        put(job, x, at, z, state);
                    }
                }
                if (!stand.drape()) {
                    // The land was shaped for it; this closes what is still open below.
                    for (int down = 1; down <= 4; down++) {
                        if (job.taken(x, y - down, z, null) || job.inside(x, y - down, z)) {
                            break;
                        }
                        job.pen().canvas().fill(x, y - down, z, Blocks.DIRT.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void somebody(Job job, int x, int y, int z, String[] word) {
        if (job.paint().place().saved().history().damaged()) {
            return;
        }
        Direction facing = Direction.byName(word[1]);
        Canvas.Duty duty =
                word[0].equals(Surroundings.CAPTIVE) ? Canvas.Duty.CAPTIVE : Canvas.Duty.POST;
        job.pen().canvas().person(x, y, z, facing, word[2], duty, false);
    }

    private static void put(Job job, int x, int y, int z, String id) {
        Furnishing.read(id)
                .ifPresent(state -> put(job, x, y, z, Furnishing.swap(job.paint().place(), state)));
    }

    /** What has gone out in the house has gone out here too. */
    private static void put(Job job, int x, int y, int z, BlockState state) {
        if (state.getLightEmission() > 0 && !job.paint().glows(x, y, z)) {
            if (!state.hasProperty(BlockStateProperties.LIT)) {
                return;
            }
            job.pen().set(x, y, z, state.setValue(BlockStateProperties.LIT, false));
            return;
        }
        job.pen().set(x, y, z, state);
    }

    private static void clear(Job job, int x, int y, int z, int high) {
        for (int up = 0; up < high + TREES; up++) {
            job.pen().cut(x, y + up, z);
        }
    }
}
