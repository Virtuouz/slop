package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Unstrung skull of a king at his real, giant sizes. */
public final class SkullGameTest implements FabricGameTest {
    // Arenas of this class start here, clear of the other classes'.
    private static final int ARENAS = 300;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "skull_netherite")
    public void aNetheriteSkullIsHitWhereItIsSeen(GameTestHelper helper) {
        hitWhereSeen(helper, Tier.NETHERITE, ARENAS, 2.2, 5.5, 1.2, 1.6);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "skull_star")
    public void aNetherStarSkullIsHitWhereItIsSeen(GameTestHelper helper) {
        hitWhereSeen(helper, Tier.NETHER_STAR, ARENAS + 1, 3.4, 8.4, 1.6, 2);
    }

    private static void hitWhereSeen(
            GameTestHelper helper,
            Tier tier,
            int number,
            double width,
            double height,
            double least,
            double most) {
        Arena arena = Arena.at(helper.getLevel(), number, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.get(2), tier, 0, 0);
        // It stays where it is, so that it can be shot at.
        boss.setNoAi(true);
        helper.runAtTickTime(
                5,
                () -> {
                    near(helper, height, boss.getBbHeight(), "a giant");
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "starts");
                });
        float[] health = {0};
        helper.runAtTickTime(
                40,
                () -> {
                    double tall = boss.getBbHeight();
                    near(helper, 1.99 * boss.getScale(), tall, "the box of what is shown");
                    helper.assertTrue(tall >= least && tall <= most, "a fleeing head: " + tall);
                    near(helper, tall * 0.8, boss.getBbWidth(), "as wide as it looks");
                    // What players without the mod can hit.
                    List<Entity> proxies =
                            boss.getPassengers().stream().filter(HitProxy::is).toList();
                    same(helper, 1, proxies.size(), "one stand-in");
                    var box = proxies.getFirst().getBoundingBox();
                    near(helper, boss.getBbWidth(), box.getXsize(), "stand-in width");
                    near(helper, boss.getBoundingBox().minY, box.minY, "stand-in foot");
                    near(helper, boss.getBoundingBox().maxY, box.maxY, "stand-in top");
                    // Leaves in the skull's way, and no box of its own: neither may change.
                    arena.fill(0, 2, 0, 0, 2, 0, Blocks.OAK_LEAVES);
                    Sizes.forget(boss);
                    health[0] = boss.getHealth();
                    shoot(arena, 3.5);
                });
        helper.runAtTickTime(
                55,
                () -> {
                    near(helper, health[0], boss.getHealth(), "nothing where the giant was");
                    arena.fill(0, 2, 0, 0, 2, 1, Blocks.AIR);
                    boss.invulnerableTime = 0;
                    shoot(arena, 0.6);
                    arena.fill(0, 3, 0, 0, 3, 0, Blocks.OAK_LEAVES);
                });
        helper.runAtTickTime(
                65, () -> helper.assertTrue(boss.getHealth() < health[0], "the skull is hit"));
        helper.runAtTickTime(
                170,
                () -> {
                    helper.assertTrue(boss.getBbHeight() <= most, "still a skull");
                    near(helper, 0, Sizes.width(boss), "not grown back");
                    arena.fill(0, 3, 0, 0, 3, 0, Blocks.AIR);
                });
        helper.runAtTickTime(
                260,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    near(helper, height, boss.getBbHeight(), "full height");
                    near(helper, width, boss.getBbWidth(), "full width");
                    helper.assertTrue(
                            boss.getPassengers().stream().anyMatch(HitProxy::is),
                            "the giant's stand-ins");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    /** An arrow through the middle of the arena, this far above its floor. */
    private static void shoot(Arena arena, double up) {
        Vec3 from = arena.spot(0, 4).add(0, up, 0);
        Arrow arrow =
                new Arrow(arena.level(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        arrow.shoot(0, 0, -1, 2, 0);
        arena.level().addFreshEntity(arrow);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "skull_cave")
    public void inALowCaveTheSkullRunsAndTheKingBreaksOut(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 2, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.get(2), Tier.NETHERITE, 0, 0);
        helper.runAtTickTime(5, () -> Behaviors.startMove(boss, "vulnerable"));
        // Down comes the roof, far too low for him anywhere the skull can get to.
        helper.runAtTickTime(40, () -> arena.fill(-22, 4, -22, 22, 4, 22, Blocks.STONE));
        Vec3[] last = {null};
        double[] walked = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 45 || helper.getTick() > 175) {
                return;
            }
            if (last[0] != null) {
                walked[0] += boss.position().distanceTo(last[0]);
            }
            last[0] = boss.position();
        });
        helper.runAtTickTime(
                280,
                () -> {
                    helper.assertTrue(walked[0] > 5, "froze: " + walked[0]);
                    near(helper, 5.5, boss.getBbHeight(), "full height");
                    helper.assertTrue(arena.level().noCollision(boss), "stuck: " + boss.position());
                    helper.assertTrue(
                            arena.level().getBlockState(boss.blockPosition().above(3)).isAir(),
                            "through the roof");
                    arena.close(boss);
                    helper.succeed();
                });
    }
}
