package io.github.virtuouz.slop.bosses.calling;

import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A boss that can be called, as the item sees it. */
public interface Callee {
    /** Why it can't be called now, or empty if it can. */
    Optional<Component> refusal(ServerLevel level);

    /** What everyone near is told before it is called: what they are about to lose. */
    List<Component> warning(ServerLevel level, ServerPlayer caller, Calling calling);

    /**
     * Calls it. Only asked when nothing is refused.
     *
     * @param spent the item is used up for it, so a lost fight has to bring it back
     */
    void call(ServerLevel level, Calling calling, boolean spent);

    /**
     * An item fell out of the world.
     *
     * @return false if it can't be brought back
     */
    boolean fellOut(MinecraftServer server, int count);
}
