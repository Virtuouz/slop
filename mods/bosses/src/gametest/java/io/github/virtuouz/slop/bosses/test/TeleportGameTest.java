package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.morwenna.DanceSettings;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaBehavior;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaConfig;
import io.github.virtuouz.slop.bosses.morwenna.NunSettings;
import io.github.virtuouz.slop.bosses.morwenna.TeleportSettings;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Morwenna sinks into her pool and rises elsewhere. */
public final class TeleportGameTest implements FabricGameTest {
    // Down, gone and up: 16, 12 and 20 ticks.
    private static final int GONE = 16;
    private static final int BACK = 28;
    private static final int DONE = 48;

    /** A still Morwenna who doesn't dance, and only leaves as soon as the settings here say. */
    private static Boss morwenna(Scene scene, double x, double z, double closeSeconds) {
        Boss boss = scene.still("morwenna", x, z);
        quiet(boss, closeSeconds);
        return boss;
    }

    private static void quiet(Boss boss, double closeSeconds) {
        DanceSettings d = DanceSettings.DEFAULT;
        TeleportSettings t = TeleportSettings.DEFAULT;
        ((MorwennaBehavior) boss.behavior())
                .setConfig(
                        new MorwennaConfig(
                                new DanceSettings(
                                        d.beatSeconds(),
                                        d.fastBeatSeconds(),
                                        d.seconds(),
                                        600,
                                        d.pauseSeconds(),
                                        d.recoverySeconds(),
                                        d.range(),
                                        d.swayDegrees(),
                                        d.ringRadius(),
                                        d.ringPillars(),
                                        d.pillar()),
                                new TeleportSettings(
                                        t.downSeconds(),
                                        t.goneSeconds(),
                                        t.upSeconds(),
                                        t.pauseSeconds(),
                                        t.closeRange(),
                                        closeSeconds,
                                        t.closeDamageShare(),
                                        t.minDistance(),
                                        t.maxDistance(),
                                        t.arenaRadius(),
                                        t.poolSeconds(),
                                        t.poolRadius(),
                                        t.poolDamage(),
                                        t.decoys(),
                                        t.answerRadius(),
                                        t.answerPauseSeconds()),
                                NunSettings.DEFAULT));
    }

    private static boolean teleport(Scene scene, Boss boss, ServerPlayer... players) {
        // Without waiting for her to notice them.
        for (ServerPlayer player : players) {
            boss.fight().join(player.getUUID(), scene.level.getGameTime());
        }
        return boss.behavior().perform(boss, "teleport");
    }

    private static double across(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistance();
    }

    private static List<BossProp> props(Scene scene) {
        return scene.level.getEntitiesOfClass(BossProp.class, new AABB(scene.floor).inflate(40));
    }

    private static List<BossProp> pools(Scene scene) {
        return props(scene).stream().filter(prop -> prop.look().equals("pool")).toList();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void sheSinksAndRisesAwayFromAllPlayers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 160);
        ServerPlayer first = scene.player(-3, 4);
        ServerPlayer second = scene.player(3, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        Vec3 start = boss.position();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(teleport(scene, boss, first, second), "Starts");
                    scene.check(boss.animation().equals("sink"), "Sinks");
                    scene.check(!boss.behavior().perform(boss, "dance"), "Nothing else now");
                });
        scene.after(
                Scene.ARRIVED + 8,
                () -> {
                    float health = boss.getHealth();
                    scene.hit(boss, first, 20);
                    scene.check(boss.getHealth() < health, "Can be hit while sinking");
                });
        scene.after(
                Scene.ARRIVED + GONE + 3,
                () -> {
                    float health = boss.getHealth();
                    scene.check(boss.isGone(), "Gone");
                    scene.hit(boss, first, 20);
                    scene.near(boss.getHealth(), health, 0.01, "Nothing hurts her now");
                    scene.check(boss.bossBar() != null, "Her bar stays");
                    scene.check(boss.getTarget() != null, "And her target");
                });
        scene.after(
                Scene.ARRIVED + BACK + 3,
                () -> {
                    scene.check(!boss.isGone(), "Back");
                    scene.check(boss.animation().equals("rise"), "Rises");
                    double nearest =
                            Math.min(
                                    across(boss.position(), first.position()),
                                    across(boss.position(), second.position()));
                    scene.check(nearest >= 9.9 && nearest <= 16.1, "Away: " + nearest);
                    scene.check(across(boss.position(), start) <= 24, "In her arena");
                    scene.check(pools(scene).size() == 1, "The old pool: " + pools(scene));
                    scene.check(props(scene).size() > 1, "With hands in it");
                });
        scene.after(
                Scene.ARRIVED + 130,
                () -> {
                    scene.check(props(scene).isEmpty(), "The pool closes");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theOldPoolHoldsAndHurts(GameTestHelper helper) {
        Scene scene = new Scene(helper, 161);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = morwenna(scene, 0, 0, 600);
        Vec3 start = boss.position();
        scene.after(Scene.ARRIVED, () -> scene.check(teleport(scene, boss, player), "Starts"));
        scene.after(Scene.ARRIVED + GONE + 2, () -> scene.move(player, start.add(1, 0, 0)));
        scene.after(
                Scene.ARRIVED + GONE + 30,
                () -> {
                    scene.check(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Held");
                    scene.check(player.getHealth() < player.getMaxHealth(), "Hurt");
                    player.setHealth(1);
                    player.invulnerableTime = 0;
                });
        scene.after(
                Scene.ARRIVED + GONE + 55,
                () -> {
                    scene.check(player.isDeadOrDying(), "Drowned");
                    String message =
                            player.getLastDamageSource()
                                    .getLocalizedDeathMessage(player)
                                    .getContents()
                                    .toString();
                    scene.check(message.contains("slop_bosses.drowned_hands"), message);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void sheStaysWithoutASafePlace(GameTestHelper helper) {
        Scene scene = new Scene(helper, 162);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        // Lava all round a small island.
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-24, 0, -24), scene.floor.offset(24, 0, 24))) {
            BlockPos from = pos.subtract(scene.floor);
            if (from.getX() * from.getX() + from.getZ() * from.getZ() > 49) {
                scene.level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2);
            }
        }
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(!teleport(scene, boss, player), "Nowhere to go");
                    scene.check(boss.animation().isEmpty(), "She stays up");
                    scene.end();
                });
    }

    /** Raised lines across the floor, every fifth block, outside the middle. */
    private static void stripes(Scene scene, int height) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-24, 1, -24), scene.floor.offset(24, height, 24))) {
            BlockPos from = pos.subtract(scene.floor);
            if (from.getX() * from.getX() + from.getZ() * from.getZ() > 36
                    && Math.floorMod(from.getX(), 5) == 0) {
                scene.level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 2);
            }
        }
    }

    private static void uneven(GameTestHelper helper, int number, int height) {
        Scene scene = new Scene(helper, number);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        stripes(scene, height);
        scene.after(
                Scene.ARRIVED,
                () -> scene.check(teleport(scene, boss, player), "Finds a narrower place"));
        scene.after(
                Scene.ARRIVED + BACK + 3,
                () -> {
                    scene.check(boss.hiddenBones().contains("pool"), "Her own pool is too wide");
                    // The old one, and the small one under her.
                    scene.check(pools(scene).size() == 2, "Pools: " + pools(scene).size());
                    BossProp under =
                            pools(scene).stream()
                                    .filter(pool -> across(pool.position(), boss.position()) < 0.5)
                                    .findFirst()
                                    .orElseThrow(() -> new AssertionError("None under her"));
                    scene.check(under.size() < boss.getScale(), "Smaller: " + under.size());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void stepsOfOneBlockLeaveHerANarrowerPlace(GameTestHelper helper) {
        uneven(helper, 168, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void soDoStepsOfTwoBlocks(GameTestHelper helper) {
        uneven(helper, 169, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void withNowhereToGoPillarsCloseAroundHer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 170);
        ServerPlayer player = scene.player(0, 2.5);
        Boss boss = morwenna(scene, 0, 0, 1);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-24, 0, -24), scene.floor.offset(24, 0, 24))) {
            BlockPos from = pos.subtract(scene.floor);
            if (from.getX() * from.getX() + from.getZ() * from.getZ() > 49) {
                scene.level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 2);
            }
        }
        Vec3 start = boss.position();
        scene.after(
                Scene.ARRIVED,
                () -> boss.fight().join(player.getUUID(), scene.level.getGameTime()));
        scene.after(
                Scene.ARRIVED + 80,
                () -> {
                    scene.check(across(boss.position(), start) < 0.1, "Stays");
                    scene.check(player.getHealth() < player.getMaxHealth(), "Not safe by her");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void sheLeavesThoseWhoStayClose(GameTestHelper helper) {
        Scene scene = new Scene(helper, 163);
        ServerPlayer player = scene.player(0, 4);
        player.setInvulnerable(true);
        Boss boss = morwenna(scene, 0, 0, 2);
        Vec3 start = boss.position();
        scene.after(
                Scene.ARRIVED + 30,
                () -> scene.check(across(boss.position(), start) < 1, "Not at once"));
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(across(boss.position(), player.position()) >= 9.9, "Left");
                    // Close again at once, but she doesn't leave so soon.
                    scene.move(player, boss.position().add(3, 0, 0));
                });
        Vec3[] there = new Vec3[1];
        scene.after(Scene.ARRIVED + 101, () -> there[0] = boss.position());
        scene.after(
                Scene.ARRIVED + 200,
                () -> {
                    scene.check(across(boss.position(), there[0]) < 1, "A pause");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void neverAsAWayOutOfTheWeakState(GameTestHelper helper) {
        Scene scene = new Scene(helper, 164);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        Vec3 start = boss.position();
        scene.after(Scene.ARRIVED, () -> scene.check(teleport(scene, boss, player), "Starts"));
        scene.after(Scene.ARRIVED + 8, () -> boss.expose(60));
        scene.after(
                Scene.ARRIVED + 40,
                () -> {
                    scene.check(boss.isWeak() && !boss.isGone(), "Kneels where she was");
                    scene.check(across(boss.position(), start) < 0.1, "Not moved");
                    scene.check(!teleport(scene, boss, player), "And can't leave");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void sheDiesInTheMiddle(GameTestHelper helper) {
        Scene scene = new Scene(helper, 165);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        scene.after(Scene.ARRIVED, () -> teleport(scene, boss, player));
        scene.after(
                Scene.ARRIVED + GONE + 3,
                () -> {
                    // Only what gets past everything, as the command does.
                    boss.kill();
                    scene.check(boss.isDeadOrDying() && !boss.isGone(), "Dies where she was to");
                    scene.check(props(scene).isEmpty(), "Nothing left: " + props(scene));
                });
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(boss.isRemoved(), "Gone for good");
                    scene.check(props(scene).isEmpty(), "No pool: " + props(scene));
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aRestartWhileGoneBringsHerUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 166);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        CompoundTag saved = new CompoundTag();
        Vec3[] went = new Vec3[1];
        Boss[] back = new Boss[1];
        scene.after(Scene.ARRIVED, () -> teleport(scene, boss, player));
        scene.after(
                Scene.ARRIVED + GONE + 3,
                () -> {
                    went[0] = boss.position();
                    boss.saveWithoutId(saved);
                    boss.discard();
                });
        scene.after(
                Scene.ARRIVED + GONE + 6,
                () -> {
                    back[0] = Bosses.type("morwenna").create(scene.level);
                    back[0].load(saved);
                    back[0].setNoAi(true);
                    quiet(back[0], 600);
                    scene.level.addFreshEntity(back[0]);
                    scene.keep(back[0]);
                    scene.check(back[0].isGone(), "Still gone");
                });
        scene.after(
                Scene.ARRIVED + BACK + 8,
                () -> {
                    scene.check(!back[0].isGone(), "Back");
                    scene.check(back[0].animation().equals("rise"), "Rises");
                    scene.check(across(back[0].position(), went[0]) < 0.1, "Where she went");
                    scene.check(pools(scene).size() == 1, "The old pool again: " + pools(scene));
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void lateInTheFightSeveralPoolsOpen(GameTestHelper helper) {
        Scene scene = new Scene(helper, 167);
        ServerPlayer player = scene.player(0, 4);
        Boss boss = morwenna(scene, 0, 0, 600);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.setHealth(boss.getMaxHealth() * 0.2F);
                });
        scene.after(Scene.ARRIVED + 40, () -> scene.check(teleport(scene, boss, player), "Starts"));
        scene.after(
                Scene.ARRIVED + 40 + BACK + 3,
                () -> {
                    // The old one and two more.
                    scene.check(pools(scene).size() == 3, "Pools: " + pools(scene).size());
                    scene.end();
                });
    }
}
