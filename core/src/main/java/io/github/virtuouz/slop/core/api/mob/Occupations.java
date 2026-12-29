package io.github.virtuouz.slop.core.api.mob;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * What mobs do for a living, such as a guard, if a mod knows occupations. For places that need
 * somebody at a post, squads, and whoever treats such mobs differently. On the server thread.
 */
public final class Occupations {
    /** For the mod that knows them. */
    public interface Provider {
        boolean give(Mob mob, ResourceLocation occupation);

        Optional<ResourceLocation> of(Mob mob);

        default boolean active(Mob mob) {
            return of(mob).isPresent();
        }

        default Optional<Lineup> lineup(Mob mob) {
            return Optional.empty();
        }
    }

    /**
     * One new spawn. Keep the captain, spread patrol rolls, then use at most one of the two
     * outcomes. A place can reserve a fraction of the untiered mobs for trades.
     */
    public record Lineup(
            boolean captain,
            double placeShare,
            DoubleUnaryOperator spread,
            Supplier<Mob> tiered,
            Runnable equip) {}

    /** Empty when the usual independent rolls apply. Ask once, before assigning any tier. */
    public static Optional<Lineup> lineup(Mob mob) {
        Provider asked = provider;
        return asked == null
                ? Optional.empty()
                : Guard.get(asked, () -> asked.lineup(mob), Optional.empty());
    }

    @FunctionalInterface
    public interface Changed {
        /** Before the first one and after losing the last one there is none. */
        void changed(Mob mob, Optional<ResourceLocation> before, Optional<ResourceLocation> now);
    }

    /**
     * A mob got, changed or lost its occupation, perhaps before it entered the world. Not for one
     * that is loaded with it.
     */
    public static final Event<Changed> CHANGED =
            EventFactory.createArrayBacked(
                    Changed.class,
                    listeners ->
                            (mob, before, now) -> {
                                for (Changed listener : listeners) {
                                    Guard.run(listener, () -> listener.changed(mob, before, now));
                                }
                            });

    private static volatile @Nullable Provider provider;

    private Occupations() {}

    public static void provide(Provider occupations) {
        provider = occupations;
    }

    /**
     * Gives a mob this occupation, with its gear, in place of any other. For a new mob after {@code
     * finalizeSpawn}, which hands out the game's own gear.
     *
     * @return whether the mob has it now. It doesn't if no mod knows it or it doesn't suit the mob
     */
    public static boolean give(Mob mob, ResourceLocation occupation) {
        Provider asked = provider;
        return asked != null && Guard.get(asked, () -> asked.give(mob, occupation), false);
    }

    /** Whether the occupation still has a file and is enabled. */
    public static boolean active(Mob mob) {
        Provider asked = provider;
        return asked != null && Guard.get(asked, () -> asked.active(mob), false);
    }

    /** A mob keeps it even while nothing knows it, such as after its file is gone. */
    public static Optional<ResourceLocation> of(Mob mob) {
        Provider asked = provider;
        return asked == null
                ? Optional.empty()
                : Guard.get(asked, () -> asked.of(mob), Optional.empty());
    }
}
