package io.github.virtuouz.slop.bosses.follower;

import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;

/**
 * What one kind of follower is, apart from the numbers in the config. Its line is in {@link
 * FollowerKinds}. Sizes are in blocks at scale 1; it is scaled as its boss is.
 *
 * @param name of the entity {@code slop_bosses:<name>}
 * @param boss the name of the boss it follows
 * @param fallTicks how long its {@code death} takes to show
 * @param riseTicks how long it rises and can't be hurt, with {@code revive} from its remains (or
 *     {@code spawn} if the model has none) and with {@code spawn} when it was away
 * @param near it walks back to its boss from farther than this
 * @param looks its models by name, as a boss's; {@code ""} is the one it starts with
 * @param speed its walking speed, as the game's attribute
 * @param places where it is put beside its boss, one for each of its number, as right, up and ahead
 *     of the boss
 * @param fixed it never leaves that place: it turns with its boss and goes along wherever it goes,
 *     also as remains
 * @param bar players see its health over its head
 * @param firstLifeOnly a later life of its boss is without it, whatever the file of the lives says
 * @param numbers its part of the config
 * @param behavior a new one for each follower in the world
 */
public record FollowerKind(
        String name,
        String boss,
        float width,
        float height,
        float eyeHeight,
        boolean fireImmune,
        Defeat defeat,
        int fallTicks,
        int riseTicks,
        double near,
        double speed,
        Map<String, Look> looks,
        List<Vec3> places,
        boolean fixed,
        boolean bar,
        boolean firstLifeOnly,
        Function<FollowerConfig, FollowerSettings> numbers,
        Supplier<FollowerBehavior> behavior) {

    /** What becomes of one that is defeated. */
    public enum Defeat {
        /** Its remains stay on the ground until the boss revives it. */
        DEAD,
        /** It is gone for a while, and comes back by itself. */
        AWAY
    }
}
