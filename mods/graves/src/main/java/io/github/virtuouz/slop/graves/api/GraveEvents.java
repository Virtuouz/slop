package io.github.virtuouz.slop.graves.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.MinecraftServer;

/** What happens to graves. Everything here is told after it is safely in the world's save. */
public final class GraveEvents {
    public enum Ending {
        /** Everything was taken out, also of a saved one. */
        EMPTIED,
        /** What was left lies in the world. */
        POPPED,
        /** It left the world, but keeps what is in it. */
        SAVED
    }

    @FunctionalInterface
    public interface Begun {
        void begun(MinecraftServer server, Grave grave);
    }

    @FunctionalInterface
    public interface Ended {
        /**
         * @param grave as it was just before
         */
        void ended(MinecraftServer server, Grave grave, Ending how);
    }

    @FunctionalInterface
    public interface TimeUp {
        /**
         * A grave's time is up, whether its area is loaded or not. It is asked once.
         *
         * @return whether the grave is saved instead of popping
         */
        boolean save(MinecraftServer server, Grave grave);
    }

    public static final Event<Begun> BEGUN =
            EventFactory.createArrayBacked(
                    Begun.class,
                    all ->
                            (server, grave) -> {
                                for (Begun one : all) {
                                    one.begun(server, grave);
                                }
                            });

    public static final Event<Ended> ENDED =
            EventFactory.createArrayBacked(
                    Ended.class,
                    all ->
                            (server, grave, how) -> {
                                for (Ended one : all) {
                                    one.ended(server, grave, how);
                                }
                            });

    /** The first that wants to save it decides. */
    public static final Event<TimeUp> TIME_UP =
            EventFactory.createArrayBacked(
                    TimeUp.class,
                    all ->
                            (server, grave) -> {
                                for (TimeUp one : all) {
                                    if (one.save(server, grave)) {
                                        return true;
                                    }
                                }
                                return false;
                            });

    private GraveEvents() {}
}
