package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Target;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Whom a player with a slow line strikes, and where. */
public final class PastGameTest implements FabricGameTest {
    private static final Vec3 HERO = new Vec3(3.5, 2, 1);
    private static final Vec3 THERE = new Vec3(1.5, 2, 4);
    private static final double PACE = 0.2;

    /** Eight ticks to the side at an even pace, seen by a player with this delay. */
    private static void seen(
            GameTestHelper helper, Entity walker, int milliseconds, int back, Runnable halfway) {
        Line line = new Line(helper, HERO, 0, false, (l, tick) -> {});
        Line.latency(line.player, milliseconds);
        List<Vec3> way = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            int tick = i;
            helper.runAfterDelay(
                    i,
                    () -> {
                        if (tick == 7) {
                            halfway.run();
                        }
                        Vec3 before = walker.position();
                        walker.setPos(before.add(PACE, 0, 0));
                        walker.xo = before.x;
                        walker.yo = before.y;
                        walker.zo = before.z;
                        way.add(walker.position());
                        Past.look(line.player, helper.getLevel().getServer().getTickCount());
                        Line.latency(line.player, milliseconds);
                        if (tick == 8) {
                            Target target = Past.target(line.player, walker);
                            Vec3 to = target.to().getBottomCenter();
                            Vec3 from = target.from().getBottomCenter();
                            line.close();
                            walker.discard();
                            Vec3 should = way.get(7 - back);
                            helper.assertTrue(
                                    to.distanceTo(should) < 1.0E-4,
                                    "It is struck at " + to + ", not " + should);
                            helper.assertTrue(
                                    Math.abs(to.x - from.x - PACE) < 1.0E-4,
                                    "It came from " + from);
                            helper.succeed();
                        }
                    });
        }
    }

    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type) {
        T mob = helper.spawnWithNoFreeWill(type, THERE);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setSilent(true);
        return mob;
    }

    private static void creature(GameTestHelper helper, int milliseconds, int back) {
        seen(helper, still(helper, EntityType.HUSK), milliseconds, back, () -> {});
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutDelayItIsWhereItIs(GameTestHelper helper) {
        creature(helper, 0, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itIsStruckWhereItWasSeen(GameTestHelper helper) {
        creature(helper, 100, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void neverFurtherBackThanFourTicks(GameTestHelper helper) {
        creature(helper, 2000, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBossIsWhereItIs(GameTestHelper helper) {
        seen(helper, still(helper, EntityType.WITHER), 200, 0, () -> {});
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherPlayerIsWhereTheyAre(GameTestHelper helper) {
        Line other = new Line(helper, THERE, 0, false, (l, tick) -> {});
        other.pause();
        LivingEntity body = other.player;
        helper.runAfterDelay(9, other::close);
        seen(helper, body, 200, 0, () -> {});
    }

    /** Four ticks ago a wall stood there, which is gone since. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void notThroughAWallThatStoodThere(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 6; y++) {
                helper.setBlock(new BlockPos(x, y, 2), Blocks.STONE);
            }
        }
        // It was in sight in the last two ticks only, and one of them is where it came from.
        seen(
                helper,
                still(helper, EntityType.HUSK),
                200,
                0,
                () -> {
                    for (int x = 0; x < 8; x++) {
                        for (int y = 2; y < 6; y++) {
                            helper.setBlock(new BlockPos(x, y, 2), Blocks.AIR);
                        }
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlySoManyAreRemembered(GameTestHelper helper) {
        Line line = new Line(helper, HERO, 0, false, (l, tick) -> {});
        Line.latency(line.player, 200);
        List<Mob> crowd = new ArrayList<>();
        for (int i = 0; i < Past.MOST_CREATURES + 10; i++) {
            crowd.add(still(helper, EntityType.HUSK));
        }
        int now = helper.getLevel().getServer().getTickCount();
        Past.look(line.player, now);
        int many = Past.size(line.player);
        crowd.forEach(Entity::discard);
        Past.look(line.player, now + 1);
        int none = Past.size(line.player);
        line.close();
        helper.assertTrue(many == Past.MOST_CREATURES, many + " are remembered");
        helper.assertTrue(none == 0, none + " are still remembered");
        helper.succeed();
    }
}
