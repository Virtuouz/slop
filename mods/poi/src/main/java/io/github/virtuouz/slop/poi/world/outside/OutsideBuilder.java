package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.site.Relief;
import io.github.virtuouz.slop.poi.world.Builder;
import io.github.virtuouz.slop.poi.world.Canvas;
import io.github.virtuouz.slop.poi.world.Prepared;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Draws the inside with another builder and then the outside around it: what the place stands on
 * and the way to its door for every style, and walls, windows and roofs for a style that says how
 * they look.
 */
public final class OutsideBuilder implements Builder {
    private final Builder inside;

    public OutsideBuilder(Builder inside) {
        this.inside = inside;
    }

    /**
     * The blocks of the world that a player walks through on the way in: the doorway, two blocks
     * before it and the path, three high.
     */
    public static List<BlockPos> walked(SavedPlace saved) {
        List<BlockPos> cells = new ArrayList<>();
        Way way = Way.of(saved.plan());
        if (way == null) {
            return cells;
        }
        BlockPos origin = saved.origin();
        int half = Math.max(1, way.width() / 2);
        for (int away = 0; away <= 2; away++) {
            column(cells, origin, way, away, half, way.y(), way.y() + 2);
        }
        Setting setting = saved.setting().orElse(null);
        if (setting == null || setting.path().isEmpty()) {
            return cells;
        }
        int before = way.y();
        int length = setting.path().size();
        for (int i = 0; i < length; i++) {
            int feet = setting.path().get(i);
            column(
                    cells,
                    origin,
                    way,
                    i + 1,
                    1,
                    Math.min(before, feet),
                    Math.max(before, feet) + 2);
            before = feet;
        }
        if (!setting.lined().contains(length - 1)) {
            for (int k = 1; k <= Ground.TAIL; k++) {
                column(cells, origin, way, length + k, 1, before - k + 1, before - k + 3);
            }
        }
        return cells;
    }

    private static void column(
            List<BlockPos> cells, BlockPos origin, Way way, int away, int half, int low, int high) {
        for (int side = -half; side <= half; side++) {
            for (int y = low; y <= high; y++) {
                cells.add(origin.offset(way.x(away, side), y, way.z(away, side)));
            }
        }
    }

    /**
     * The boxes of the world that the path and the way down of a measured place are drawn in, for
     * whoever builds it chunk by chunk and clears the ground first.
     */
    public static List<BoundingBox> reach(SavedPlace saved) {
        List<BoundingBox> boxes = new ArrayList<>();
        Way way = Way.of(saved.plan());
        Setting setting = saved.setting().orElse(null);
        if (way == null || setting == null) {
            return boxes;
        }
        BlockPos origin = saved.origin();
        if (setting.relief().isPresent() && saved.plan().grounds().isPresent()) {
            Relief relief = setting.relief().get();
            Box area = saved.plan().grounds().get().area();
            int out = Shaping.reach(relief);
            boxes.add(
                    BoundingBox.fromCorners(
                            origin.offset(-out, area.from().y() - 8, -out),
                            origin.offset(
                                    area.width() - 1 + out,
                                    area.from().y() + area.height() + relief.headroom(),
                                    area.length() - 1 + out)));
        }
        if (!setting.path().isEmpty()) {
            int low = way.y();
            int high = way.y();
            for (int feet : setting.path()) {
                low = Math.min(low, feet);
                high = Math.max(high, feet);
            }
            int end = setting.path().size() + Ground.TAIL;
            boxes.add(
                    BoundingBox.fromCorners(
                            origin.offset(way.x(1, -2), low - Ground.TAIL - 1, way.z(1, -2)),
                            origin.offset(way.x(end, 2), high + 4, way.z(end, 2))));
        }
        Surroundings beside = setting.around();
        Stream.of(beside.road(), beside.fence())
                .flatMap(Optional::stream)
                .forEach(box -> boxes.add(box(origin, box, 8)));
        beside.stands().forEach(stand -> boxes.add(box(origin, stand.box(), 4)));
        setting.up()
                .ifPresent(up -> {
                    // The shaft, and the way out of its head on any side.
                    int x = way.x(Ground.SHAFT_AT, 0);
                    int z = way.z(Ground.SHAFT_AT, 0);
                    int around = 4 + Ground.TAIL;
                    boxes.add(
                            BoundingBox.fromCorners(
                                    origin.offset(x - around, way.y() - 1, z - around),
                                    origin.offset(x + around, up + 6, z + around)));
                });
        Pos hatch = Ground.hatch(saved.plan()).orElse(null);
        if (hatch != null && setting.out().isPresent()) {
            boxes.add(
                    BoundingBox.fromCorners(
                            origin.offset(hatch.x() - 2, hatch.y(), hatch.z() - 2),
                            origin.offset(hatch.x() + 2, setting.out().get() + 2, hatch.z() + 2)));
        }
        return boxes;
    }

    private static BoundingBox box(BlockPos origin, Box box, int higher) {
        Pos from = box.from();
        return BoundingBox.fromCorners(
                origin.offset(from.x(), from.y() - 4, from.z()),
                origin.offset(
                        from.x() + box.width() - 1,
                        from.y() + box.height() + higher,
                        from.z() + box.length() - 1));
    }

    @Override
    public void build(Prepared place, Canvas canvas) {
        Style style = place.saved().style();
        boolean measured = place.saved().setting().isPresent();
        Job job =
                new Job(
                        place.saved().plan(),
                        place.saved().setting().orElse(Setting.NONE),
                        style.outside().orElse(null),
                        new Palette(place),
                        new Pen(canvas, place.saved().plan()),
                        Way.of(place.saved().plan()));
        Optional<Grounds> grounds = job.plan().grounds();
        Optional<Relief> relief = job.setting().relief();
        if (grounds.isPresent() && relief.isPresent()) {
            Shaping.draw(grounds.get(), relief.get(), canvas, job.plan().seed());
        } else if (measured) {
            Ground.clearing(job);
        }
        grounds.ifPresent(all -> Yard.ground(job, all));
        inside.build(place, canvas);
        if (measured && relief.isEmpty()) {
            Ground.foundation(job);
        }
        grounds.ifPresent(all -> Yard.battlements(job, all));
        if (job.look() != null && !job.volumes().isEmpty()) {
            String feature = Features.choose(job);
            Roofs roofs =
                    new Roofs(job, style, feature.equals(Features.LEANING_SPIRE) ? feature : null);
            Openings openings = new Openings(job, roofs, style);
            Walls.draw(job);
            Walls.depth(job, roofs);
            Walls.storeys(job, roofs);
            openings.windows();
            roofs.draw();
            openings.balcony();
            openings.chimneys();
            Features.draw(job, feature, openings);
            Ground.sod(job);
            Ground.path(job);
            Outskirts.draw(job);
            // After the path, which would cut the frame away again.
            openings.entrance();
        } else {
            Ground.path(job);
        }
        if (job.setting().up().isPresent()) {
            Outskirts.draw(job);
        }
        Ground.wayDown(job);
        Ground.wayOut(job);
        place.changes()
                .forEach((pos, state) -> canvas.set(pos.getX(), pos.getY(), pos.getZ(), state));
    }
}
