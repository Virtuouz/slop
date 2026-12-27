package io.github.virtuouz.slop.packs.client;

import io.github.virtuouz.slop.packs.impl.Messages;
import io.github.virtuouz.slop.packs.impl.PackKind;
import io.github.virtuouz.slop.packs.impl.PackLook;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Who wears which pack, as the server told. By ID, as a player gets a new body when they rise. */
public final class SeenPacks {
    private static final Map<UUID, Seen> ALL = new HashMap<>();

    /** Shown on the player in the pack's own window, even if that pack isn't worn. */
    @Nullable private static Seen preview;

    /** What is drawn on somebody's back. */
    public record Seen(PackKind kind, boolean small) {}

    private SeenPacks() {}

    public static void put(Messages.Worn worn) {
        if (worn.kind().isEmpty() || worn.look() == PackLook.HIDDEN) {
            ALL.remove(worn.player());
        } else {
            ALL.put(
                    worn.player(),
                    new Seen(worn.kind().get(), worn.look() == PackLook.SMALL));
        }
    }

    static void clear() {
        ALL.clear();
    }

    /** Draws something with this pack on whoever is in it, or with none. */
    static void preview(PackKind kind, PackLook look, Runnable draw) {
        previewing = true;
        preview = look == PackLook.HIDDEN ? null : new Seen(kind, look == PackLook.SMALL);
        try {
            draw.run();
        } finally {
            previewing = false;
            preview = null;
        }
    }

    private static boolean previewing;

    /** What is drawn on this entity's back, or null. */
    @Nullable
    public static Seen on(Entity entity) {
        return previewing ? preview : ALL.isEmpty() ? null : ALL.get(entity.getUUID());
    }
}
