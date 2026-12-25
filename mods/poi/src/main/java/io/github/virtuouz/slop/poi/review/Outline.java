package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** The box of the world that everything a plan names lies in, with the walls around it. */
final class Outline {
    private Outline() {}

    static BoundingBox of(SavedPlace place) {
        Plan plan = place.plan();
        List<Box> boxes = new ArrayList<>();
        plan.volumes().forEach(volume -> boxes.add(volume.box()));
        plan.rooms().forEach(room -> boxes.add(room.box()));
        plan.doors().forEach(door -> boxes.addAll(door.passage()));
        plan.stairs().forEach(stairs -> boxes.add(stairs.box()));
        BoundingBox all = new BoundingBox(place.origin());
        for (Box box : boxes) {
            BlockPos from = place.origin().offset(box.from().x(), box.from().y(), box.from().z());
            BlockPos to = from.offset(box.width() - 1, box.height() - 1, box.length() - 1);
            all =
                    new BoundingBox(
                            Math.min(all.minX(), from.getX()),
                            Math.min(all.minY(), from.getY()),
                            Math.min(all.minZ(), from.getZ()),
                            Math.max(all.maxX(), to.getX()),
                            Math.max(all.maxY(), to.getY()),
                            Math.max(all.maxZ(), to.getZ()));
        }
        return all.inflatedBy(1);
    }
}
