package io.github.virtuouz.slop.bosses.beam;

import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whether a body is in a capsule of a beam: it touches it and isn't sheltered. */
public final class BeamHits {
    private BeamHits() {}

    public static boolean hits(
            LevelReader level, BeamDefinition definition, BeamShape.Capsule capsule, AABB body) {
        return BeamMath.toBox(capsule.from(), capsule.to(), body) <= capsule.radius()
                && !sheltered(level, definition, capsule.from(), body);
    }

    static boolean sheltered(LevelReader level, BeamDefinition definition, Vec3 start, AABB body) {
        Vec3 middle = body.getCenter();
        return BeamCover.shelters(
                level,
                definition.effect().cover(),
                start,
                middle.x,
                body.minY,
                body.getYsize(),
                middle.z);
    }
}
