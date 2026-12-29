package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Which fights against bosses are going on, whoever's bosses they are. For what must not help
 * somebody out of one or into one. The mod that has the boss tells of its fights here; the core
 * itself tells of the dragon and the wither. Only on the server thread.
 */
public final class BossFights {
    /**
     * A fight that is going on now.
     *
     * @param at its middle, such as where the boss stands
     * @param range how far from there it reaches, in blocks
     * @param fighters those in it who are there
     */
    public record Running(Vec3 at, double range, Collection<ServerPlayer> fighters) {}

    /** Tells of every fight in a level. Asked several times a second, so it has to be quick. */
    @FunctionalInterface
    public interface Source {
        void tell(ServerLevel level, Consumer<Running> fights);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    private BossFights() {}

    /** Call once, while the mod starts. */
    public static void from(Source source) {
        SOURCES.add(source);
    }

    /** Whether this player is in one. */
    public static boolean includes(ServerPlayer player) {
        return any(player.serverLevel(), fight -> fight.fighters().contains(player));
    }

    /** Whether one is going on around this place. Bosses that aren't loaded fight nobody. */
    public static boolean reaches(ServerLevel level, Vec3 place) {
        return any(
                level, fight -> fight.at().distanceToSqr(place) <= fight.range() * fight.range());
    }

    private static boolean any(ServerLevel level, Predicate<Running> wanted) {
        boolean[] found = {false};
        for (Source source : SOURCES) {
            Guard.run(source, () -> source.tell(level, fight -> found[0] |= wanted.test(fight)));
            if (found[0]) {
                return true;
            }
        }
        return false;
    }
}
