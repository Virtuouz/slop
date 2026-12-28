package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a player's game knows about the {@link MoveDriver} move of anybody it sees, to draw a thrown
 * weapon, its trail and its warning where the server has them. Only for looks, and only on the main
 * thread of a player's game. Without a combat engine nobody does anything.
 */
public final class MoveView {
    @Nullable private static volatile Engine engine;

    private MoveView() {}

    /** A blow of the running node. Its blade can hurt between the two times. */
    public record Blow(String id, double from, double until) {}

    /**
     * The throw of the running node.
     *
     * @param track the name of the weapon's path
     * @param lock from when on the path stays where it is, so that all of it can be shown. Empty if
     *     it goes with the body
     * @param leave when the weapon leaves the hand
     * @param back when it is in the hand again
     */
    public record Throw(String track, OptionalDouble lock, double leave, double back) {}

    /**
     * A move as it is drawn. It goes on by itself, so ask for it anew in each frame. All times are
     * in ticks on one clock, with fractions.
     */
    public interface Shown {
        ResourceLocation move();

        /** Counts up with every press that led to something. A landing goes on in the same one. */
        int action();

        String node();

        /** The moment that is drawn. */
        double now(float partialTick);

        /** The node's own tick at a moment, as its file counts. */
        double tick(double time);

        /**
         * How far the body has got out of its last move into the one of that moment, from 0 to 1.
         * Until then the picture is somewhere between the two. See {@link MoveDriver.Entry}.
         */
        double passage(double time);

        /** The blows of the node, also those that are over. */
        List<Blow> blows();

        Optional<Throw> thrown();

        /**
         * Where a point fixed to a track is in the world. The past reaches back about half a
         * second, also into the node before. In the future the body is taken to stay where it is,
         * so only a locked throw is sure.
         *
         * @param track such as {@code main}, {@code off} or a thrown weapon's
         * @param fixed from the grip, in blocks, with z along the blade
         * @return null if there was no such track, or if the past doesn't reach that far
         */
        @Nullable
        Vec3 at(String track, Vec3 fixed, double time);
    }

    /** For the combat engine. */
    public interface Engine {
        Optional<Shown> of(Entity entity);
    }

    public static void provide(Engine combat) {
        engine = combat;
    }

    /** What an entity does now, or empty. */
    public static Optional<Shown> of(Entity entity) {
        Engine asked = engine;
        return asked == null ? Optional.empty() : asked.of(entity);
    }
}
