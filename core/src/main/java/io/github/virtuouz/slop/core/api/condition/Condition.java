package io.github.virtuouz.slop.core.api.condition;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.impl.Conditions;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/**
 * Something about the {@linkplain io.github.virtuouz.slop.core.api.memory.Facts facts} that holds
 * or doesn't, written in a data file. The core's README shows how. Use {@link #CODEC} to put one
 * into your own data files.
 */
public interface Condition {
    /** What a condition answers. */
    enum Outcome {
        MET,
        UNMET,
        /**
         * It only asks about a mod that isn't installed, so it can't ever be met. Whoever asks
         * decides: a gate counts it as met, something that needs the mod would not.
         */
        LEFT_OUT
    }

    Codec<Condition> CODEC = Conditions.CODEC;

    /**
     * On the server thread. It only looks up facts, so it is cheap enough to ask for every spawn
     * attempt.
     *
     * @param player whose record conditions with {@code "whose": "player"} ask, or null if nobody
     *     in particular, which reads as a player who has taken part in nothing
     */
    Outcome test(MinecraftServer server, @Nullable UUID player);
}
