package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.world.Builder;
import io.github.virtuouz.slop.poi.world.Canvas;
import io.github.virtuouz.slop.poi.world.Prepared;

/**
 * Draws the inside with another builder and then the outside around it: what the place stands on and
 * the way to its door for every style, and walls, windows and roofs for a style that says how they
 * look.
 */
public final class OutsideBuilder implements Builder {
    private final Builder inside;

    public OutsideBuilder(Builder inside) {
        this.inside = inside;
    }

    @Override
    public void build(Prepared place, Canvas canvas) {
        inside.build(place, canvas);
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
        if (measured) {
            Ground.foundation(job);
        }
        if (job.look() != null && !job.volumes().isEmpty()) {
            String feature = Features.choose(job);
            Roofs roofs =
                    new Roofs(
                            job,
                            style,
                            feature.equals(Features.LEANING_SPIRE) ? feature : null);
            Openings openings = new Openings(job, roofs, style);
            Walls.draw(job);
            Walls.depth(job, roofs);
            openings.windows();
            roofs.draw();
            openings.balcony();
            openings.chimneys();
            Features.draw(job, feature);
            Ground.path(job);
            // After the path, which would cut the frame away again.
            openings.entrance();
        } else {
            Ground.path(job);
        }
        Ground.wayDown(job);
    }
}
