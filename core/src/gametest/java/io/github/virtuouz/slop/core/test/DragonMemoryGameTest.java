package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.impl.DragonMemory;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.dimension.end.EndDragonFight;

public final class DragonMemoryGameTest implements FabricGameTest {
    private static final ResourceLocation SLAIN =
            ResourceLocation.withDefaultNamespace("slain/ender_dragon");

    /** One test, as there is one such fact for the whole world. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theDragonIsRemembered(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Facts world = Facts.world(server);
        world.clear(SLAIN);

        DragonMemory.catchUp(server, null);
        DragonMemory.catchUp(server, fight(helper, false, null));
        helper.assertTrue(!world.happened(SLAIN), "not slain yet");
        // A world from before: the game says so.
        DragonMemory.catchUp(server, fight(helper, true, null));
        DragonMemory.catchUp(server, fight(helper, true, null));
        helper.assertTrue(world.get(SLAIN).count() == 1, "counted once");
        world.clear(SLAIN);

        EnderDragon dragon = EntityType.ENDER_DRAGON.create(helper.getLevel());
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        dragon.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        ServerPlayer player = FactGameTest.player(helper, "dragonslayer");
        player.setGameMode(GameType.SURVIVAL);
        long before = Facts.player(server, player.getUUID()).get(SLAIN).count();
        dragon.hurt(helper.getLevel().damageSources().playerAttack(player), 10);
        // Gone before it dies.
        server.getPlayerList().remove(player);
        fight(helper, false, dragon).setDragonKilled(dragon);
        helper.assertTrue(world.get(SLAIN).count() == 1, "in the world once");
        helper.assertTrue(
                Facts.player(server, player.getUUID()).get(SLAIN).count() == before + 1,
                "in the record of who fought it");
        dragon.discard();
        helper.succeed();
    }

    private static EndDragonFight fight(GameTestHelper helper, boolean slain, EnderDragon dragon) {
        return new EndDragonFight(
                helper.getLevel(),
                0,
                new EndDragonFight.Data(
                        false,
                        false,
                        slain,
                        false,
                        Optional.ofNullable(dragon).map(EnderDragon::getUUID),
                        Optional.empty(),
                        Optional.empty()),
                helper.absolutePos(new BlockPos(0, 1, 0)));
    }
}
