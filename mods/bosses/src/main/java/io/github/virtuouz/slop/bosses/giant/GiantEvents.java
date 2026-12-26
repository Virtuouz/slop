package io.github.virtuouz.slop.bosses.giant;

import io.github.virtuouz.slop.bosses.entity.Boss;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Her fist, for what has to happen with it: the side of the island that breaks off under it hangs
 * in here, without either having to know the other.
 */
public final class GiantEvents {
    /** She has begun to raise her arm. */
    public static final Event<Fist> RAISED = event();

    /** Her fist has come down. */
    public static final Event<Fist> STRUCK = event();

    private GiantEvents() {}

    /**
     * A blow of her fist.
     *
     * @param east whether it is for the eastern side of the island, or else the western one
     * @param at the middle of the fist where it comes down, at the ground
     * @param ticks until it comes down, 0 once it has
     */
    public record Blow(Boss boss, boolean east, Vec3 at, int ticks) {}

    /** Hears of a blow. */
    @FunctionalInterface
    public interface Fist {
        void on(ServerLevel level, Blow blow);
    }

    private static Event<Fist> event() {
        return EventFactory.createArrayBacked(
                Fist.class,
                all ->
                        (level, blow) -> {
                            for (Fist one : all) {
                                one.on(level, blow);
                            }
                        });
    }
}
