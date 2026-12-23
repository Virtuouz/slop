package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;

/** Timers on mobs and players. Not saved, so they end when the entity unloads. */
public final class Cooldowns {
    private static final AttachmentType<Map<String, Long>> READY_AT =
            AttachmentRegistry.create(SlopMobAffixes.id("cooldowns"));

    private Cooldowns() {}

    public static void register() {
        // Loading the class registers the attachment.
    }

    /** True if the timer is over or was never started. */
    public static boolean ready(Entity entity, String key) {
        Map<String, Long> timers = entity.getAttached(READY_AT);
        return timers == null
                || timers.getOrDefault(key, Long.MIN_VALUE) <= entity.level().getGameTime();
    }

    public static void start(Entity entity, String key, int ticks) {
        entity.getAttachedOrCreate(READY_AT, HashMap::new)
                .put(key, entity.level().getGameTime() + ticks);
    }

    /** Starts the timer if it is ready, and says whether it was. */
    public static boolean use(Entity entity, String key, int ticks) {
        if (!ready(entity, key)) {
            return false;
        }
        start(entity, key, ticks);
        return true;
    }

    /** Like {@link #use}, but the first use waits a full round after the mob appears. */
    public static boolean every(Entity entity, String key, int ticks) {
        Map<String, Long> timers = entity.getAttached(READY_AT);
        if (timers == null || !timers.containsKey(key)) {
            start(entity, key, ticks);
            return false;
        }
        return use(entity, key, ticks);
    }
}
