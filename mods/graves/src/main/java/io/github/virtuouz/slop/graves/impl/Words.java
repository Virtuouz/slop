package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** Texts, also for players without the mod, and calls into other mods. */
final class Words {
    private Words() {}

    static MutableComponent text(String key, String english, Object... values) {
        return Component.translatableWithFallback(key, english, values);
    }

    /** Above the hotbar. */
    static void bar(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    /** Another mod's mistake may not stop what is going on here. */
    static void guarded(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException e) {
            SlopGraves.LOGGER.error("A mod failed to hear about a grave", e);
        }
    }
}
