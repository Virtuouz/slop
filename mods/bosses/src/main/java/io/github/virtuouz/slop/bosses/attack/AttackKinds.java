package io.github.virtuouz.slop.bosses.attack;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Every kind of attack there is. */
public final class AttackKinds {
    private static final Map<ResourceLocation, AttackKind<?>> ALL = new ConcurrentSkipListMap<>();

    private AttackKinds() {}

    /** While the mod starts, before any file is read. */
    public static <S> AttackKind<S> register(AttackKind<S> kind) {
        if (ALL.putIfAbsent(kind.id(), kind) != null) {
            throw new IllegalStateException(kind.id() + " is registered twice");
        }
        return kind;
    }

    @Nullable
    public static AttackKind<?> get(ResourceLocation id) {
        return ALL.get(id);
    }

    public static Collection<AttackKind<?>> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }
}
