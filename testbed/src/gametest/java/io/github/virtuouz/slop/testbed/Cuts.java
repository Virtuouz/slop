package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * The attack key of a test's player with a sword. Swords fight with moves: a tap is the next cut of
 * the phrase, and holding the key is the heavy cut. The blade hurts whom it passes by itself, so
 * no test says whom it hit.
 */
final class Cuts {
    private static int number;

    private Cuts() {}

    /**
     * Stone to stand on, and the teleport answered as a player's game does. Without both no step
     * carries a player toward the enemy, and a blade alone is shorter than a swing's arc was.
     */
    static void ground(GameTestHelper helper, ServerPlayer player, EmbeddedChannel channel) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        channel.runPendingTasks();
        for (Object message : channel.outboundMessages()) {
            if (message instanceof ClientboundPlayerPositionPacket packet) {
                player.connection.handleAcceptTeleportPacket(
                        new ServerboundAcceptTeleportationPacket(packet.getId()));
            }
        }
    }

    private static boolean send(ServerPlayer player, InputMessage.Kind kind) {
        return PlayerMoves.input(player, new InputMessage(++number, kind, Steering.NONE.code()));
    }

    /** The key goes down. Returns whether that counted. */
    static boolean press(ServerPlayer player) {
        return send(player, InputMessage.Kind.PRESS);
    }

    /** Down and up again within a tick: a cut of the phrase. Returns whether it counted. */
    static boolean tap(ServerPlayer player) {
        return press(player) && send(player, InputMessage.Kind.RELEASE);
    }

    /** The key goes down and stays there. The heavy cut begins 6 ticks later. */
    static void hold(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(press(player), "The press was refused");
        helper.runAfterDelay(5, () -> send(player, InputMessage.Kind.HOLD));
    }
}
