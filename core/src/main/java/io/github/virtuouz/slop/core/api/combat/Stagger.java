package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * Who has a stagger bar. A mod with such mobs registers them, anything that staggers calls {@link
 * #add}, and the combat engine keeps the bars.
 */
public final class Stagger {
    /** For the combat engine. Without a listener, added points go nowhere. */
    public static final Event<Added> ADDED =
            EventFactory.createArrayBacked(
                    Added.class,
                    listeners ->
                            (mob, player, points) -> {
                                for (Added listener : listeners) {
                                    Guard.run(
                                            listener, () -> listener.onAdded(mob, player, points));
                                }
                            });

    private static final Map<ResourceLocation, Function<Mob, StaggerTarget>> SOURCES =
            new LinkedHashMap<>();

    private Stagger() {}

    /**
     * @param source gives the mob's bar, or null for mobs it knows nothing about. Registering an ID
     *     again replaces it.
     */
    public static void register(ResourceLocation id, Function<Mob, StaggerTarget> source) {
        SOURCES.put(id, source);
    }

    /** Fills the mob's bar. Does nothing without a combat engine. */
    public static void add(Mob mob, ServerPlayer player, double points) {
        ADDED.invoker().onAdded(mob, player, points);
    }

    /**
     * The mob's bar, from the first source that knows it, for the combat engine. Errors in it are
     * caught and logged, and a failed capacity is 0.
     */
    public static Optional<StaggerTarget> target(Mob mob) {
        for (Function<Mob, StaggerTarget> source : SOURCES.values()) {
            StaggerTarget target = Guard.get(source, () -> source.apply(mob), null);
            if (target != null) {
                return Optional.of(guarded(source, target));
            }
        }
        return Optional.empty();
    }

    /** Errors count against the source, since a source may make a new target on every call. */
    private static StaggerTarget guarded(Object source, StaggerTarget target) {
        return new StaggerTarget() {
            @Override
            public double capacity(Mob mob) {
                return Guard.get(source, () -> target.capacity(mob), 0.0);
            }

            @Override
            public void onFull(Mob mob) {
                Guard.run(source, () -> target.onFull(mob));
            }

            @Override
            public ServerBossEvent bossBar(Mob mob) {
                return Guard.get(source, () -> target.bossBar(mob), null);
            }
        };
    }

    @FunctionalInterface
    public interface Added {
        void onAdded(Mob mob, ServerPlayer player, double points);
    }
}
