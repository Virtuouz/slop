package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * Enemies in a weak state. The mod that owns the state registers how to ask for it and fires the
 * events on the server.
 */
public final class WeakStates {
    public static final Event<Change> STARTED = event();
    public static final Event<Change> ENDED = event();

    private static final Map<ResourceLocation, Predicate<LivingEntity>> SOURCES =
            new LinkedHashMap<>();

    private WeakStates() {}

    /** Registering an ID again replaces it. */
    public static void register(ResourceLocation id, Predicate<LivingEntity> exposed) {
        SOURCES.put(id, exposed);
    }

    /** True if any registered mod says the entity is in a weak state now. */
    public static boolean isExposed(LivingEntity entity) {
        for (Predicate<LivingEntity> source : SOURCES.values()) {
            if (Guard.get(source, () -> source.test(entity), false)) {
                return true;
            }
        }
        return false;
    }

    private static Event<Change> event() {
        return EventFactory.createArrayBacked(
                Change.class,
                listeners ->
                        entity -> {
                            for (Change listener : listeners) {
                                Guard.run(listener, () -> listener.onChange(entity));
                            }
                        });
    }

    @FunctionalInterface
    public interface Change {
        void onChange(LivingEntity entity);
    }
}
