package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.impl.ability.AbilityMessage;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The messages about moves. The server's side of them is {@link Sync}. */
public final class MoveMessages {
    private MoveMessages() {}

    /** Observation only. It must never start an attack or grant a reward. */
    public record MissedPress() implements CustomPacketPayload {
        public static final Type<MissedPress> TYPE =
                new Type<>(ResourceLocation.parse("slop_combat:missed_press"));

        @Override
        public Type<MissedPress> type() {
            return TYPE;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S()
                .register(
                        MissedPress.TYPE,
                        net.minecraft.network.codec.StreamCodec.unit(new MissedPress()));
        ServerPlayNetworking.registerGlobalReceiver(
                MissedPress.TYPE,
                (message, context) -> {
                    var player = context.player();
                    Engine.of(player)
                            .ifPresent(run ->
                                    WeaponRule.of(run)
                                            .pressed(
                                                    player, run, WeaponRule.PressResult.DISCARDED));
                });
        PayloadTypeRegistry.playC2S().register(InputMessage.TYPE, InputMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(RunMessage.TYPE, RunMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(EndMessage.TYPE, EndMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(ContactMessage.TYPE, ContactMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(GroundMessage.TYPE, GroundMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(AbilityMessage.TYPE, AbilityMessage.CODEC);
        Sync.register();
    }
}
