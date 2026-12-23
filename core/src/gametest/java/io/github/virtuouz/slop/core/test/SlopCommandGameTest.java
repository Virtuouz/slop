package io.github.virtuouz.slop.core.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

public final class SlopCommandGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void reloadCommandReloadsConfigs(GameTestHelper helper) throws CommandSyntaxException {
        MinecraftServer server = helper.getLevel().getServer();
        int reloaded =
                server.getCommands()
                        .getDispatcher()
                        .execute("slop reload", server.createCommandSourceStack());
        helper.assertTrue(reloaded >= 1, "expected at least the core config to reload");
        helper.succeed();
    }
}
