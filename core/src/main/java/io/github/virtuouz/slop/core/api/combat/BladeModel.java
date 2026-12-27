package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.Optional;

/** A held item model that tells a pose where its grip, tip and curved back really are. */
public interface BladeModel {
    /** Distances in widths of the item picture. The grip is relative to its center, y up. */
    record Outline(float gripX, float gripY, float length, List<Point> back) {}

    /** From the grip toward the tip, and across toward the blunt side. */
    record Point(float along, float across) {}

    Optional<Outline> outline();
}
