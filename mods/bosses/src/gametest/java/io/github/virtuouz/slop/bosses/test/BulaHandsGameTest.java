package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.bula.BulaAttacks;
import io.github.virtuouz.slop.bosses.bula.BulaWanders;
import io.github.virtuouz.slop.bosses.config.WanderSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What Bula throws and grows, his skulls, flowers and stars, and the hand he strikes with. */
public final class BulaHandsGameTest implements FabricGameTest {
    private static final int READY = 90;
    private static final double SKULL = 15;
    private static final double BITE = 14;
    private static final double STAR = 24;
    private static final double SLAM = 40;
    private static final double DUST = 14;
    private static final double SWEEP = 30;
    private static final int GLOW_TICKS = 12;
    private static final long SEED = 231;

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    private static double lost(ServerPlayer player) {
        return player.getMaxHealth() - player.getHealth();
    }

    private static Boss cast(Scene scene, String attack) {
        Boss boss = scene.still("bula", 0, -14);
        // Where flowers grow and stars fall is up to chance: always the same places.
        boss.getRandom().setSeed(SEED);
        scene.after(READY, () -> begin(scene, boss, attack));
        return boss;
    }

    private static void begin(Scene scene, Boss boss, String attack) {
        String problem = boss.attacks().cast(attack);
        scene.check(problem == null, "He begins " + attack + ": " + problem);
    }

    private static List<AttackEffect> shown(Scene scene, ResourceLocation kind) {
        return scene.level.getEntitiesOfClass(
                AttackEffect.class,
                new AABB(scene.floor).inflate(40),
                effect -> effect.isKind(kind));
    }

    private static void hold(
            Scene scene, ServerPlayer player, double x, double y, double z, int from, int to) {
        for (int i = from; i <= to; i++) {
            scene.after(READY + i, () -> scene.move(player, scene.spot(x, z).add(0, y, 0)));
        }
    }

    private static boolean strike(Scene scene, AttackEffect effect, ServerPlayer by, float amount) {
        return effect.hurt(scene.level.damageSources().playerAttack(by), amount);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aSkullGlowsBeforeItBites(GameTestHelper helper) {
        Scene scene = new Scene(helper, 450);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = cast(scene, "procession");
        hold(scene, player, 0, 0, 6, 1, 240);
        int[] glowing = new int[1];
        boolean[] bitten = new boolean[1];
        for (int i = 1; i <= 240; i++) {
            scene.after(
                    READY + i,
                    () -> {
                        if (!bitten[0] && lost(player) > 0) {
                            bitten[0] = true;
                            scene.check(glowing[0] >= GLOW_TICKS - 1, "Glowed: " + glowing[0]);
                        }
                        if (shown(scene, BulaAttacks.SKULL).stream()
                                .anyMatch(skull -> skull.stage() == 1)) {
                            glowing[0]++;
                        }
                    });
        }
        scene.after(
                READY + 60,
                () ->
                        scene.near(
                                shown(scene, BulaAttacks.SKULL).size(),
                                2,
                                0,
                                "Two for one player"));
        scene.after(
                READY + 245,
                () -> {
                    scene.check(lost(player) >= SKULL, "Bitten: " + lost(player));
                    scene.check(lost(player) <= 2 * SKULL, "Each once: " + lost(player));
                    scene.check(shown(scene, BulaAttacks.SKULL).isEmpty(), "All are gone");
                    scene.check(boss.awake() == 0, "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void oneBlowBreaksASkull(GameTestHelper helper) {
        Scene scene = new Scene(helper, 451);
        ServerPlayer player = sturdy(scene, 0, 16);
        Boss boss = cast(scene, "procession");
        hold(scene, player, 0, 0, 16, 1, 120);
        scene.after(
                READY + 40,
                () -> {
                    List<AttackEffect> skulls = shown(scene, BulaAttacks.SKULL);
                    scene.near(skulls.size(), 2, 0, "Skulls");
                    float before = boss.getHealth();
                    for (AttackEffect skull : skulls) {
                        scene.check(strike(scene, skull, player, 1), "A weak blow counts");
                        scene.check(!strike(scene, skull, player, 1), "It is broken now");
                    }
                    scene.check(boss.getHealth() < before, "It goes through to him");
                });
        scene.after(
                READY + 120,
                () -> {
                    scene.check(shown(scene, BulaAttacks.SKULL).isEmpty(), "None is left");
                    scene.near(lost(player), 0, 0, "Unhurt");
                    scene.check(boss.awake() == 0, "So it is over early");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aFlowerBitesWhoStepsCloseAndHoldsThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 452);
        ServerPlayer near = sturdy(scene, 0, 6);
        ServerPlayer past = sturdy(scene, 1, 6);
        ServerPlayer cuts = sturdy(scene, -1, 6);
        Boss boss = cast(scene, "garden");
        double usual = near.getAttributeValue(Attributes.MOVEMENT_SPEED);
        AttackEffect[] flowers = new AttackEffect[3];
        scene.after(
                READY + 72,
                () -> {
                    List<AttackEffect> all = shown(scene, BulaAttacks.FLOWER);
                    scene.check(all.size() >= 3, "Flowers: " + all.size());
                    for (int i = 0; i < 3; i++) {
                        flowers[i] = all.get(i);
                    }
                    scene.near(lost(near) + lost(past) + lost(cuts), 0, 0, "Nobody is bitten yet");
                    scene.move(near, flowers[0].position().add(0.5, 0, 0));
                    // Between two of them there is always room.
                    scene.move(past, flowers[1].position().add(1.6, 0, 0));
                    scene.check(strike(scene, flowers[2], cuts, 1), "It can be cut");
                    scene.move(cuts, flowers[2].position());
                });
        scene.after(READY + 78, () -> scene.near(lost(near), 0, 0, "It closes first"));
        scene.after(
                READY + 86,
                () -> {
                    scene.near(lost(near), BITE, 0.01, "Bitten");
                    scene.near(near.getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0, "Held");
                });
        scene.after(
                READY + 112,
                () -> {
                    scene.near(
                            near.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            usual,
                            1.0E-6,
                            "Free again");
                    scene.near(lost(near), BITE, 0.01, "Once");
                    scene.near(lost(past), 0, 0, "One step past it is safe");
                    scene.near(lost(cuts), 0, 0, "Where one was cut is safe");
                });
        scene.after(
                READY + 275,
                () -> {
                    scene.check(shown(scene, BulaAttacks.FLOWER).isEmpty(), "All withered");
                    scene.check(boss.awake() == 0, "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoeverIsHeldIsFreedWhenHeDies(GameTestHelper helper) {
        Scene scene = new Scene(helper, 453);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = cast(scene, "garden");
        double usual = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        scene.after(
                READY + 72,
                () -> scene.move(player, shown(scene, BulaAttacks.FLOWER).get(0).position()));
        scene.after(
                READY + 84,
                () -> {
                    scene.near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0, "Held");
                    boss.kill();
                });
        scene.after(
                READY + 88,
                () -> {
                    scene.near(
                            player.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            usual,
                            1.0E-6,
                            "Free");
                    scene.check(shown(scene, BulaAttacks.FLOWER).isEmpty(), "No flower is left");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void starsFallOnTheirMarksAndStopTheGaze(GameTestHelper helper) {
        Scene scene = new Scene(helper, 454);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = cast(scene, "firmament");
        hold(scene, player, 0, 0, 6, 1, 126);
        scene.after(
                READY + 64,
                () -> {
                    scene.near(lost(player), 0, 0, "Only warned");
                    scene.check(!shown(scene, BulaAttacks.STAR).isEmpty(), "The marks show");
                });
        scene.after(
                READY + 126,
                () -> {
                    // Every other of nine falls where they stand, the rest at least 4 blocks away.
                    scene.near(lost(player), 5 * STAR, 0.01, "Hit by those on them alone");
                    scene.near(shown(scene, BulaAttacks.FALLEN_STAR).size(), 9, 0, "Stuck");
                    float before = boss.getHealth();
                    boss.invulnerableTime = 0;
                    AttackEffect star = shown(scene, BulaAttacks.FALLEN_STAR).get(0);
                    scene.check(strike(scene, star, player, 10), "A blow against one counts");
                    scene.check(boss.getHealth() < before, "It goes through to him");
                    scene.check(star.isPickable(), "One doesn't break it");
                });
        // Behind the stars, as seen from him.
        hold(scene, player, 0, 0, 7.5, 127, 270);
        scene.after(READY + 130, () -> begin(scene, boss, "gaze"));
        boolean[] stopped = new boolean[1];
        for (int i = 172; i <= 270; i++) {
            scene.after(
                    READY + i,
                    () ->
                            shown(scene, BulaAttacks.GAZE_RAY)
                                    .forEach(ray ->
                                            stopped[0] |= ray.getY() > scene.spot(0, 0).y + 0.4));
        }
        scene.after(
                READY + 271,
                () -> {
                    scene.check(stopped[0], "A star stopped the ray");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aFallenStarBreaksAtTheFourthBlow(GameTestHelper helper) {
        Scene scene = new Scene(helper, 465);
        ServerPlayer player = sturdy(scene, 0, 6);
        cast(scene, "firmament");
        scene.after(
                READY + 126,
                () -> {
                    AttackEffect star = shown(scene, BulaAttacks.FALLEN_STAR).get(0);
                    for (int i = 0; i < 4; i++) {
                        scene.check(star.isPickable(), "It still stands after " + i);
                        strike(scene, star, player, 1);
                    }
                    scene.check(!star.isPickable(), "Broken, it is no shelter any more");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void theSlamHitsItsShadowAndTheHandCanBeBroken(GameTestHelper helper) {
        Scene scene = new Scene(helper, 455);
        // He faces south: his right is to the west.
        double palmX = -1.6;
        double palmZ = -6.5;
        ServerPlayer under = sturdy(scene, palmX, palmZ);
        ServerPlayer beside = sturdy(scene, palmX, palmZ + 6);
        ServerPlayer jumps = sturdy(scene, palmX + 6, palmZ);
        ServerPlayer far = sturdy(scene, palmX, palmZ + 13);
        Boss boss = scene.still("bula", 0, -14);
        for (int i = 1; i < READY; i += 10) {
            scene.after(i, () -> scene.hit(boss, far, 1));
        }
        scene.after(READY, () -> begin(scene, boss, "hand"));
        hold(scene, under, palmX, 0, palmZ, 1, 70);
        hold(scene, beside, palmX, 0, palmZ + 6, 1, 70);
        hold(scene, jumps, palmX + 6, 1, palmZ, 1, 70);
        hold(scene, far, palmX, 0, palmZ + 13, 1, 70);
        scene.after(
                READY + 39,
                () -> {
                    scene.near(lost(under), 0, 0, "Only warned");
                    AttackEffect hand = shown(scene, BulaAttacks.HAND).get(0);
                    scene.near(
                            hand.position().distanceTo(scene.spot(palmX, palmZ)),
                            0,
                            1,
                            "Its shadow is under the hand");
                    scene.check(!hand.isPickable(), "The hand isn't there yet");
                });
        scene.after(
                READY + 60,
                () -> {
                    scene.near(lost(under), SLAM, 0.01, "Crushed, and spared the dust");
                    scene.near(lost(beside), DUST, 0.01, "Hit by the dust");
                    scene.near(lost(jumps), 0, 0, "The dust can be jumped");
                    scene.near(lost(far), 0, 0, "It doesn't come so far");
                    AttackEffect hand = shown(scene, BulaAttacks.HAND).get(0);
                    float before = boss.getHealth();
                    for (int i = 0; i < 60 && !boss.isWeak(); i++) {
                        boss.invulnerableTime = 0;
                        strike(scene, hand, under, 12);
                    }
                    scene.check(boss.isWeak(), "Enough blows break him");
                    scene.check(
                            before - boss.getHealth() >= boss.getMaxHealth() * 0.08 - 0.01,
                            "And they hurt him");
                });
        scene.after(
                READY + 64,
                () -> {
                    scene.check(shown(scene, BulaAttacks.HAND).isEmpty(), "The attack is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void heSweepsWhenAllAreClose(GameTestHelper helper) {
        Scene scene = new Scene(helper, 456);
        ServerPlayer before = sturdy(scene, 3, -8);
        ServerPlayer behind = sturdy(scene, 0, -20);
        Boss boss = cast(scene, "hand");
        for (int i = 1; i < READY; i += 10) {
            scene.after(i, () -> scene.hit(boss, before, 1));
        }
        hold(scene, before, 3, 0, -8, 1, 34);
        hold(scene, behind, 0, 0, -20, 1, 60);
        scene.after(READY + 34, () -> scene.near(lost(before), 0, 0, "Only warned"));
        scene.after(
                READY + 60,
                () -> {
                    scene.near(lost(before), SWEEP, 0.01, "Swept once");
                    Vec3 thrown = before.getDeltaMovement();
                    scene.check(thrown.horizontalDistance() > 0, "And thrown: " + thrown);
                    scene.near(lost(behind), 0, 0, "Behind him is safe");
                });
        scene.after(
                READY + 110,
                () -> {
                    scene.check(boss.awake() == 0, "It is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void heNeverSweepsTwiceInARow(GameTestHelper helper) {
        Scene scene = new Scene(helper, 463);
        ServerPlayer close = sturdy(scene, 3, -8);
        Boss boss = cast(scene, "hand");
        for (int i = 1; i < READY; i += 10) {
            scene.after(i, () -> scene.hit(boss, close, 1));
        }
        hold(scene, close, 3, 0, -8, 1, 160);
        scene.after(
                READY + 20,
                () -> scene.check(boss.animation().equals("hand_sweep"), "First he sweeps"));
        scene.after(READY + 130, () -> begin(scene, boss, "hand"));
        scene.after(
                READY + 150,
                () -> {
                    scene.check(boss.animation().equals("hand_raise"), "Then he slams");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aShotIsWorthHalfUntilHeIsDown(GameTestHelper helper) {
        Scene scene = new Scene(helper, 464);
        ServerPlayer archer = sturdy(scene, 0, 6);
        Boss boss = scene.still("bula", 0, -14);
        double[] took = new double[3];
        scene.after(
                READY,
                () -> {
                    took[0] = shot(scene, boss, archer);
                    took[1] = blow(scene, boss, archer);
                    boss.expose(60);
                });
        scene.after(
                READY + 5,
                () -> {
                    scene.check(boss.isWeak(), "He is down");
                    scene.check(took[0] > 0, "It hurts him in the air too");
                    scene.near(took[0], took[1] / 2, 0.05, "In the air it is worth half a blow");
                    scene.near(
                            shot(scene, boss, archer),
                            blow(scene, boss, archer),
                            0.05,
                            "Down, a shot is worth as much as a blow");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theBlowsOfSeveralAllCount(GameTestHelper helper) {
        Scene scene = new Scene(helper, 466);
        ServerPlayer one = sturdy(scene, 0, 6);
        ServerPlayer two = sturdy(scene, 3, 6);
        Boss boss = scene.still("bula", 0, -14);
        float[] left = new float[1];
        scene.after(
                READY,
                () -> {
                    // Both are known to fight him.
                    scene.hit(boss, one, 20);
                    scene.hit(boss, two, 20);
                });
        scene.after(
                READY + 30,
                () -> {
                    var from = scene.level.damageSources();
                    boss.hurt(from.playerAttack(one), 20);
                    left[0] = boss.getHealth();
                    boss.hurt(from.playerAttack(one), 20);
                    scene.near(boss.getHealth(), left[0], 0, "The same one has to wait");
                    boss.hurt(from.playerAttack(two), 20);
                    scene.check(boss.getHealth() < left[0], "Another doesn't");
                    scene.near(boss.fight().group(), 1.5, 0, "So he has half as much health more");
                    left[0] = boss.getHealth();
                    boss.hurt(from.playerAttack(one), 20);
                    scene.near(boss.getHealth(), left[0], 0, "The first one still has to");
                });
        scene.after(
                READY + 41,
                () -> {
                    boss.hurt(scene.level.damageSources().playerAttack(one), 20);
                    scene.check(boss.getHealth() < left[0], "Until half a second is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void oneAttackerGainsNothingByOtherMeans(GameTestHelper helper) {
        Scene scene = new Scene(helper, 467);
        ServerPlayer one = sturdy(scene, 0, 6);
        ServerPlayer two = sturdy(scene, 3, 6);
        Boss boss = scene.still("bula", 0, -14);
        scene.after(
                READY,
                () -> {
                    var from = scene.level.damageSources();
                    Arrow first = arrow(scene, one);
                    Arrow second = arrow(scene, one);
                    boss.invulnerableTime = 0;
                    counts(scene, boss, from.arrow(first, one), true, "An arrow");
                    counts(scene, boss, from.arrow(second, one), false, "Another of that shot");
                    counts(scene, boss, from.trident(second, one), false, "A thrown one");
                    counts(scene, boss, from.playerAttack(one), false, "Their other weapon");
                    Wolf wolf = EntityType.WOLF.create(scene.level);
                    wolf.setOwnerUUID(one.getUUID());
                    wolf.setTame(true, false);
                    counts(scene, boss, from.mobAttack(wolf), false, "Their wolf");
                    wolf.setOwnerUUID(two.getUUID());
                    counts(scene, boss, from.mobAttack(wolf), true, "The wolf of another");
                    counts(scene, boss, from.playerAttack(two), false, "And its owner");
                    counts(scene, boss, from.magic(), false, "What nobody dealt");
                    counts(scene, boss, from.cactus(), false, "More that nobody dealt");
                    counts(scene, boss, from.playerAttack(one), false, "The first one, still");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void betweenTwoAttacksHeSinksToTheSwords(GameTestHelper helper) {
        Scene scene = new Scene(helper, 468);
        ServerPlayer near = sturdy(scene, 0, 0);
        Boss boss = scene.boss("bula", 0, -10);
        // He chooses his attacks by chance: always the same ones.
        boss.getRandom().setSeed(SEED);
        double ground = scene.spot(0, 0).y;
        double[] lowest = {100};
        double[] highest = {0};
        double[] nearest = {100};
        for (int i = READY; i < 500; i++) {
            scene.after(
                    i,
                    () -> {
                        scene.move(near, scene.spot(0, 0));
                        near.setHealth(near.getMaxHealth());
                        double high = boss.getY() - ground;
                        // His hands bring him lower still, but then he is busy.
                        if (!boss.attacks().isBusy()) {
                            lowest[0] = Math.min(lowest[0], high);
                            // Someone who stands beside him strikes at his cloud.
                            Vec3 eyes = new Vec3(boss.getX() + 7, ground + 1.62, boss.getZ());
                            for (BossPart part : boss.parts()) {
                                double far = part.getBoundingBox().distanceToSqr(eyes);
                                nearest[0] = Math.min(nearest[0], Math.sqrt(far));
                            }
                        }
                        highest[0] = Math.max(highest[0], high);
                    });
        }
        scene.after(
                500,
                () -> {
                    scene.check(lowest[0] < 3.5, "In reach at " + lowest[0]);
                    scene.check(nearest[0] < 2.5, "A sword hits him from " + nearest[0]);
                    scene.check(highest[0] > 5, "And up again to " + highest[0]);
                    scene.end();
                });
    }

    private static Arrow arrow(Scene scene, ServerPlayer by) {
        return new Arrow(scene.level, by, new ItemStack(Items.ARROW), null);
    }

    private static void counts(
            Scene scene, Boss boss, DamageSource source, boolean should, String what) {
        float before = boss.getHealth();
        boss.hurt(source, 20);
        scene.check(boss.getHealth() < before == should, what + (should ? " counts" : " doesn't"));
    }

    private static double shot(Scene scene, Boss boss, ServerPlayer by) {
        Arrow arrow = arrow(scene, by);
        boss.invulnerableTime = 0;
        float before = boss.getHealth();
        boss.hurt(scene.level.damageSources().arrow(arrow, by), 20);
        return before - boss.getHealth();
    }

    private static double blow(Scene scene, Boss boss, ServerPlayer by) {
        boss.invulnerableTime = 0;
        float before = boss.getHealth();
        boss.hurt(scene.level.damageSources().playerAttack(by), 20);
        return before - boss.getHealth();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void ribbonsHoldWhoStaysInTheRing(GameTestHelper helper) {
        Scene scene = new Scene(helper, 457);
        ServerPlayer stays = sturdy(scene, 0, 6);
        ServerPlayer leaves = sturdy(scene, 8, 6);
        cast(scene, "binding");
        double usual = stays.getAttributeValue(Attributes.MOVEMENT_SPEED);
        scene.after(READY + 15, () -> scene.move(leaves, scene.spot(11, 6)));
        scene.after(
                READY + 30,
                () -> {
                    scene.near(shown(scene, BulaAttacks.RIBBONS).size(), 2, 0, "A ring for each");
                    scene.near(stays.getAttributeValue(Attributes.MOVEMENT_SPEED), 0, 0, "Held");
                    scene.near(
                            leaves.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            usual,
                            1.0E-6,
                            "Left in time");
                    scene.near(lost(stays), 0, 0, "It doesn't hurt");
                });
        scene.after(
                READY + 60,
                () -> {
                    scene.near(
                            stays.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            usual,
                            1.0E-6,
                            "Free again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoeverIsAloneIsBoundLongerAndNeverPossessed(GameTestHelper helper) {
        Scene scene = new Scene(helper, 458);
        ServerPlayer alone = sturdy(scene, 0, 6);
        Boss boss = scene.still("bula", 0, -14);
        scene.after(
                READY,
                () -> {
                    scene.check(boss.attacks().cast("possession") != null, "He can't possess them");
                    begin(scene, boss, "binding");
                });
        scene.after(
                READY + 75,
                () ->
                        scene.near(
                                alone.getAttributeValue(Attributes.MOVEMENT_SPEED),
                                0,
                                0,
                                "Held for three seconds"));
        scene.after(
                READY + 90,
                () -> {
                    scene.check(
                            alone.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "Free again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void possessionNeedsAClearViewAndShowsWhomItIsFor(GameTestHelper helper) {
        Scene open = new Scene(helper, 459);
        Scene walled = new Scene(helper, 460);
        for (Scene scene : List.of(open, walled)) {
            ServerPlayer first = sturdy(scene, 0, 6);
            ServerPlayer second = sturdy(scene, 6, 6);
            cast(scene, "possession");
            hold(scene, first, 0, 0, 6, 1, 40);
            hold(scene, second, 6, 0, 6, 1, 40);
            scene.after(
                    READY + 10,
                    () -> {
                        List<AttackEffect> strings = shown(scene, BulaAttacks.STRINGS);
                        scene.near(strings.size(), 1, 0, "One of them is meant");
                        int prey = strings.get(0).shape().getInt("prey");
                        scene.check(
                                prey == first.getId() || prey == second.getId(),
                                "And the strings show whom");
                    });
        }
        walled.after(
                READY + 20,
                () -> {
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    walled.floor.offset(-20, 1, 3),
                                    walled.floor.offset(20, 12, 3))) {
                        walled.level.setBlock(
                                pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                });
        open.after(
                READY + 50,
                () -> {
                    open.near(possessed(open), 1, 0, "Taken in the open");
                    walled.near(possessed(walled), 0, 0, "Safe behind a wall");
                });
        // Eight seconds, and nobody is held any more.
        open.after(
                READY + 215,
                () -> {
                    open.near(possessed(open), 0, 0, "Only the time ends it");
                    walled.end();
                    open.end();
                });
    }

    private static long possessed(Scene scene) {
        return scene.level.getServer().getPlayerList().getPlayers().stream()
                .filter(one -> one.position().distanceTo(scene.spot(0, 0)) < 60)
                .filter(Possessions::isPossessed)
                .count();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void aNewPhaseBringsHimDownAndTheLastOnePeelsHim(GameTestHelper helper) {
        Scene scene = new Scene(helper, 461);
        ServerPlayer player = sturdy(scene, 0, 6);
        Boss boss = scene.boss("bula", 0, -14);
        // He chooses his attacks by chance: always the same ones.
        boss.getRandom().setSeed(SEED);
        // Only the change itself is looked at.
        scene.after(
                READY,
                () -> {
                    scene.hit(boss, player, 1);
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                    scene.hit(boss, player, 1);
                });
        scene.after(READY + 45, () -> scene.check(boss.isWeak(), "Down after his cry"));
        scene.after(
                READY + 45 + 160 + 200,
                () -> {
                    scene.check(!boss.isWeak(), "Up again");
                    scene.check(boss.wear() > 0.5, "His surface breaks: " + boss.wear());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void heComesByHimselfAndWandersOffUnseen(GameTestHelper helper) {
        helper.assertTrue(!BulaWanders.comes(0, 0), "0 is never");
        helper.assertTrue(BulaWanders.comes(1, 0.016), "Once an hour is one minute of sixty");
        helper.assertTrue(!BulaWanders.comes(1, 0.017), "And not more often");
        Scene scene = new Scene(helper, 462);
        ServerPlayer player = sturdy(scene, -22, -22);
        WanderSettings near = new WanderSettings(1, 32, 1);
        Boss[] boss = new Boss[1];
        // Only the floor of this test is loaded, so many places are refused. Always the same ones.
        for (int seed = 0; seed < 40 && boss[0] == null; seed++) {
            boss[0] = BulaWanders.appear(scene.level, near, RandomSource.create(seed), player);
        }
        scene.check(boss[0] != null, "He came");
        scene.keep(boss[0]);
        Vec3 away = boss[0].position().subtract(player.position());
        scene.check(away.horizontalDistance() > 31, "Not too close: " + away);
        scene.after(90, () -> ((Bula) boss[0].behavior()).leaveAt(1));
        scene.after(
                95,
                () -> {
                    scene.check(!boss[0].isRemoved(), "Not while somebody sees him");
                    scene.leave(player);
                });
        scene.after(
                105,
                () -> {
                    scene.check(boss[0].isRemoved(), "Gone when nobody is there");
                    scene.end();
                });
    }
}
