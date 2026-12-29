package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Those whom the owner of a fire gave an ember, and who may therefore use it while it is private.
 *
 * @param round grows when all of them are sent away, so that embers from before invite nobody
 */
public record Guests(int round, Set<UUID> all) {
    static final Guests NONE = new Guests(0, Set.of());

    static final Codec<Guests> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.INT.fieldOf("round").forGetter(Guests::round),
                                    UUIDUtil.CODEC
                                            .listOf()
                                            .<Set<UUID>>xmap(Set::copyOf, List::copyOf)
                                            .fieldOf("all")
                                            .forGetter(Guests::all))
                            .apply(i, Guests::new));

    /** Whether embers invite at all. Without it a private fire is only for its owner. */
    static boolean invited() {
        return SlopVigils.CONFIG.get().embers().invite();
    }

    boolean has(UUID player) {
        return invited() && all.contains(player);
    }

    Guests with(UUID player) {
        Set<UUID> more = new LinkedHashSet<>(all);
        more.add(player);
        return new Guests(round, Set.copyOf(more));
    }

    Guests sentAway() {
        return new Guests(round + 1, Set.of());
    }
}
