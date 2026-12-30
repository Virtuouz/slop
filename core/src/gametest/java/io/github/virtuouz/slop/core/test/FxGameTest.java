package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.impl.fx.FxMessage;
import io.netty.buffer.Unpooled;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The server's side of effects: what plays, on whom, and when it is over. */
public final class FxGameTest implements FabricGameTest {
    // The server never reads the file: any name plays.
    private static final ResourceLocation EFFECT =
            ResourceLocation.fromNamespaceAndPath("slop_core", "test/none");

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLateImpactKeepsItsSurfaceAndDirection(GameTestHelper helper) {
        Vec3 spot = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1)));
        var surface = Blocks.OAK_PLANKS.defaultBlockState();
        var target = FxMessage.Target.spot(spot, 35, surface);
        var message =
                new FxMessage(
                        FxMessage.BEGIN,
                        42,
                        EFFECT,
                        target,
                        null,
                        7,
                        .75F,
                        Map.of("open", 1F),
                        false);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            helper.assertTrue(surface.equals(target.surface()), "contact material");
            FxMessage.CODEC.encode(buffer, message);
            helper.assertTrue(
                    message.equals(FxMessage.CODEC.decode(buffer)), "same impact after sending");
            helper.assertTrue(!buffer.isReadable(), "whole message read");
        } finally {
            buffer.release();
        }
        Fx.Handle handle = Fx.play(helper.getLevel(), EFFECT, spot, 35, 20, .75F, surface);
        helper.assertTrue(handle.live(), "impact plays");
        handle.stop();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void effectsOnAHolderEndWithItOrAfterTheirTime(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        Fx.Handle handle = Fx.attach(pig, EFFECT);
        helper.assertTrue(handle.live(), "plays");
        // Two of one file on one holder don't end each other.
        Fx.Handle next = Fx.attach(pig, EFFECT);
        helper.assertTrue(next != handle, "an effect of its own");
        handle.stop();
        helper.assertTrue(!handle.live() && next.live(), "only the one that was stopped");
        // Changing one that is over is no mistake.
        handle.strength(0.5F).set("open", 1);

        pig.kill();
        helper.assertTrue(!next.live(), "over with the holder's death");

        Pig other = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        Fx.Handle held = Fx.attach(other, EFFECT);
        other.discard();
        Pig third = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        Fx.Handle once = Fx.once(third, EFFECT, 5);
        helper.assertTrue(once.live(), "once plays");
        helper.runAfterDelay(
                30,
                () -> {
                    helper.assertTrue(!once.live(), "once is forgotten after its time");
                    helper.assertTrue(third.isAlive(), "though its holder is there");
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
