package io.github.virtuouz.slop.core.api.memory;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * Something that happened, as the mod that saw it tells it.
 *
 * @param id what happened, such as {@link Signals#BOSS_DIED}
 * @param values what tells this one from others, for data to filter by and to build fact ids from
 * @param players who took part, whether they are online and alive or not; empty if nobody in
 *     particular
 */
public record Signal(ResourceLocation id, Map<String, String> values, Set<UUID> players) {
    public Signal {
        values = Map.copyOf(values);
        players = Set.copyOf(players);
    }
}
