package io.github.virtuouz.slop.core.api.gear.bench;

import java.util.Set;
import net.minecraft.core.component.DataComponentType;

/**
 * What a tab may change about an item. An offer that changes anything else, also what another mod
 * has put on the item, is not carried out.
 *
 * @param components item components
 * @param customData keys in vanilla's custom data, such as that of a {@code StoredRoll}
 */
public record BenchChanges(Set<DataComponentType<?>> components, Set<String> customData) {
    public BenchChanges {
        components = Set.copyOf(components);
        customData = Set.copyOf(customData);
    }

    public static BenchChanges components(DataComponentType<?>... components) {
        return new BenchChanges(Set.of(components), Set.of());
    }

    public static BenchChanges customData(String... keys) {
        return new BenchChanges(Set.of(), Set.of(keys));
    }
}
