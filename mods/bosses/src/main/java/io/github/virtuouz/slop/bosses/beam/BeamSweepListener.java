package io.github.virtuouz.slop.bosses.beam;

import java.util.List;
import net.minecraft.server.level.ServerLevel;

/** Told where a column is, each tick it stands, for what happens to the ground under it. */
@FunctionalInterface
public interface BeamSweepListener {
    void swept(ServerLevel level, BeamHandle beam, List<BeamShape.Capsule> capsules);
}
