package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.sky.SkyBreak;
import io.github.virtuouz.slop.bosses.sky.SkyBreaks;
import io.github.virtuouz.slop.bosses.sky.SkyPane;
import io.github.virtuouz.slop.bosses.sky.SkyStep;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneTimeline;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The sky step and the breaks made from code, as far as a server can see them. */
public final class SkyGameTest implements FabricGameTest {
    private static SceneDefinition scene(String steps) {
        return SceneDefinition.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"steps\": " + steps + "}"))
                .getOrThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void aLatePlayerIsToldHowLongAgoTheBlowsFell(GameTestHelper helper) {
        SceneDefinition scene =
                scene(
                        "[{\"at\": 1, \"type\": \"slop_bosses:sky\", \"effect\": \"crack\"},"
                                + "{\"at\": 5, \"type\": \"slop_bosses:sky\", \"effect\": \"break\"}]");
        List<SceneTimeline.Due> due = new SceneTimeline(scene, 160, 2, true).due();
        helper.assertTrue(
                due.size() == 2 && due.get(0).late() == 140 && due.get(1).late() == 60,
                "Late: " + due);
        SkyStep first = (SkyStep) due.get(0).step();
        helper.assertTrue(first.pane(net.minecraft.world.phys.Vec3.ZERO).center().isEmpty(), "Sky");
        // It lasts until the pieces have fallen.
        helper.assertTrue(scene.length() == 300, "Length: " + scene.length());
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void closingWhatWasNeverBrokenIsAnError(GameTestHelper helper) {
        var parsed =
                SceneDefinition.CODEC.parse(
                        JsonOps.INSTANCE,
                        JsonParser.parseString(
                                "{\"steps\": [{\"at\": 1, \"type\": \"slop_bosses:sky\","
                                        + " \"effect\": \"close\"}]}"));
        helper.assertTrue(parsed.isError(), "Refused");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void aBreakMadeFromCodeIsGoneOnceItHasClosed(GameTestHelper helper) {
        var level = helper.getLevel();
        var at = helper.absoluteVec(net.minecraft.world.phys.Vec3.ZERO);
        SkyBreak made = SkyBreaks.open(level, SkyPane.inAir(at, 0, 2, 3), at, 32);
        made.breakOpen();
        helper.assertTrue(SkyBreaks.in(level).contains(made), "There");
        helper.assertTrue(made.times().broken() == level.getGameTime(), "Broken now");
        made.close(20);
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(made.isRemoved(), "Removed");
                    helper.assertTrue(!SkyBreaks.in(level).contains(made), "Forgotten");
                    helper.succeed();
                });
    }
}
