package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.impl.ability.AbilityMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** The messages about moves. The server's side of them is {@link Sync}. */
public final class MoveMessages {
    private MoveMessages() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(InputMessage.TYPE, InputMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(RunMessage.TYPE, RunMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(EndMessage.TYPE, EndMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(ContactMessage.TYPE, ContactMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(GroundMessage.TYPE, GroundMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(AbilityMessage.TYPE, AbilityMessage.CODEC);
        Sync.register();
    }
}
