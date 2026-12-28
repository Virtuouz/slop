package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** The engine's messages while playing. */
public final class Messages {
    private Messages() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(AttackMessage.TYPE, AttackMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(HitsMessage.TYPE, HitsMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(BlockMessage.TYPE, BlockMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(HoldMessage.TYPE, HoldMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(HoldMessage.TYPE, HoldMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(GuardMessage.TYPE, GuardMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(SwingReply.TYPE, SwingReply.CODEC);
        PayloadTypeRegistry.playS2C().register(ImpactMessage.TYPE, ImpactMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(ActionMessage.TYPE, ActionMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(StaminaMessage.TYPE, StaminaMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(StacksMessage.TYPE, StacksMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(StaggerMessage.TYPE, StaggerMessage.CODEC);
        PayloadTypeRegistry.playC2S().register(RollMessage.TYPE, RollMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(RollReply.TYPE, RollReply.CODEC);
        PayloadTypeRegistry.playS2C().register(RollSettingsMessage.TYPE, RollSettingsMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(DualSettingsMessage.TYPE, DualSettingsMessage.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            String json = Overrides.written(CombatConfig.get().dual());
            if (!ServerPlayNetworking.canSend(handler, DualSettingsMessage.TYPE)) {
                return;
            }
            if (json.length() > DualSettingsMessage.LONGEST) {
                SlopCombat.LOGGER.warn(
                        "config/slop_combat.json: \"dual\" is too long to send to players");
                return;
            }
            sender.sendPacket(new DualSettingsMessage(json));
        });
        ServerPlayNetworking.registerGlobalReceiver(
                RollMessage.TYPE,
                (message, context) ->
                        Rolls.roll(context.player(), message.number(), message.x(), message.z()));
        // All arrive on the server's thread.
        ServerPlayNetworking.registerGlobalReceiver(
                AttackMessage.TYPE,
                (message, context) ->
                        Swings.attack(
                                context.player(),
                                message.number(),
                                message.kind(),
                                Steering.of(message.held())));
        ServerPlayNetworking.registerGlobalReceiver(
                HitsMessage.TYPE,
                (message, context) ->
                        Swings.hits(context.player(), message.number(), message.entities()));
        ServerPlayNetworking.registerGlobalReceiver(
                HoldMessage.TYPE,
                (message, context) -> Swings.hold(context.player(), message.down()));
        ServerPlayNetworking.registerGlobalReceiver(
                BlockMessage.TYPE,
                (message, context) ->
                        Blocks.request(context.player(), message.number(), message.up()));
    }
}
