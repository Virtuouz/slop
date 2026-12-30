package io.github.virtuouz.slop.combat.impl.move;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the sweep has to know of the world. Tests give it one without a world. */
public interface Field {
    /** Parts of one body count together in a trial. */
    default int owner(int id) {
        return id;
    }

    /** Who may be struck this tick and is anywhere near the box. */
    List<Target> near(AABB box);

    /** Whether no solid block is between two places. */
    boolean clear(Vec3 from, Vec3 to);

    /** How high above the feet the eyes are. */
    double eyes();
}
