package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.EvadeGrant;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply.Command;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.StreamCodec;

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
        PayloadTypeRegistry.playS2C().register(EvadeGrant.TYPE, EvadeGrant.CODEC);
        PayloadTypeRegistry.playS2C().register(RollReply.TYPE, RollReply.CODEC);
        PayloadTypeRegistry.playS2C().register(RollSettingsMessage.TYPE, RollSettingsMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(DualSettingsMessage.TYPE, DualSettingsMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(CommandReply.TYPE, CommandReply.CODEC);
        PayloadTypeRegistry.playS2C().register(SnapshotMessage.TYPE, SnapshotMessage.CODEC);
        PayloadTypeRegistry.playC2S()
                .register(
                        SnapshotMessage.Request.TYPE,
                        StreamCodec.unit(new SnapshotMessage.Request()));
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
                        Inbox.immediate(
                                context.player(),
                                Command.ROLL,
                                message.number(),
                                0,
                                () -> {
                                    boolean accepted =
                                            Rolls.roll(
                                                    context.player(),
                                                    message.number(),
                                                    message.x(),
                                                    message.z());
                                    if (accepted)
                                        Sync.rollDirection(
                                                context.player(), message.x(), message.z());
                                    return accepted;
                                }));
        // All arrive on the server's thread.
        ServerPlayNetworking.registerGlobalReceiver(
                AttackMessage.TYPE,
                (message, context) ->
                        Inbox.immediate(
                                context.player(),
                                Command.SWING,
                                message.number(),
                                message.held(),
                                () ->
                                        Swings.attack(
                                                context.player(),
                                                message.number(),
                                                message.kind(),
                                                Steering.of(message.held()))));
        ServerPlayNetworking.registerGlobalReceiver(
                HitsMessage.TYPE,
                (message, context) ->
                        Inbox.immediate(
                                context.player(),
                                Command.HITS,
                                message.number(),
                                0,
                                () ->
                                        Swings.hits(
                                                context.player(),
                                                message.number(),
                                                message.entities())));
        ServerPlayNetworking.registerGlobalReceiver(
                HoldMessage.TYPE,
                (message, context) ->
                        Inbox.immediate(
                                context.player(),
                                message.down() ? Command.WIND_UP : Command.LOWER,
                                0,
                                0,
                                () -> Swings.hold(context.player(), message.down())));
        ServerPlayNetworking.registerGlobalReceiver(
                BlockMessage.TYPE,
                (message, context) ->
                        Inbox.immediate(
                                context.player(),
                                message.up() ? Command.GUARD_UP : Command.GUARD_DOWN,
                                message.number(),
                                0,
                                () -> {
                                    Blocks.request(
                                            context.player(), message.number(), message.up());
                                    return Blocks.isUp(context.player()) == message.up();
                                }));
    }
}
