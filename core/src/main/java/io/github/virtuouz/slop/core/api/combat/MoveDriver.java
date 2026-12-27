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

    /** What the creature's mod decides while the move runs. */
    public interface Doer {
        boolean mayHit(Entity target);

        /** Does the damage. Returns whether it hurt. Comes once for each blow and victim. */
        boolean strike(Strike strike);

        /** Whether the move goes on. Asked every tick. */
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

        /** Called once at the end. */
        default void over(boolean finished) {}
    }

    /** For the combat engine. */
    public interface Engine {
        boolean start(Mob mob, ResourceLocation move, double speed, Doer doer);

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
        Engine asked = engine;
        return asked != null && asked.start(mob, move, speed, doer);
    }

    public static boolean busy(Mob mob) {
        Engine asked = engine;
        return asked != null && asked.busy(mob);
    }

    /** Stops it at once. Nothing is struck any more. */
    public static void stop(Mob mob) {
        Engine asked = engine;
        if (asked != null) {
            asked.stop(mob);
        }
    }
}
