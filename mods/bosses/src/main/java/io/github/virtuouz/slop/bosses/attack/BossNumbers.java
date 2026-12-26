package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Which numbers of its own a boss has in its file, under {@code boss}. Most have none. */
public final class BossNumbers {
    private static final Map<ResourceLocation, Codec<?>> ALL = new ConcurrentHashMap<>();

    private BossNumbers() {}

    /**
     * While the mod starts, before any file is read. {@link Attacks#numbers} then gives them.
     *
     * @param fight the id of the boss's file
     * @param codec with a usual value for each number, as those of attacks have
     */
    public static void register(ResourceLocation fight, Codec<?> codec) {
        if (ALL.putIfAbsent(fight, codec) != null) {
            throw new IllegalStateException(fight + " has its numbers twice");
        }
    }

    @Nullable
    static Codec<?> of(ResourceLocation fight) {
        return ALL.get(fight);
    }
}
