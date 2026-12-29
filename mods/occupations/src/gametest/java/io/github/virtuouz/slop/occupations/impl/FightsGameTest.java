package io.github.virtuouz.slop.occupations.impl;

import static io.github.virtuouz.slop.occupations.impl.TestMobs.GUARD;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.MARKSMAN;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.MIDDLE;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * How guards and marksmen fight, each next to one without an occupation that doesn't. Every test
 * has walls and a batch of its own, so that nobody sees the others.
 */
public final class FightsGameTest implements FabricGameTest {
    private static final int HIGH = 12;

    /** Somebody to fight who doesn't move and takes a lot. */
    private static <T extends Mob> T victim(GameTestHelper helper, EntityType<T> type, Vec3 pos) {
        T victim = TestMobs.plain(helper, type, pos);
        victim.setNoAi(true);
        victim.setNoGravity(true);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        victim.setHealth(500);
        return victim;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_melee", timeoutTicks = 600)
    public void aPillagerOnGuardFightsHandToHand(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Mob villager = victim(helper, EntityType.VILLAGER, new Vec3(5.5, 0, 5.5));
        Pillager ordinary = TestMobs.plain(helper, EntityType.PILLAGER, new Vec3(1.8, 0, 1.8));
        ordinary.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        helper.runAtTickTime(
                80,
                () -> {
                    helper.assertTrue(
                            villager.getHealth() == 500,
                            "A pillager doesn't know what to do with a sword");
                    ordinary.discard();
                    TestMobs.with(helper, EntityType.PILLAGER, GUARD, new Vec3(1.8, 0, 1.8));
                    helper.succeedWhen(() -> {
                        helper.assertTrue(villager.getHealth() < 500, "The guard didn't strike");
                        helper.assertTrue(
                                villager.getLastHurtByMob() instanceof Pillager,
                                "Somebody else did");
                    });
                });
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "occupation_far",
            timeoutTicks = 600,
            skyAccess = true)
    public void aPillagerShootsFromFurtherAway(GameTestHelper helper) {
        shootsFromFar(helper, EntityType.PILLAGER);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "occupation_far_piglin",
            timeoutTicks = 600,
            skyAccess = true)
    public void aPiglinShootsFromFurtherAway(GameTestHelper helper) {
        shootsFromFar(helper, EntityType.PIGLIN);
    }

    /** The player is above, where nobody can walk to. That needs a test without a ceiling. */
    private static void shootsFromFar(GameTestHelper helper, EntityType<? extends Mob> type) {
        TestMobs.walls(helper, HIGH + 4);
        Party party = new Party(helper);
        ServerPlayer target = party.join(MIDDLE.add(0, HIGH, 0));
        Mob ordinary = TestMobs.plain(helper, type, new Vec3(3, 0, 3));
        ordinary.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        boolean[] drawn = {false};
        helper.onEachTick(() -> drawn[0] |= ordinary.isUsingItem());
        helper.runAtTickTime(
                160,
                () -> {
                    helper.assertFalse(drawn[0], "Others shoot from 12 blocks too");
                    helper.assertTrue(
                            targetOf(ordinary) == target, "It didn't even see the target");
                    ordinary.discard();
                    Mob marksman = TestMobs.with(helper, type, MARKSMAN, new Vec3(3, 0, 3));
                    helper.succeedWhen(() -> {
                        helper.assertTrue(marksman.isUsingItem(), "The marksman doesn't shoot");
                        marksman.discard();
                        party.close();
                    });
                });
    }

    private static LivingEntity targetOf(Mob mob) {
        return mob instanceof Piglin
                ? mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)
                : mob.getTarget();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_back", timeoutTicks = 600)
    public void aPillagerBacksOff(GameTestHelper helper) {
        backsOff(helper, EntityType.PILLAGER);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_back_piglin", timeoutTicks = 600)
    public void aPiglinBacksOff(GameTestHelper helper) {
        backsOff(helper, EntityType.PIGLIN);
    }

    /** From less than six blocks, where no other mob would. The player is above, for room below. */
    private static void backsOff(GameTestHelper helper, EntityType<? extends Mob> type) {
        TestMobs.walls(helper, 9);
        Party party = new Party(helper);
        ServerPlayer target = party.join(new Vec3(1.6, 5.5, 4));
        helper.onEachTick(() -> target.setHealth(20));
        Vec3 start = new Vec3(2.6, 0, 4);
        Mob marksman = TestMobs.with(helper, type, MARKSMAN, start);
        helper.startSequence()
                .thenWaitUntil(() ->
                        helper.assertTrue(targetOf(marksman) == target, "The marksman saw nobody"))
                .thenExecute(() -> {
                    // Before spotting the player it can wander and end up backing into a side wall.
                    marksman.getNavigation().stop();
                    marksman.moveTo(helper.absoluteVec(start));
                    marksman.setDeltaMovement(Vec3.ZERO);
                    marksman.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
                    helper.assertTrue(marksman.distanceTo(target) < 6, "Started too far away");
                })
                .thenWaitUntil(() -> {
                    double keeps = marksman.distanceTo(target);
                    helper.assertTrue(keeps > 6.7, "The marksman keeps only " + keeps + " blocks");
                })
                .thenExecute(() -> {
                    marksman.discard();
                    party.close();
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_defend", timeoutTicks = 600)
    public void aGuardComesToHelp(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        // Illagers have nothing against wolves.
        Wolf wolf = victim(helper, EntityType.WOLF, new Vec3(5.5, 0, 5.5));
        Pillager friend = TestMobs.plain(helper, EntityType.PILLAGER, new Vec3(5.5, 0, 2));
        friend.setNoAi(true);
        Vindicator ordinary = TestMobs.plain(helper, EntityType.VINDICATOR, new Vec3(2, 0, 2));
        Vindicator guard = TestMobs.with(helper, EntityType.VINDICATOR, GUARD, new Vec3(2, 0, 5));
        // The one who did it is further away than the guard sees by itself.
        guard.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(2);
        helper.onEachTick(() ->
                helper.assertTrue(
                        helper.getTick() < 60 || helper.getTick() > 80 || guard.getTarget() == wolf,
                        "The guard forgets them again"));
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(guard.getTarget() == null, "It attacks a harmless wolf");
                    friend.hurt(helper.getLevel().damageSources().mobAttack(wolf), 1);
                });
        helper.runAtTickTime(
                80,
                () -> {
                    helper.assertTrue(guard.getTarget() == wolf, "The guard lets its friend down");
                    helper.assertTrue(ordinary.getTarget() == null, "Others come to help too");
                    List.of(wolf, friend, ordinary, guard).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    /** With two players it goes for one, and for the other when the first is gone. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_players", timeoutTicks = 600)
    public void illagersFightSeveralPlayers(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Party party = new Party(helper);
        var one = party.join(new Vec3(5.5, 0, 5.5));
        var two = party.join(new Vec3(5.5, 0, 1.8));
        List<Mob> mobs =
                List.of(
                        TestMobs.with(helper, EntityType.PILLAGER, GUARD, new Vec3(1.8, 0, 2)),
                        TestMobs.with(helper, EntityType.PILLAGER, MARKSMAN, new Vec3(1.8, 0, 4)),
                        TestMobs.with(helper, EntityType.VINDICATOR, GUARD, new Vec3(1.8, 0, 5)));
        helper.onEachTick(() -> {
            one.setHealth(20);
            two.setHealth(20);
        });
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (Mob mob : mobs) {
                        helper.assertTrue(
                                mob.getTarget() == one || mob.getTarget() == two,
                                mob + " fights nobody");
                    }
                })
                .thenExecute(() -> party.leave(one))
                .thenWaitUntil(() -> {
                    for (Mob mob : mobs) {
                        helper.assertTrue(
                                mob.getTarget() == two, mob + " doesn't go for the other one");
                    }
                    helper.assertTrue(
                            two.getLastHurtByMob() != null,
                            "Nobody touched the player who is left");
                })
                .thenExecute(() -> {
                    mobs.forEach(Mob::discard);
                    party.close();
                })
                .thenSucceed();
    }
}
