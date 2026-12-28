package io.github.virtuouz.slop.core.api.event;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Mods offer actions at startup. Only the event engine needs to know who uses them. */
public final class EventActions {
    private static final Map<ResourceLocation, Function<JsonObject, Supplier<Action>>> TYPES =
            new HashMap<>();

    private static final Map<ResourceLocation, EntityType<? extends Mob>> MOBS = new HashMap<>();

    private static final Map<ResourceLocation, Predicate<Mob>> LEADERS = new HashMap<>();

    private EventActions() {}

    /** The engine sets this before spawn. A recalled mob still belongs to the same run. */
    public interface Member {
        @Nullable
        UUID slopEvents$owner();
    }

    public static boolean owned(Mob mob) {
        return mob instanceof Member member && member.slopEvents$owner() != null;
    }

    /**
     * Promote one event mob before placement. Decline without changing it for the vanilla fallback.
     */
    public static void offerLeader(ResourceLocation id, Predicate<Mob> promote) {
        if (LEADERS.putIfAbsent(id, promote) != null)
            throw new IllegalArgumentException("Duplicate leader " + id);
    }

    public static boolean promote(ResourceLocation id, Mob mob) {
        var promote = LEADERS.get(id);
        return promote != null && promote.test(mob);
    }

    /**
     * Offer an event-safe type after its registration. It must be safe to discard, with no block
     * damage, conversion, extra spawns or inventory. The engine owns placement and cleanup.
     */
    public static void offerMob(EntityType<? extends Mob> type) {
        MOBS.put(EntityType.getKey(type), type);
    }

    public static EntityType<? extends Mob> mob(ResourceLocation id) {
        var type = MOBS.get(id);
        if (type == null) throw new IllegalArgumentException("Unknown or unsafe wave mob " + id);
        return type;
    }

    /**
     * Read and validate once per file. The supplier makes a fresh action for each phase start or
     * resume.
     */
    public static void register(
            ResourceLocation id, Function<JsonObject, Supplier<Action>> reader) {
        if (TYPES.putIfAbsent(id, reader) != null) {
            throw new IllegalArgumentException("Duplicate event action " + id);
        }
    }

    public static Supplier<Action> read(ResourceLocation id, JsonObject options) {
        var reader = TYPES.get(id);
        if (reader == null) {
            throw new IllegalArgumentException("Unknown event action " + id);
        }
        return reader.apply(options);
    }

    /** Server thread only. Keep lasting state in data, effects transient and keyed by run. */
    public interface Action {
        void open(Context context, boolean resumed);

        default void tick(Context context) {}

        /** Also called on a change of dimension or disconnection. */
        default void view(ServerPlayer player, boolean present) {}

        /** Release everything, even after a partial open. */
        default void close() {}
    }

    public interface Context {
        UUID run();

        ServerLevel level();

        BlockPos origin();

        int phaseTicks();

        CompoundTag data();

        /**
         * Queue event-owned creatures. Use only types that cannot destroy blocks or create more
         * mobs.
         */
        void wave(EntityType<? extends Mob> type, int count);
    }
}
