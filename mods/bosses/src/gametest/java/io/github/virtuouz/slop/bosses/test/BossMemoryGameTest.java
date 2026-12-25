package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** What the world remembers of a boss. */
public final class BossMemoryGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void everyoneInTheFightHasItInTheirRecord(GameTestHelper helper) {
        Scene scene = new Scene(helper, 43);
        ServerPlayer first = scene.player(-10, 12);
        ServerPlayer dies = scene.player(10, 12);
        ServerPlayer leaves = scene.player(0, 16);
        Boss boss = scene.still("placeholder", 0, 0);
        ResourceLocation slain = SlopBosses.id("slain/placeholder");
        scene.after(
                Scene.ARRIVED,
                () -> {
                    MinecraftServer server = scene.level.getServer();
                    scene.hit(boss, dies, 20);
                    scene.hit(boss, leaves, 2);
                    dies.kill();
                    scene.leave(leaves);
                    // Other tests kill it too, but not within this tick.
                    long before = Facts.world(server).get(slain).count();
                    scene.hit(boss, first, 1000);
                    scene.check(boss.isDeadOrDying(), "Dead: " + boss.getHealth());
                    scene.check(
                            Facts.world(server).get(slain).count() == before + 1,
                            "The world has it once");
                    for (ServerPlayer player : List.of(first, dies, leaves)) {
                        scene.check(
                                Facts.player(server, player.getUUID()).get(slain).count() == 1,
                                "In the record of each who was in it");
                    }
                    scene.end();
                });
    }
}
