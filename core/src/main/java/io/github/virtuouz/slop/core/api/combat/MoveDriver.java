package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Lets a boss or a creature do a move of the combat engine, from a file in {@code
 * data/<pack>/slop_combat/graph}. The engine does the timing, the steps and the blades, and says
 * whom they met; damage stays with the creature's own mod. Without an engine nothing starts, and
 * the creature does its own attack instead. Only on the server's thread. {@link MoveView} is for
 * the picture.
 */
public final class MoveDriver {
    @Nullable private static volatile Engine engine;

    private MoveDriver() {}

    /**
     * A blade met somebody.
     *
     * @param blow the blow's name in the file
     * @param damage the blow's factor on the creature's damage
     * @param stagger the blow's points
     * @param place where, in the world
     */
    public record Strike(Entity victim, String blow, double damage, double stagger, Vec3 place) {}

    /**
     * How a creature gets from what it did into a move, so that both run into each other: it turns
     * and takes one short step while the move already winds up. Its blows go the new way from the
     * start, only the picture turns.
     *
     * @param turn by how many degrees it faces elsewhere than now, clockwise from above as the game
     *     counts. More than half a turn is fine: it turns that way round
     * @param approach how many blocks it steps the new way, or back if below 0
     * @param ticks how long that takes. The move doesn't begin if one of its blows comes sooner
     */
    public record Entry(double turn, double approach, double ticks) {
        public static final Entry NONE = new Entry(0, 0, 0);

        public Entry {
            if (!Double.isFinite(turn + approach + ticks)
                    || ticks < 0
                    || approach != 0 && ticks < 1) {
                throw new IllegalArgumentException(
                        "Can't turn " + turn + " and step " + approach + " in " + ticks);
            }
        }

        /** How much of the way is done after so many ticks, from 0 to 1. */
        public double share(double since) {
            double part = ticks == 0 ? 1 : Math.clamp(since / ticks, 0.0, 1.0);
            return part * part * (3 - 2 * part);
        }
    }

    /** What the creature's mod decides while the move runs. */
    public interface Doer {
        boolean mayHit(Entity target);

        /**
         * Does the damage. Returns whether it hurt. Comes once for each blow and victim. For a
         * player with a slow line it comes up to 4 ticks after the blow, then maybe also after
         * {@link #over} if the move finished.
         */
        boolean strike(Strike strike);

        /** Whether the move goes on. Asked every tick, and before each blow that comes late. */
        default boolean goesOn() {
            return true;
        }

        /** A node of the move begins, also the first one. For sounds and the like, as the next. */
        default void begins(String node) {}

        /** From now on the blade of a blow can hurt, whether or not it will meet anybody. */
        default void strikes(String blow) {}

        /** A thrown weapon leaves the hand. */
        default void leaves(String track) {}

        /** It is in the hand again. Doesn't come if the move breaks off before. */
        default void returns(String track) {}

        /**
         * Called once at the end. If it finished, a move that is started right here begins at the
         * very moment at which this one ended, without a gap.
         */
        default void over(boolean finished) {}
    }

    /** For the combat engine. */
    public interface Engine {
        boolean start(Mob mob, ResourceLocation move, double speed, Entry entry, Doer doer);

        boolean busy(Mob mob);

        void stop(Mob mob);
    }

    public static void provide(Engine combat) {
        engine = combat;
    }

    /**
     * Starts a move.
     *
     * @param speed swings a second, for moves whose length depends on it
     * @return false without an engine, without such a move, or while the creature is in another
     *     one: then do the attack without it
     */
    public static boolean start(Mob mob, ResourceLocation move, double speed, Doer doer) {
        return start(mob, move, speed, Entry.NONE, doer);
    }

    /**
     * The same, out of what the creature did before.
     *
     * @return false too if a blow comes before it has turned and stepped
     */
    public static boolean start(
            Mob mob, ResourceLocation move, double speed, Entry entry, Doer doer) {
        Engine asked = engine;
        return asked != null && asked.start(mob, move, speed, entry, doer);
    }

    public static boolean busy(Mob mob) {
        Engine asked = engine;
        return asked != null && asked.busy(mob);
    }

    /**
     * Stops it at once. Nothing is struck any more, not even by a blow of a finished move that
     * still waits for a player's slow line.
     */
    public static void stop(Mob mob) {
        Engine asked = engine;
        if (asked != null) {
            asked.stop(mob);
        }
    }
}
