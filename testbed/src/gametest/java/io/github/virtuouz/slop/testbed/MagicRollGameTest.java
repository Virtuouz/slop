package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Slop Magic together with the rolls of Slop Combat. */
public final class MagicRollGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollCallsTheSigilOffAndNothingIsCastInIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "magic-roll"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 1.5));
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MagicItems.SPELL_BOOK));
        helper.assertTrue(
                Movesets.of(level.registryAccess(), player.getMainHandItem()).isEmpty(),
                "Slop Combat swings the wand");

        helper.assertTrue(Casting.begin(player, 1, 0), "Refused before the roll");
        helper.assertTrue(Rolls.roll(player, 1, 0, 1), "Tracing keeps from rolling");
        helper.assertTrue(!Casting.isTracing(player), "Traces on while rolling");
        helper.assertTrue(!Casting.begin(player, 2, 0), "Begins while rolling");
        helper.assertTrue(!Casting.attack(player), "Shoots while rolling");
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertTrue(Casting.attack(player), "No bolt after the roll");
                    helper.assertTrue(Casting.begin(player, 3, 0), "Refused after the roll");
                    level.getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }
}
