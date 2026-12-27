package io.github.virtuouz.slop.combat.impl.move.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/**
 * The messages about moves. Nobody sends or listens to them yet: that is the part about movement
 * and network.
 */
public final class MoveMessages {
    private MoveMessages() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(InputMessage.TYPE, InputMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(RunMessage.TYPE, RunMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(EndMessage.TYPE, EndMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(ContactMessage.TYPE, ContactMessage.CODEC);
    }
}
