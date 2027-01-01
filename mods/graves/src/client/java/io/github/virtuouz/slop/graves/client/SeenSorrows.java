package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.impl.Clip;
import io.github.virtuouz.slop.graves.impl.Messages;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.Horse;
import org.jetbrains.annotations.Nullable;

/** Which horses are Sorrow, and what each does, as far as this player's game was told. */
public final class SeenSorrows {
    /** One of them. What draws it may remember things in it. */
    public static final class Shown {
        private Clip clip;
        private int since;
        private long at;
        private int serial;

        /** Where its head is turned, in degrees, and when that was last worked out. */
        public float yaw, pitch;

        public double turned = Double.NaN;

        private Shown(Messages.Merchant told) {
            told(told);
        }

        private void told(Messages.Merchant told) {
            clip = told.clip();
            since = told.since();
            at = SeenGraves.ticks();
            // Never the number of one that was out of sight for a while.
            serial = ++serials;
        }

        public Clip clip() {
            return clip;
        }

        /** For how many ticks the clip has been running, wherever this player was meanwhile. */
        public double elapsed(float partialTick) {
            return since + (SeenGraves.ticks() - at) + (double) partialTick;
        }

        /** Another number for each time a clip began. */
        public int serial() {
            return serial;
        }
    }

    private static int serials;
    private static final Map<Integer, Shown> ALL = new HashMap<>();
    private static Function<EntityRendererProvider.Context, EntityRenderer<?>> factory =
            context -> null;
    @Nullable private static EntityRenderer<?> renderer;

    private SeenSorrows() {}

    /** Set only where there is something to draw it with. */
    public static void drawWith(Function<EntityRendererProvider.Context, EntityRenderer<?>> made) {
        factory = made;
    }

    /** The game makes all its renderers again whenever resource packs are reloaded. */
    public static void reload(EntityRendererProvider.Context context) {
        renderer = factory.apply(context);
    }

    @Nullable
    public static Shown get(Entity entity) {
        return entity instanceof Horse ? ALL.get(entity.getId()) : null;
    }

    public static boolean is(Entity entity) {
        return get(entity) != null;
    }

    /** Null for whatever isn't Sorrow, and without GeckoLib. */
    @Nullable
    public static EntityRenderer<?> renderer(Entity entity) {
        return renderer != null && is(entity) ? renderer : null;
    }

    static void told(Messages.Merchant told) {
        Shown shown = ALL.get(told.entity());
        if (shown == null) {
            ALL.put(told.entity(), new Shown(told));
        } else {
            shown.told(told);
        }
    }

    /** It is larger than the horse it is made of. */
    static void loaded(Entity entity) {
        if (is(entity)) {
            entity.refreshDimensions();
        }
    }

    static void gone(int entity) {
        ALL.remove(entity);
    }

    static void clear() {
        ALL.clear();
    }
}
