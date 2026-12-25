package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * What of Bula runs over the land: the crescent, the rings and the horses. They follow slopes and
 * water, spare whoever does the right thing, and hit nobody twice at once.
 */
public final class BulaWavesGameTest implements FabricGameTest {
    private static final int READY = 90;
    private static final double BLADE = 26;
    private static final double RING = 22;
    private static final double HORSE = 28;

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        // Only the hit itself is counted, not what burns on.
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 10_000));
        return player;
    }

    private static double lost(ServerPlayer player) {
        return player.getMaxHealth() - player.getHealth();
    }

    private static Boss cast(Scene scene, String attack) {
        Boss boss = scene.still("bula", 0, -14);
        scene.after(
                READY,
                () -> {
                    String problem = boss.attacks().cast(attack);
                    scene.check(problem == null, "He begins " + attack + ": " + problem);
                });
        return boss;
    }

    /** Holds someone in one place, so that a throw or the water doesn't move them. */
    private static void hold(
            Scene scene, ServerPlayer player, double x, double y, double z, int from, int to) {
        for (int i = from; i <= to; i++) {
            scene.after(READY + i, () -> scene.move(player, scene.spot(x, z).add(0, y, 0)));
        }
    }

    /** From here on the land rises by one block each two, up to six. */
    private static void slope(Scene scene) {
        for (int step = 1; step <= 6; step++) {
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            scene.floor.offset(-24, step, -8 + 2 * step),
                            scene.floor.offset(24, step, 24))) {
                scene.level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** A lake two blocks deep, with its surface where the floor was. */
    private static void lake(Scene scene) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-16, 0, -4), scene.floor.offset(16, 0, 16))) {
            scene.level.setBlock(
                    pos.below(2), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            scene.level.setBlock(
                    pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            scene.level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theCrescentCutsOnceOnEachWay(GameTestHelper helper) {
        Scene scene = new Scene(helper, 410);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = cast(scene, "severance");
        hold(scene, player, 0, 0, 6, 1, 190);
        scene.after(READY + 43, () -> scene.near(lost(player), 0, 0, "Only warned"));
        // 25 blocks out, 14 ticks at the end, and back.
        scene.after(READY + 72, () -> scene.near(lost(player), BLADE, 0.01, "Once on its way out"));
        scene.after(
                READY + 190,
                () -> {
                    scene.near(lost(player), 2 * BLADE, 0.01, "Once on its way back");
                    scene.check(boss.awake() == 0 && boss.loop().isEmpty(), "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void oneStepAsideForEachLineIsEnough(GameTestHelper helper) {
        Scene scene = new Scene(helper, 411);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = cast(scene, "severance");
        ServerPlayer stays = sturdy(scene, 0, 0);
        for (int i = 1; i < 90; i += 10) {
            scene.after(i, () -> scene.hit(boss, player, 1));
        }
        hold(scene, stays, 0, 0, 0, 1, 72);
        // The first line shows after 14 ticks. The second is aimed at wherever they are then.
        hold(scene, player, 4, 0, 6, 25, 72);
        hold(scene, player, -1, 0, 6, 76, 190);
        scene.after(
                READY + 72,
                () -> {
                    // So it did fly along the first line.
                    scene.near(lost(stays), BLADE, 0.01, "Who stayed on the line is cut");
                    scene.leave(stays);
                });
        scene.after(
                READY + 105, () -> scene.check(boss.awake() != 0, "It is still on its way back"));
        scene.after(
                READY + 190,
                () -> {
                    scene.near(lost(player), 0, 0, "Never cut");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theCrescentFollowsASlope(GameTestHelper helper) {
        Scene scene = new Scene(helper, 412);
        slope(scene);
        ServerPlayer player = sturdy(scene, 0, 8);
        cast(scene, "severance");
        hold(scene, player, 0, 6, 8, 1, 190);
        scene.after(
                READY + 190,
                () -> {
                    scene.near(lost(player), 2 * BLADE, 0.01, "Cut on the hill");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void eachRingBurnsOnceUnlessItIsJumped(GameTestHelper helper) {
        Scene scene = new Scene(helper, 413);
        ServerPlayer stands = sturdy(scene, 0, 6);
        ServerPlayer jumps = sturdy(scene, 5, 4);
        cast(scene, "judgment");
        hold(scene, stands, 0, 0, 6, 1, 200);
        hold(scene, jumps, 5, 1, 4, 1, 200);
        scene.after(READY + 38, () -> scene.near(lost(stands), 0, 0, "Only warned"));
        scene.after(
                READY + 200,
                () -> {
                    scene.near(lost(stands), 3 * RING, 0.01, "Each of three rings, once");
                    scene.near(lost(jumps), 0, 0, "Whoever is over them isn't hit");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void ringsClimbASlopeAndCrossWater(GameTestHelper helper) {
        Scene scene = new Scene(helper, 414);
        slope(scene);
        ServerPlayer hill = sturdy(scene, 0, 8);
        cast(scene, "judgment");
        hold(scene, hill, 0, 6, 8, 1, 200);
        Scene sea = new Scene(helper, 415);
        lake(sea);
        ServerPlayer swims = sturdy(sea, 0, 6);
        ServerPlayer above = sturdy(sea, 5, 6);
        cast(sea, "judgment");
        hold(sea, swims, 0, -1.2, 6, 1, 200);
        hold(sea, above, 5, 1, 6, 1, 200);
        scene.after(
                READY + 200,
                () -> {
                    scene.near(lost(hill), 3 * RING, 0.01, "Burnt on the hill");
                    scene.near(lost(swims), 3 * RING, 0.01, "Burnt while swimming");
                    scene.near(lost(above), 0, 0, "Not over the water");
                    sea.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void horsesHitTheLanesAndNotTheGaps(GameTestHelper helper) {
        Scene scene = new Scene(helper, 416);
        ServerPlayer lane = sturdy(scene, 0, 4);
        ServerPlayer gap = sturdy(scene, 3, 6);
        Boss boss = cast(scene, "cavalcade");
        // His target is whom the middle lane goes to.
        for (int i = 1; i < 90; i += 10) {
            scene.after(i, () -> scene.hit(boss, lane, 1));
        }
        hold(scene, lane, 0, 0, 4, 1, 170);
        hold(scene, gap, 3, 0, 6, 1, 170);
        scene.after(READY + 37, () -> scene.near(lost(lane), 0, 0, "Only warned"));
        scene.after(
                READY + 170,
                () -> {
                    scene.near(lost(lane), HORSE, 0.01, "Ridden down once");
                    scene.near(lost(gap), 0, 0, "Safe in the gap");
                    scene.check(boss.awake() == 0, "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void horsesRunUphillAndOverWater(GameTestHelper helper) {
        Scene scene = new Scene(helper, 417);
        slope(scene);
        ServerPlayer hill = sturdy(scene, 0, 8);
        cast(scene, "cavalcade");
        hold(scene, hill, 0, 6, 8, 1, 170);
        Scene sea = new Scene(helper, 418);
        lake(sea);
        ServerPlayer swims = sturdy(sea, 0, 6);
        cast(sea, "cavalcade");
        hold(sea, swims, 0, -1.2, 6, 1, 170);
        scene.after(
                READY + 170,
                () -> {
                    scene.near(lost(hill), HORSE, 0.01, "Ridden down on the hill");
                    scene.near(lost(swims), HORSE, 0.01, "And in the water");
                    sea.end();
                    scene.end();
                });
    }
}
