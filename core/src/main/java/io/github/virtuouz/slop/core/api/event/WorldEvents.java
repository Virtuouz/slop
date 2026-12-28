package io.github.virtuouz.slop.core.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Which world events run, for mods that react to one without knowing the engine. Without an engine
 * nothing ever runs. Server thread only.
 */
public final class WorldEvents {
    /** The night at the full moon, from the warning at dusk to its end. */
    public static final ResourceLocation BLOOD_MOON =
            ResourceLocation.fromNamespaceAndPath("slop_events", "blood_moon");

    /** The engine's side: whether it runs in this level, and around this place if there is one. */
    public interface Engine {
        boolean running(ServerLevel level, ResourceLocation event, @Nullable BlockPos pos);
    }

    /**
     * The radius is the one {@link #runningAt} goes by. For an event over a whole dimension, such
     * as the blood moon, it is larger than any world.
     */
    public interface Change {
        void changed(ServerLevel level, ResourceLocation event, BlockPos center, int radius);
    }

    /** Just started. Not told again after a restart in the middle: ask {@link #running} then. */
    public static final Event<Change> STARTED = event();

    /** Over, however it ended. A server that stops doesn't end an event. */
    public static final Event<Change> ENDED = event();

    private static Engine engine = (level, event, pos) -> false;

    private WorldEvents() {}

    private static Event<Change> event() {
        return EventFactory.createArrayBacked(
                Change.class,
                listeners ->
                        (level, event, center, radius) -> {
                            for (var listener : listeners)
                                listener.changed(level, event, center, radius);
                        });
    }

    public static void offer(Engine provider) {
        engine = provider;
    }

    /** Anywhere in this dimension. */
    public static boolean running(ServerLevel level, ResourceLocation event) {
        return engine.running(level, event, null);
    }

    /**
     * Only where its sky shows. For the blood moon that is the whole Overworld, though its
     * creatures come to one home only.
     */
    public static boolean runningAt(ServerLevel level, ResourceLocation event, BlockPos pos) {
        return engine.running(level, event, pos);
    }
}
