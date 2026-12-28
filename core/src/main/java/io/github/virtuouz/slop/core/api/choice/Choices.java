package io.github.virtuouz.slop.core.api.choice;

import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * A shared set of controls for a short row of choices. All calls are on the server thread after
 * startup.
 */
public final class Choices {
    private Choices() {}

    public interface Provider {
        /** Asked each tick and again for each request. Empty while this mod has no say. */
        Optional<ChoiceRow> row(ServerPlayer player);

        /** Keep the new order and selected ID on the item or player that supplied the row. */
        void save(ServerPlayer player, ChoiceRow row);
    }

    /** Register at common startup. The first nonempty row in ID order wins. */
    public static void register(ResourceLocation id, Provider provider) {
        ChoiceServer.add(id, provider);
    }

    /** Also lock the order throughout fights known to this mod, even between hits. */
    public static void fightingWhen(Predicate<ServerPlayer> rule) {
        ChoiceServer.fightingWhen(rule);
    }

    /** Whether the order is locked right now. Choosing is still allowed. */
    public static boolean locked(ServerPlayer player) {
        return ChoiceServer.locked(player);
    }
}
