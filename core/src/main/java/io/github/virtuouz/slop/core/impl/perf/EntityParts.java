package io.github.virtuouz.slop.core.impl.perf;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** Which part an entity's tick is. */
public final class EntityParts {
    private static final Map<EntityType<?>, Perf.Part> PARTS = new ConcurrentHashMap<>();

    private EntityParts() {}

    public static Perf.Part of(EntityType<?> type) {
        return PARTS.computeIfAbsent(
                type,
                unused -> {
                    ResourceLocation id = EntityType.getKey(type);
                    return id.getNamespace().startsWith("slop_")
                            ? Perf.part(id.getNamespace(), "entity " + id.getPath())
                            : Perf.part("minecraft", "entities");
                });
    }
}
