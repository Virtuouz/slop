package io.github.virtuouz.slop.bosses.giant;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import io.github.virtuouz.slop.bosses.shatter.JointBreak;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What her fists do to the End's island: its eastern and its western side go at the same moment.
 */
final class IslandBlow {
    // By side: the one under her right fist, in the east, and the one under her left.
    private static final List<ResourceLocation> SIDES =
            List.of(SlopBosses.id("end_east"), SlopBosses.id("end_west"));

    /** What breaks lasts this long after its warning even with nobody in a fight. */
    private static final int LASTS = 20 * 30;

    private IslandBlow() {}

    /** Whether a side has broken away and isn't back yet, so that nobody can be struck there. */
    static boolean isGone(ServerLevel level, int side) {
        return level.dimension() == Level.END && IslandBreaks.isMissing(level, SIDES.get(side));
    }

    /** Whether only the middle is left. */
    static boolean isNarrow(ServerLevel level) {
        return isGone(level, 0) && isGone(level, 1);
    }

    /**
     * Warns of both sides.
     *
     * @param east where her right fist comes down
     * @param west where her left one does
     * @throws JsonParseException if they can't both break now
     */
    static JointBreak begin(ServerLevel level, Vec3 east, Vec3 west) {
        if (level.dimension() != Level.END) {
            throw new JsonParseException("only the island of the End breaks");
        }
        // What players have built there comes back, too: nobody has cleared the island before.
        JointBreak sides =
                IslandBreaks.breakOff(level, Map.of(SIDES.get(0), east, SIDES.get(1), west), false);
        hold(level);
        return sides;
    }

    /** They stay broken while her fight goes on, and for a while without one. */
    static void hold(ServerLevel level) {
        IslandBreaks.keep(level, IslandBreaks.warningTicks(SIDES.getFirst()) + LASTS);
    }
}
