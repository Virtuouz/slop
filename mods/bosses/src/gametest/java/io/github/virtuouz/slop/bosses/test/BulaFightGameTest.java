package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.bula.GazeAttack;
import io.github.virtuouz.slop.bosses.bula.VortexAttack;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bula's attacks: that they warn, hit whoever ignores that, and can be beaten. */
public final class BulaFightGameTest implements FabricGameTest {
    private static final int READY = 90;
    private static final GazeAttack.Numbers GAZE = GazeAttack.Numbers.USUAL;
    private static final VortexAttack.Numbers VORTEX = VortexAttack.Numbers.USUAL;

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** He only attacks when told to, and stays where he is. */
    private static Boss bula(Scene scene) {
        return scene.still("bula", 0, -14);
    }

    private static void cast(Scene scene, Boss boss, String attack) {
        String problem = boss.attacks().cast(attack);
        scene.check(problem == null, "He begins " + attack + ": " + problem);
    }

    private static List<AttackEffect> spells(Scene scene) {
        return scene.level.getEntitiesOfClass(
                AttackEffect.class, new AABB(scene.floor).inflate(60));
    }

    private static int pulls(Scene scene) {
        return ForceFields.near(scene.level, scene.spot(0, 0), 60).size();
    }

    private static double lost(ServerPlayer player) {
        return player.getMaxHealth() - player.getHealth();
    }

    /** Health enough to count every hit. */
    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theGazeWarnsThenBurnsWhoStaysInIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 400);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = bula(scene);
        int warn = READY + ticks(GAZE.warnSeconds());
        scene.after(
                READY,
                () -> {
                    cast(scene, boss, "gaze");
                    scene.check(Bula.isAwake(boss, Instrument.EYE), "The eye wakes at once");
                });
        scene.after(
                warn - 1,
                () -> {
                    scene.near(lost(player), 0, 0, "Only warned");
                    scene.near(spells(scene).size(), 1, 0, "The ray shows");
                    scene.check(
                            spells(scene).get(0).distanceTo(player) > 5, "It stands beside them");
                });
        // It has 9 blocks to go, and hits after its free moment.
        scene.after(
                warn + 60,
                () -> scene.check(lost(player) >= GAZE.damage(), "Burnt: " + lost(player)));
        scene.after(
                warn + ticks(GAZE.seconds()) + 60,
                () -> {
                    scene.check(spells(scene).isEmpty(), "The ray is gone");
                    scene.check(!Bula.isAwake(boss, Instrument.EYE), "The eye sleeps again");
                    scene.check(boss.loop().isEmpty(), "He stands as usual");
                    scene.end();
                });
    }

    /** Someone who runs straight through it as it comes, at a sprint. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoRunsThroughTheGazeIsNotHurt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 401);
        ServerPlayer player = sturdy(scene, 0, 4);
        Boss boss = bula(scene);
        int warn = READY + ticks(GAZE.warnSeconds());
        boolean[] through = new boolean[1];
        double[] way = new double[1];
        scene.after(READY, () -> cast(scene, boss, "gaze"));
        for (int i = 1; i <= 45; i++) {
            scene.after(
                    warn + i,
                    () -> {
                        Vec3 ray = spells(scene).get(0).position();
                        double side = ray.x - player.getX();
                        if (way[0] == 0 && Math.abs(side) < 5) {
                            way[0] = Math.signum(side);
                        }
                        scene.move(player, player.position().add(way[0] * 0.28, 0, 0));
                        through[0] |= way[0] != 0 && side * way[0] < -2;
                    });
        }
        scene.after(
                warn + 46,
                () -> {
                    scene.check(through[0], "They passed through it");
                    scene.near(lost(player), 0, 0, "Unhurt");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aWallStopsTheGazeAndLeavesDoNot(GameTestHelper helper) {
        Scene scene = new Scene(helper, 402);
        ServerPlayer behind = sturdy(scene, 0, 6);
        Boss boss = bula(scene);
        Scene other = new Scene(helper, 403);
        ServerPlayer under = sturdy(other, 0, 6);
        Boss second = bula(other);
        BlockPos.betweenClosed(scene.floor.offset(-16, 1, 4), scene.floor.offset(16, 9, 4))
                .forEach(pos ->
                        scene.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        BlockPos.betweenClosed(other.floor.offset(-16, 4, 0), other.floor.offset(16, 5, 12))
                .forEach(pos ->
                        other.level.setBlockAndUpdate(
                                pos,
                                Blocks.OAK_LEAVES
                                        .defaultBlockState()
                                        .setValue(LeavesBlock.PERSISTENT, true)));
        scene.after(
                READY,
                () -> {
                    cast(scene, boss, "gaze");
                    cast(other, second, "gaze");
                });
        scene.after(
                READY + ticks(GAZE.warnSeconds()) + 70,
                () -> {
                    scene.near(lost(behind), 0, 0, "Safe behind the wall");
                    scene.check(lost(under) > 0, "Leaves are no shelter");
                    other.end();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void theVortexPullsAndBursts(GameTestHelper helper) {
        Scene scene = new Scene(helper, 404);
        ServerPlayer middle = sturdy(scene, 0, 6);
        ServerPlayer edge = sturdy(scene, 6, 6);
        ServerPlayer out = sturdy(scene, 7.5, 6);
        Boss boss = bula(scene);
        int warn = READY + ticks(VORTEX.warnSeconds());
        int burst = warn + ticks(VORTEX.pullSeconds());
        // The burst goes where his target stood, so that has to be the one in the middle.
        for (int i = 1; i < 90; i += 10) {
            scene.after(i, () -> scene.hit(boss, middle, 1));
        }
        scene.after(
                READY,
                () -> {
                    scene.check(boss.getTarget() == middle, "He is after the one in the middle");
                    cast(scene, boss, "vortex");
                    scene.check(Bula.isAwake(boss, Instrument.STAFF), "The staff wakes");
                });
        scene.after(
                warn + 5,
                () -> {
                    scene.near(pulls(scene), 1, 0, "It pulls");
                    scene.near(lost(middle), 0, 0, "But doesn't hurt");
                });
        // The test's players don't walk, so they are put where they are to be hit.
        scene.after(
                burst - 1,
                () -> {
                    scene.move(middle, scene.spot(0, 6));
                    scene.move(edge, scene.spot(6, 6));
                    scene.move(out, scene.spot(7.5, 6));
                });
        scene.after(
                burst + 1,
                () -> {
                    scene.near(lost(middle), VORTEX.damage(), 0.6, "All of it in the middle");
                    double share = 6 / VORTEX.burstRadius();
                    scene.near(
                            lost(edge),
                            VORTEX.damage() + (VORTEX.edgeDamage() - VORTEX.damage()) * share,
                            0.6,
                            "Less at the edge");
                    scene.near(lost(out), 0, 0, "Nothing outside the rim");
                    scene.near(pulls(scene), 0, 0, "The pull is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void anAttackEndsWithHisWeaknessAndDeath(GameTestHelper helper) {
        Scene scene = new Scene(helper, 405);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = bula(scene);
        int pulling = ticks(VORTEX.warnSeconds()) + 5;
        scene.after(READY, () -> cast(scene, boss, "vortex"));
        scene.after(
                READY + pulling,
                () -> {
                    boss.expose(20);
                    scene.near(pulls(scene), 0, 0, "Nothing pulls any more");
                    scene.check(boss.awake() == 0, "Nothing is awake");
                    scene.check(boss.attacks().cast("gaze") != null, "Weak, he can't attack");
                });
        scene.after(
                READY + pulling + 2,
                () -> scene.check(spells(scene).isEmpty(), "Its spiral is gone"));
        scene.after(READY + pulling + 25, () -> cast(scene, boss, "vortex"));
        scene.after(READY + 2 * pulling + 25, () -> scene.hit(boss, player, 1_000_000));
        scene.after(
                READY + 2 * pulling + 27,
                () -> {
                    scene.check(boss.isDeadOrDying(), "Dead");
                    scene.near(pulls(scene), 0, 0, "The pull died with him");
                    scene.check(spells(scene).isEmpty(), "And the spiral");
                    scene.near(lost(player), 0, 0, "It never burst");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void aRestartBreaksAnAttackOffCleanly(GameTestHelper helper) {
        Scene scene = new Scene(helper, 406);
        sturdy(scene, 0, 6);
        Boss boss = bula(scene);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        scene.after(READY, () -> cast(scene, boss, "gaze"));
        scene.after(
                READY + ticks(GAZE.warnSeconds()) + 5,
                () -> {
                    boss.saveWithoutId(saved);
                    boss.discard();
                    back[0] = Bosses.type("bula").create(scene.level);
                    back[0].load(saved);
                    scene.keep(back[0]);
                    scene.level.addFreshEntity(back[0]);
                });
        scene.after(
                READY + ticks(GAZE.warnSeconds()) + 10,
                () -> {
                    scene.check(spells(scene).isEmpty(), "No ray without him");
                    scene.check(back[0].loop().isEmpty(), "He doesn't stare on");
                    scene.check(back[0].awake() == 0, "The eye sleeps");
                    cast(scene, back[0], "gaze");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void theLandIsFoundUnderTreesAndOverWater(GameTestHelper helper) {
        Scene scene = new Scene(helper, 407);
        BlockPos floor = scene.floor;
        double top = floor.getY() + 1;
        scene.level.setBlockAndUpdate(floor.offset(2, 1, 0), Blocks.OAK_LOG.defaultBlockState());
        scene.level.setBlockAndUpdate(floor.offset(4, 1, 0), Blocks.STONE.defaultBlockState());
        scene.level.setBlockAndUpdate(floor.offset(6, 1, 0), Blocks.WATER.defaultBlockState());
        Vec3 at = scene.spot(0.5, 0.5);
        scene.near(height(scene, at, 0), top, 0.01, "Plain ground");
        scene.near(height(scene, at, 2), top, 0.01, "Under a tree");
        scene.near(height(scene, at, 4), top + 1, 0.01, "On a step");
        scene.near(height(scene, at, 6), top + 0.9, 0.15, "On the water");
        scene.check(Double.isNaN(height(scene, at, 60)), "None beyond the edge");
        scene.end();
    }

    private static double height(Scene scene, Vec3 from, double x) {
        return Terrain.height(scene.level, from.x + x, from.z, from.y);
    }
}
