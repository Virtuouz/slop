package io.github.virtuouz.slop.core.api.memory;

import io.github.virtuouz.slop.core.impl.FactRules;
import io.github.virtuouz.slop.core.impl.Guard;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * Where mods tell each other what happened. Data files in {@code data/<namespace>/slop_fact} say
 * which signal is remembered as which {@linkplain Facts fact}.
 */
public final class Signals {
    /**
     * A boss died. Values: {@code source}, the mod that sends it, and {@code boss}, the ID of its
     * entity type. A mod may add its own.
     */
    public static final ResourceLocation BOSS_DIED =
            ResourceLocation.fromNamespaceAndPath("slop_core", "boss_died");

    /** Fired for every signal, after its facts are recorded. */
    public static final Event<Listener> SENT =
            EventFactory.createArrayBacked(
                    Listener.class,
                    listeners ->
                            (server, signal) -> {
                                for (Listener listener : listeners) {
                                    Guard.run(listener, () -> listener.onSignal(server, signal));
                                }
                            });

    private Signals() {}

    /** Records the facts the data names for it and tells the listeners. On the server thread. */
    public static void send(MinecraftServer server, Signal signal) {
        FactRules.record(server, signal);
        SENT.invoker().onSignal(server, signal);
    }

    @FunctionalInterface
    public interface Listener {
        void onSignal(MinecraftServer server, Signal signal);
    }
}
