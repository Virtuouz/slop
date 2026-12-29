package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.obol.Obol;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Slop Vigils next to the other mods, which only know it through the core. */
public final class VigilsTogetherGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverGoesDownStays(GameTestHelper helper) {
        ends(
                helper,
                player -> {
                    player.invulnerableTime = 0;
                    player.hurt(player.damageSources().cactus(), 1000);
                    helper.assertTrue(player.isAlive() && Downed.is(player), "Not down");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverRollsStays(GameTestHelper helper) {
        ends(
                helper,
                player -> helper.assertTrue(Rolls.roll(player, 1, 1, 0), "The roll is refused"));
    }

    /** Where there is silver, gold doesn't pay for the coin any more. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCoinCostsSilver(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        AnvilMenu anvil =
                new AnvilMenu(
                        7,
                        player.getInventory(),
                        ContainerLevelAccess.create(helper.getLevel(), player.blockPosition()));
        anvil.getSlot(1).set(new ItemStack(Items.ENDER_PEARL));
        anvil.getSlot(0).set(new ItemStack(Items.GOLD_INGOT, 4));
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "Takes gold");
        var silver = ResourceLocation.parse("slop_metals:silver_ingot");
        anvil.getSlot(0).set(new ItemStack(BuiltInRegistries.ITEM.get(silver), 4));
        helper.assertTrue(anvil.getSlot(2).getItem().is(Obol.ITEM), "Doesn't take silver");
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }

    private static void ends(GameTestHelper helper, Consumer<ServerPlayer> what) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        ServerPlayer player = join(helper);
        Fire here = place(helper, player, new BlockPos(1, 2, 3));
        Fire there = place(helper, player, new BlockPos(6, 2, 3));
        Visits.travel(player, here.id(), there.id());
        helper.assertTrue(Journeys.isOn(player), "Doesn't travel");
        helper.runAfterDelay(20, () -> what.accept(player));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(!Journeys.isOn(player), "Travels on");
                    helper.assertTrue(Journeys.rest(player) == 0, "Has to rest for nothing");
                    player.server.getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    private static Fire place(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        var state = Vigil.BLOCK.defaultBlockState();
        helper.getLevel().setBlockAndUpdate(pos, state);
        Vigil.BLOCK.setPlacedBy(helper.getLevel(), pos, state, player, new ItemStack(Vigil.ITEM));
        return Fires.of(player.server).all().stream()
                .filter(fire -> fire.at().pos().equals(pos))
                .findFirst()
                .orElseThrow();
    }

    private static ServerPlayer join(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "vigil"), false);
        ServerPlayer player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(3, 2, 4)));
        // Nothing hurts a player in their first three seconds.
        for (int i = 0; i < 61; i++) {
            player.tick();
        }
        player.setOnGround(true);
        return player;
    }
}
