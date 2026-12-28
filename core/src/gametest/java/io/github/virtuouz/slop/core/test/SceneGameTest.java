package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

public final class SceneGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "core_scene")
    public void aDataPackSceneRunsWithoutBosses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!FabricLoader.getInstance().isModLoaded("slop_bosses"), "Core alone");
        helper.assertTrue(
                level.getServer().getCommands().getDispatcher().getRoot().getChild("slop_bosses")
                        == null,
                "No boss command");
        var id = ResourceLocation.fromNamespaceAndPath("slop_core_test", "visit");
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        SceneRun run = Scenes.play(level, id, at).orElseThrow();
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(
                            run.isHolding() && run.clock() == 2, "Waiting at the second step");
                    UUID guest = run.placed("guest").orElseThrow();
                    helper.assertTrue(
                            level.getEntity(guest) instanceof ArmorStand, "Guest arrived");
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(run.isOver() && run.clock() == 9, "Resumed and finished");
                    helper.assertTrue(
                            level.getEntity(run.placed("guest").orElseThrow()) == null,
                            "Guest removed");
                })
                .thenSucceed();
    }
}
