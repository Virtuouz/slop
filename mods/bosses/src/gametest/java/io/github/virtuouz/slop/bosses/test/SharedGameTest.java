package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.aveline.AvelineBoxes;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Footing;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Arrival, phases, the weak state, the boss bar, rooted bosses and the way home. */
public final class SharedGameTest implements FabricGameTest {
    // Every boss whose weak state started or ended, in the order it happened.
    private static final List<LivingEntity> STARTED = new ArrayList<>();
    private static final List<LivingEntity> ENDED = new ArrayList<>();

    static {
        WeakStates.STARTED.register(STARTED::add);
        WeakStates.ENDED.register(ENDED::add);
    }

    private static long count(List<LivingEntity> list, LivingEntity boss) {
        return list.stream().filter(entry -> entry == boss).count();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void cannotBeHurtWhileItArrives(GameTestHelper helper) {
        Scene scene = new Scene(helper, 1);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.check(boss.isArriving() && boss.animation().equals("spawn"), "It is arriving");
        scene.after(
                10,
                () -> {
                    scene.hit(boss, player, 20);
                    scene.near(boss.getHealth(), 200, 0, "Health while arriving");
                    scene.check(!boss.expose(), "No weak state while arriving");
                    scene.check(boss.staggerTarget().capacity(boss) == 0, "No stagger either");
                });
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(!boss.isArriving(), "It has arrived");
                    scene.hit(boss, player, 20);
                    scene.near(boss.getHealth(), 180, 0.01, "Health after arriving");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void startsAPhaseAtEachThreshold(GameTestHelper helper) {
        Scene scene = new Scene(helper, 2);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(Scene.ARRIVED, () -> scene.hit(boss, player, 70));
        scene.after(
                Scene.ARRIVED + 3,
                () -> {
                    scene.check(boss.phase() == 1, "At 65% it is in phase 1, not " + boss.phase());
                    scene.check(boss.animation().equals("phase"), "It shows the change");
                    boss.heal(100);
                });
        scene.after(
                Scene.ARRIVED + 6,
                () -> {
                    scene.check(boss.phase() == 1, "Healing doesn't take a phase back");
                    scene.hit(boss, player, 150);
                });
        scene.after(
                Scene.ARRIVED + 9,
                () -> {
                    scene.check(boss.phase() == 2, "At 25% it is in phase 2");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 700)
    public void takesMoreDamageInItsWeakState(GameTestHelper helper) {
        Scene scene = new Scene(helper, 3);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(boss.expose(40), "It can be exposed");
                    scene.check(!boss.expose(40), "Not twice at once");
                    scene.check(WeakStates.isExposed(boss), "The core is told");
                    scene.check(count(STARTED, boss) == 1, "Said to start once");
                    scene.hit(boss, player, 20);
                    scene.near(boss.getHealth(), 170, 0.01, "Half as much damage again");
                });
        scene.after(
                Scene.ARRIVED + 45,
                () -> {
                    scene.check(!boss.isWeak() && !WeakStates.isExposed(boss), "It is over");
                    scene.check(count(ENDED, boss) == 1, "Said to end once");
                    scene.hit(boss, player, 20);
                    scene.near(boss.getHealth(), 150, 0.01, "Normal damage again");
                    // The bar fills again at once, but the next state has to wait.
                    Stagger.target(boss).orElseThrow().onFull(boss);
                });
        scene.after(Scene.ARRIVED + 100, () -> scene.check(!boss.isWeak(), "Not so soon again"));
        // 25 seconds after the last one ended, at tick 95.
        scene.after(
                Scene.ARRIVED + 40 + 25 * 20 + 5,
                () -> {
                    scene.check(boss.isWeak(), "The full bar exposes it once the gap is over");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aFullStaggerBarExposesIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4);
        scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    StaggerTarget target = Stagger.target(boss).orElseThrow();
                    scene.check(target.capacity(boss) == 150, "The bar of the settings");
                    scene.check(target.bossBar(boss) == boss.bossBar(), "Drawn under its bar");
                    target.onFull(boss);
                });
        scene.after(
                Scene.ARRIVED + 3,
                () -> {
                    scene.check(boss.isWeak(), "Exposed");
                    scene.check(
                            Stagger.target(boss).orElseThrow().capacity(boss) == 0,
                            "The bar takes nothing while it is weak");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void theBarsNameCanChange(GameTestHelper helper) {
        Scene scene = new Scene(helper, 5);
        ServerPlayer near = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(boss.bossBar().getPlayers().contains(near), "A bar for those near");
                    scene.check(
                            boss.bossBar()
                                    .getName()
                                    .getString()
                                    .equals(boss.getDisplayName().getString()),
                            "Its own name");
                    boss.setBarName(Component.literal("Somebody else"));
                });
        scene.after(
                Scene.ARRIVED + 12,
                () -> {
                    scene.check(
                            boss.bossBar().getName().getString().equals("Somebody else"),
                            "The new name stays");
                    scene.move(near, scene.spot(0, 8).add(0, 100, 0));
                });
        scene.after(
                Scene.ARRIVED + 24,
                () -> {
                    // Still within the range of the fight it is part of.
                    scene.move(near, scene.spot(0, 8).add(0, 300, 0));
                });
        scene.after(
                Scene.ARRIVED + 36,
                () -> {
                    scene.check(boss.bossBar().getPlayers().isEmpty(), "No bar far away");
                    boss.setBarName(null);
                    scene.check(
                            boss.bossBar()
                                    .getName()
                                    .getString()
                                    .equals(boss.getDisplayName().getString()),
                            "Its own name again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aRootedBossStaysAndTurnsSlowly(GameTestHelper helper) {
        Scene scene = new Scene(helper, 6);
        // To its east, a quarter turn from the south it faces.
        scene.player(12, 0);
        Boss boss = scene.boss("celophane", 0, 0);
        Vec3 place = boss.position();
        float[] yaw = new float[1];
        scene.after(
                Scene.ARRIVED + 15,
                () -> {
                    boss.push(1, 0.5, 1);
                    boss.knockback(2, 1, 0);
                    boss.setDeltaMovement(1, 1, 1);
                    yaw[0] = boss.getYRot();
                });
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    scene.check(boss.position().equals(place), "Moved to " + boss.position());
                    float turned = Math.abs(boss.getYRot() - yaw[0]);
                    scene.check(turned > 0 && turned <= 15.01F, "Turned by " + turned);
                    scene.check(boss.yBodyRot == boss.getYRot(), "The body turns with it");
                    scene.check(!boss.isPushable(), "Nobody pushes it");
                });
        scene.after(
                Scene.ARRIVED + 90,
                () -> {
                    scene.near(boss.getYRot(), -90, 2, "Facing the player in the end");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void givesUpAndGoesHomeWhenEveryoneHasLeft(GameTestHelper helper) {
        Scene scene = new Scene(helper, 7);
        ServerPlayer player = scene.player(20, 20);
        Boss boss = scene.boss("placeholder", -20, 0);
        // A second of patience instead of half a minute.
        boss.setRules(new GroupRules(50, 75, 4, 1, 5));
        Vec3 home = boss.position();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 80);
                    boss.setBarName(Component.literal("Angry"));
                    boss.setStage(2);
                });
        scene.after(
                Scene.ARRIVED + 5,
                () -> {
                    scene.check(boss.phase() == 1 && boss.fight().engaged(), "In a fight");
                    boss.teleportTo(scene.spot(18, 0).x, home.y, home.z);
                    scene.leave(player);
                });
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    scene.check(!boss.isRemoved(), "It doesn't go away");
                    scene.check(!boss.fight().engaged(), "The fight is over");
                    scene.check(boss.phase() == 0 && boss.stage() == 0, "Back to the start");
                    scene.check(boss.getTarget() == null, "Nobody to look for");
                    scene.check(
                            boss.bossBar() == null
                                    || boss.bossBar()
                                            .getName()
                                            .getString()
                                            .equals(boss.getDisplayName().getString()),
                            "Its own name again");
                    scene.check(boss.getHealth() > 130, "It heals: " + boss.getHealth());
                    // Too far to walk, so it was put there.
                    scene.near(boss.distanceToSqr(home), 0, 4, "Home");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void walksToItsTargetAndBack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 8);
        ServerPlayer player = scene.player(14, 0);
        Boss boss = scene.boss("placeholder", 0, 0);
        boss.setRules(new GroupRules(50, 75, 4, 1, 5));
        Vec3 home = boss.position();
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(boss.getTarget() == player, "It saw the player");
                    scene.check(boss.distanceTo(player) < 6, "Far: " + boss.distanceTo(player));
                    scene.leave(player);
                });
        scene.after(
                Scene.ARRIVED + 260,
                () -> {
                    scene.check(
                            boss.distanceToSqr(home) < 9, "Not home: " + boss.distanceTo(player));
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void furtherModelsPlayLateAndOutlastTheBoss(GameTestHelper helper) {
        Scene scene = new Scene(helper, 10);
        Boss boss = scene.still("placeholder", 0, 0);
        BossProp[] props = new BossProp[2];
        scene.after(
                5,
                () -> {
                    props[0] = boss.addProp("prop", scene.spot(3, 0), 90);
                    props[1] = boss.addProp("prop", scene.spot(-3, 0), 0);
                    props[1].removeAfter(10);
                    props[0].play("phase", 40, 10);
                    scene.check(props[0].animation().isEmpty(), "Not yet");
                });
        scene.after(
                20,
                () -> {
                    scene.check(props[0].animation().equals("phase"), "Now it plays");
                    scene.check(props[1].isRemoved(), "Gone when its time is up");
                    scene.check(boss.props().equals(List.of(props[0])), "One left");
                    boss.kill();
                });
        // The boss's own body is gone after a second.
        scene.after(
                45,
                () -> {
                    scene.check(boss.isRemoved() && !props[0].isRemoved(), "It outlasts");
                });
        scene.after(
                80,
                () -> {
                    scene.check(props[0].isRemoved(), "Then it goes too");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void whatAFightChangedIsUndone(GameTestHelper helper) {
        Scene scene = new Scene(helper, 11);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.setGait("hover", "fly");
                    boss.hideBone("flame_0", true);
                    boss.hideBone("flame_1", true);
                    boss.hideBone("flame_0", false);
                    scene.check(boss.hiddenBones().equals(Set.of("flame_1")), "Hidden");
                    BossProp prop = boss.addProp("prop", scene.spot(3, 0), 0);
                    boss.giveUp();
                    scene.check(prop.isRemoved(), "Props go");
                    scene.check(boss.hiddenBones().isEmpty(), "All bones are back");
                    scene.check(boss.idleAnimation().equals("idle"), "Standing again");
                    scene.check(boss.walkAnimation().equals("walk"), "Walking again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 300)
    public void hitboxesMoveAndResizeWithTheWeakPose(GameTestHelper helper) {
        Scene scene = new Scene(helper, 13);
        Boss boss = scene.still("celophane", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.expose(100));
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    // Half of the 50 ticks her weak_start takes.
                    Entity torso = boss.part("torso");
                    scene.near(torso.getY() - boss.getY(), 11.75, 0.5, "Half way down");
                    scene.near(torso.getBbHeight(), 4.5, 0.1, "Half way smaller");
                });
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    Entity head = boss.part("head");
                    scene.near(head.getY() - boss.getY(), 1, 0.01, "The head is down");
                    scene.near(head.getZ() - boss.getZ(), 8.7, 0.01, "And forward");
                    scene.near(boss.part("torso").getBbHeight(), 3, 0.01, "Her back is lower");
                });
        // The state ends at 100, and getting up takes 50 more.
        scene.after(
                Scene.ARRIVED + 105,
                () -> {
                    scene.check(boss.animation().equals("weak_end"), "Getting up");
                });
        scene.after(
                Scene.ARRIVED + 145,
                () -> scene.check(boss.animation().equals("weak_end"), "Still getting up"));
        scene.after(
                Scene.ARRIVED + 160,
                () -> {
                    Entity head = boss.part("head");
                    scene.near(head.getY() - boss.getY(), 31.5, 0.01, "Up again");
                    scene.near(boss.part("torso").getBbHeight(), 6, 0.01, "And as tall");
                    scene.check(boss.animation().isEmpty(), "Done");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void avelineKneelsAndStandsOverASecondEach(GameTestHelper helper) {
        Scene scene = new Scene(helper, 15);
        Boss boss = scene.still("aveline", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.expose(40));
        for (int tick : new int[] {10, 50}) {
            scene.after(
                    Scene.ARRIVED + tick,
                    () -> {
                        double head = boss.part("head").getY() - boss.getY();
                        // Four ticks to blend, then the clip.
                        String clip = tick < 40 ? "weak_start_0" : "weak_end_0";
                        double drawn = AvelineBoxes.at(clip, "head", 6).at().y;
                        scene.near(head, drawn, 0.15, "Head on its way in " + clip);
                        scene.near(boss.getBbHeight(), 3.15, 0.1, "Body halfway");
                    });
        }
        scene.after(
                Scene.ARRIVED + 25,
                () -> {
                    scene.check(boss.isWeak(), "Still weak");
                    scene.near(boss.getBbHeight(), 2.8, 0.01, "Kneeling");
                });
        scene.after(
                Scene.ARRIVED + 65,
                () -> {
                    scene.near(boss.getBbHeight(), 3.5, 0.01, "Standing again");
                    scene.check(boss.animation().isEmpty(), "Done getting up");
                    scene.end();
                });
    }

    /** What a fight needs to know of the settings, from the kind's line. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void onlyABowedHeadStaysStill(GameTestHelper helper) {
        for (BossKind kind : Bosses.kinds()) {
            helper.assertTrue(
                    kind.weak().headStill() == kind.name().equals("celophane"),
                    kind.name() + "'s head");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void cannotBeTouchedWhileItIsGone(GameTestHelper helper) {
        Scene scene = new Scene(helper, 14);
        ServerPlayer player = scene.player(0, 12);
        Boss boss = scene.still("celophane", 0, 0);
        scene.after(Scene.ARRIVED, () -> boss.vanish(20));
        scene.after(
                Scene.ARRIVED + 5,
                () -> {
                    scene.check(boss.isGone() && boss.isInvisible(), "Gone");
                    scene.check(!boss.isPickable() && !boss.isAttackable(), "Out of reach");
                    scene.check(boss.parts().isEmpty(), "No hitboxes: " + boss.parts());
                    scene.check(!boss.expose(), "No weak state");
                    scene.hit(boss, player, 20);
                    scene.near(boss.getHealth(), boss.getMaxHealth(), 0, "Unhurt");
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.check(!boss.isGone() && boss.isPickable(), "Back");
                    scene.check(boss.parts().size() == 4, "With its hitboxes");
                    scene.hit(boss, player, 20);
                    scene.check(boss.getHealth() < boss.getMaxHealth(), "And can be hurt");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void solidGroundIsToldFromALedge(GameTestHelper helper) {
        Scene scene = new Scene(helper, 12);
        scene.check(Footing.firm(scene.level, scene.spot(0.5, 0.5), 4), "In the middle");
        scene.check(!Footing.firm(scene.level, scene.spot(23.5, 0.5), 4), "At the edge");
        scene.level.setBlockAndUpdate(
                BlockPos.containing(scene.spot(2, 0)), Blocks.LAVA.defaultBlockState());
        scene.check(!Footing.firm(scene.level, scene.spot(0.5, 0.5), 4), "Beside lava");
        scene.level.removeBlock(BlockPos.containing(scene.spot(2, 0)), false);
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void neverDespawns(GameTestHelper helper) {
        Scene scene = new Scene(helper, 9);
        Boss boss = scene.boss("placeholder", 0, 0);
        boss.checkDespawn();
        scene.check(!boss.isRemoved() && !boss.removeWhenFarAway(1_000_000), "It stays");
        scene.check(boss.isPersistenceRequired(), "For good");
        scene.end();
    }
}
