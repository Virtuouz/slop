package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.fx.Fx;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;

/** The server's side of effects: what plays, on whom, and when it is over. */
public final class FxGameTest implements FabricGameTest {
    // The server never reads the file: any name plays.
    private static final ResourceLocation EFFECT =
            ResourceLocation.fromNamespaceAndPath("slop_core", "test/none");

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEffectIsOnItsHolderOnceAndEndsWithIt(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        Fx.Handle handle = Fx.attach(pig, EFFECT);
        helper.assertTrue(handle.live(), "plays");
        helper.assertTrue(Fx.attach(pig, EFFECT) == handle, "the same again, not a second one");
        handle.stop();
        helper.assertTrue(!handle.live(), "stopped");
        Fx.Handle next = Fx.attach(pig, EFFECT);
        helper.assertTrue(next != handle && next.live(), "a new one after the old is over");
        // Changing one that is over is no mistake.
        handle.strength(0.5F).set("open", 1);

        pig.kill();
        helper.assertTrue(!next.live(), "over with the holder's death");

        Pig other = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        Fx.Handle held = Fx.attach(other, EFFECT);
        other.discard();
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(!held.live(), "over when the holder leaves the world");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEffectAtASpotIsForgottenInTime(GameTestHelper helper) {
        Vec3 spot = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        Fx.Handle brief = Fx.play(helper.getLevel(), EFFECT, spot, 0, 5);
        Fx.Handle ended = Fx.play(helper.getLevel(), EFFECT, spot, 0, 200);
        helper.assertTrue(brief.live() && ended.live(), "both play");
        ended.end();
        helper.assertTrue(!ended.live(), "ended");
        helper.runAfterDelay(
                30,
                () -> {
                    helper.assertTrue(!brief.live(), "forgotten after its time");
                    helper.succeed();
                });
    }
}
