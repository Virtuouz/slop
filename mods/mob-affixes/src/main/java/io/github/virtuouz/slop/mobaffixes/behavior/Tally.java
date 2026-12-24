package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Mob;

/**
 * Saved counts on a mob, such as the hits a plate has taken, or that something that happens once
 * has happened.
 */
final class Tally {
    private static final AttachmentType<Map<String, Integer>> COUNTS =
            AttachmentRegistry.createPersistent(
                    SlopMobAffixes.id("tally"), Codec.unboundedMap(Codec.STRING, Codec.INT));

    private Tally() {}

    static void register() {
        // Loading the class registers the attachment.
    }

    static int get(Mob mob, String key) {
        return mob.getAttachedOrElse(COUNTS, Map.of()).getOrDefault(key, 0);
    }

    /** Adds one and returns the new count, so 1 means it is the first time. */
    static int add(Mob mob, String key) {
        Map<String, Integer> counts = new HashMap<>(mob.getAttachedOrElse(COUNTS, Map.of()));
        int count = counts.merge(key, 1, Integer::sum);
        mob.setAttached(COUNTS, counts);
        return count;
    }
}
