package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.effect;
import static io.github.virtuouz.slop.armor.test.TestArmor.near;
import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;

import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Each effect does what its text says, and nothing of it stays. */
public final class ArmorEffectGameTest implements FabricGameTest {
    private static final Vec3 AT = new Vec3(4, 2, 4);

    // Whom the tests hold, as a possession would.
    static final Set<UUID> HELD = Collections.synchronizedSet(new HashSet<>());

    static {
        Held.when(player -> HELD.contains(player.getUUID()));
    }

    /** A player on the ground in the middle, wearing one piece with one effect. */
    // The mock server player is what the effects are given to.
    @SuppressWarnings("removal")
    private static ServerPlayer wearing(
            GameTestHelper helper, EquipmentSlot slot, Item item, String effect, double share) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(AT));
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        player.setOnGround(true);
        player.setYRot(0);
        player.setYHeadRot(0);
        player.setItemSlot(slot, rolled(item, effect(effect, share)));
        return player;
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(4, 2, 4));
        mob.setPos(helper.absoluteVec(new Vec3(4, 2, z)));
        return mob;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void hit(GameTestHelper helper, ServerPlayer player, Mob by, float amount) {
        player.invulnerableTime = 0;
        player.setHealth(20);
        player.hurt(helper.getLevel().damageSources().mobAttack(by), amount);
        helper.assertTrue(player.getHealth() < 20, "The hit did nothing");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void napeEyesShowEnemiesAfterAHitFromBehind(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.HEAD, Items.IRON_HELMET, "nape_eyes", 0.04);
        Mob front = mob(helper, EntityType.ZOMBIE, 6);
        Mob back = mob(helper, EntityType.ZOMBIE, 2);
        Mob cow = mob(helper, EntityType.COW, 7);
        helper.runAfterDelay(
                2,
                () -> {
                    hit(helper, player, front, 2);
                    helper.assertFalse(back.hasEffect(MobEffects.GLOWING), "From the front");
                    hit(helper, player, back, 2);
                    helper.assertTrue(
                            back.hasEffect(MobEffects.GLOWING)
                                    && front.hasEffect(MobEffects.GLOWING),
                            "Nobody glows");
                    near(
                            helper,
                            back.getEffect(MobEffects.GLOWING).getDuration(),
                            160,
                            "Ticks of glowing");
                    helper.assertFalse(cow.hasEffect(MobEffects.GLOWING), "A cow glows");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ribBurstThrowsBackOnlyAfterAHeavyHit(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE, "rib_burst", 0.04);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 6);
        Mob cow = mob(helper, EntityType.COW, 3);
        helper.runAfterDelay(
                2,
                () -> {
                    hit(helper, player, zombie, 2);
                    helper.assertTrue(
                            zombie.getDeltaMovement().horizontalDistance() < 0.01, "A light hit");
                    hit(helper, player, zombie, 12);
                    helper.assertTrue(zombie.getDeltaMovement().z > 0.5, "Not thrown back");
                    helper.assertTrue(
                            cow.getDeltaMovement().horizontalDistance() < 0.01, "A cow flies");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heldBreathHidesUntilThePlayerMoves(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.FEET, Items.IRON_BOOTS, "held_breath", 0.028);
        player.setShiftKeyDown(true);
        double before = player.getVisibilityPercent(null);
        helper.runAfterDelay(
                45,
                () -> {
                    near(
                            helper,
                            player.getVisibilityPercent(null) / before,
                            0.5,
                            "Part of the distance");
                    player.setPos(player.position().add(0.5, 0, 0));
                });
        helper.runAfterDelay(
                48,
                () -> {
                    near(helper, player.getVisibilityPercent(null), before, "After a step");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rootedHoldsUntilThePlayerMovesAndNeverWhileHeld(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.LEGS, Items.IRON_LEGGINGS, "rooted", 0.02);
        ServerPlayer held =
                wearing(helper, EquipmentSlot.LEGS, Items.IRON_LEGGINGS, "rooted", 0.02);
        HELD.add(held.getUUID());
        helper.runAfterDelay(
                45,
                () -> {
                    near(helper, resistance(player), 0.5, "Knockback resistance");
                    near(helper, resistance(held), 0, "While held");
                    player.setPos(player.position().add(0.5, 0, 0));
                });
        helper.runAfterDelay(
                48,
                () -> {
                    near(helper, resistance(player), 0, "After a step");
                    HELD.remove(held.getUUID());
                    helper.getLevel().getServer().getPlayerList().remove(held);
                    done(helper, player);
                });
    }

    private static double resistance(ServerPlayer player) {
        return player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void longShanksStepHigherWhileWorn(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.FEET, Items.IRON_BOOTS, "long_shanks", 0.025);
        helper.runAfterDelay(
                3,
                () -> {
                    near(helper, player.getAttributeValue(Attributes.STEP_HEIGHT), 1.1, "Step");
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                });
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, player.getAttributeValue(Attributes.STEP_HEIGHT), 0.6, "Off");
                    done(helper, player);
                });
    }

    /** A boss with another life to come falls without dying. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void freshBloodQuickensAfterAFall(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.HEAD, Items.IRON_HELMET, "fresh_blood", 0.026);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 6);
        double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(
                2,
                () -> {
                    DamageSource blow = helper.getLevel().damageSources().playerAttack(player);
                    CombatSignals.FELLED.invoker().onFelled(zombie, blow);
                    near(
                            helper,
                            player.getAttributeValue(Attributes.MOVEMENT_SPEED) / before,
                            1.2,
                            "Speed after a fall");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void freshBloodQuickensAfterAKill(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.HEAD, Items.IRON_HELMET, "fresh_blood", 0.026);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 6);
        double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(
                2,
                () -> {
                    zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
                    near(
                            helper,
                            player.getAttributeValue(Attributes.MOVEMENT_SPEED) / before,
                            1.2,
                            "Speed after a kill");
                });
        helper.runAfterDelay(
                90,
                () -> {
                    near(
                            helper,
                            player.getAttributeValue(Attributes.MOVEMENT_SPEED) / before,
                            1,
                            "Speed later");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gravefallSlowsWhoeverIsNearTheLanding(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.FEET, Items.IRON_BOOTS, "gravefall", 0.0264);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 6);
        double before = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(2, () -> fall(player, 3));
        helper.runAfterDelay(4, () -> land(player));
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, speed(zombie) / before, 1, "After a hop");
                    fall(player, 6);
                });
        helper.runAfterDelay(8, () -> land(player));
        helper.runAfterDelay(
                10,
                () -> {
                    near(helper, speed(zombie) / before, 0.6, "After a fall");
                    done(helper, player);
                });
    }

    private static double speed(Mob mob) {
        return mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    private static void fall(ServerPlayer player, float blocks) {
        player.setOnGround(false);
        player.fallDistance = blocks;
    }

    private static void land(ServerPlayer player) {
        player.setOnGround(true);
        player.fallDistance = 0;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void coldTrailSlowsWhoeverFollows(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.FEET, Items.IRON_BOOTS, "cold_trail", 0.03);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 4);
        Mob cow = mob(helper, EntityType.COW, 4);
        double before = speed(zombie);
        double cows = speed(cow);
        player.setSprinting(true);
        for (int i = 1; i <= 22; i++) {
            double step = i % 2 == 0 ? 0.2 : -0.2;
            helper.runAfterDelay(
                    i,
                    () -> {
                        // Nobody ticks this player, and the trail goes by their age.
                        player.tickCount++;
                        player.setPos(player.position().add(step, 0, 0));
                    });
        }
        helper.runAfterDelay(
                24,
                () -> {
                    near(helper, speed(zombie) / before, 0.7, "On the trail");
                    near(helper, speed(cow) / cows, 1, "A cow on the trail");
                    done(helper, player);
                });
    }

    /** Leaves one spot of a trail where the player stands. */
    private static void sprintOnce(ServerPlayer player) {
        player.setSprinting(true);
        player.tickCount = 100;
        player.setPos(player.position().add(0.2, 0, 0));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTrailCanSetOffAnotherTrail(GameTestHelper helper) {
        ServerPlayer player =
                wearing(
                        helper,
                        EquipmentSlot.FEET,
                        Items.IRON_BOOTS,
                        "slop_armor_test:reaping_trail",
                        0.03);
        player.setItemSlot(
                EquipmentSlot.HEAD,
                rolled(Items.IRON_HELMET, effect("slop_armor_test:grave_trail", 0.03)));
        Mob zombie = mob(helper, EntityType.ZOMBIE, 4);
        Mob husk = mob(helper, EntityType.HUSK, 4);
        double before = speed(husk);
        helper.runAfterDelay(2, () -> sprintOnce(player));
        helper.runAfterDelay(3, () -> player.setSprinting(false));
        helper.runAfterDelay(
                26,
                () -> {
                    helper.assertTrue(zombie.isDeadOrDying(), "The first trail killed nothing");
                    near(helper, speed(husk) / before, 0.7, "On the trail the kill left");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTrailNeverLeavesItselfAgain(GameTestHelper helper) {
        ServerPlayer player =
                wearing(
                        helper,
                        EquipmentSlot.FEET,
                        Items.IRON_BOOTS,
                        "slop_armor_test:endless_trail",
                        0.03);
        Mob zombie = mob(helper, EntityType.ZOMBIE, 4);
        double before = speed(zombie);
        helper.runAfterDelay(2, () -> sprintOnce(player));
        helper.runAfterDelay(3, () -> player.setSprinting(false));
        helper.runAfterDelay(15, () -> near(helper, speed(zombie) / before, 0.7, "On the trail"));
        // 3 seconds of trail, and half of that until the last slowness is gone.
        helper.runAfterDelay(
                99,
                () -> {
                    near(helper, speed(zombie) / before, 1, "After its time");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTrailStaysWhenItsPlayerDiesAndRespawns(GameTestHelper helper) {
        ServerPlayer player =
                wearing(helper, EquipmentSlot.FEET, Items.IRON_BOOTS, "cold_trail", 0.03);
        Vec3 spot = player.position();
        ServerPlayer[] back = new ServerPlayer[1];
        Mob[] foes = new Mob[2];
        double[] speeds = new double[2];
        helper.runAfterDelay(2, () -> sprintOnce(player));
        helper.runAfterDelay(
                4,
                () -> {
                    player.kill();
                    helper.assertTrue(player.isDeadOrDying(), "Still alive");
                    foes[0] = mob(helper, EntityType.ZOMBIE, 4);
                    speeds[0] = speed(foes[0]);
                });
        helper.runAfterDelay(
                16,
                () -> {
                    near(helper, speed(foes[0]) / speeds[0], 0.7, "While dead");
                    back[0] =
                            helper.getLevel()
                                    .getServer()
                                    .getPlayerList()
                                    .respawn(player, false, Entity.RemovalReason.KILLED);
                    back[0].setPos(spot.add(0, 0, 20));
                    // Not hostile by itself: it only counts as after the new body.
                    foes[1] = mob(helper, EntityType.WOLF, 4);
                    foes[1].setTarget(back[0]);
                    speeds[1] = speed(foes[1]);
                });
        helper.runAfterDelay(
                28,
                () -> {
                    near(helper, speed(foes[1]) / speeds[1], 0.7, "After the respawn");
                    done(helper, back[0]);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTrailStaysWhenItsPlayerChangesWorldAndGoesWhenTheyLeave(GameTestHelper helper) {
        ServerPlayer player =
                wearing(
                        helper,
                        EquipmentSlot.FEET,
                        Items.IRON_BOOTS,
                        "slop_armor_test:pushing_trail",
                        0.03);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        Mob[] foes = new Mob[2];
        double[] speeds = new double[2];
        helper.runAfterDelay(2, () -> sprintOnce(player));
        helper.runAfterDelay(
                4,
                () -> {
                    player.teleportTo(nether, 0.5, 100, 0.5, 0, 0);
                    helper.assertTrue(player.level() == nether, "Still here");
                    foes[0] = mob(helper, EntityType.ZOMBIE, 4);
                    speeds[0] = speed(foes[0]);
                });
        helper.runAfterDelay(
                16,
                () -> {
                    near(helper, speed(foes[0]) / speeds[0], 0.7, "From another world");
                    near(
                            helper,
                            foes[0].getDeltaMovement().horizontalDistance(),
                            0,
                            "Pushed from another world");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                });
        helper.runAfterDelay(
                18,
                () -> {
                    foes[1] = mob(helper, EntityType.ZOMBIE, 4);
                    speeds[1] = speed(foes[1]);
                });
        helper.runAfterDelay(
                30,
                () -> {
                    near(helper, speed(foes[1]) / speeds[1], 1, "After they left");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyEffectIsTested(GameTestHelper helper) {
        // A new one needs a test here too.
        int effects =
                (int)
                        helper.getLevel()
                                .registryAccess()
                                .lookupOrThrow(ArmorRegistries.EFFECTS)
                                .listElements()
                                .filter(e -> e.key().location().getNamespace().equals("slop_armor"))
                                .count();
        helper.assertTrue(effects == 8, "There are " + effects + " effects");
        helper.succeed();
    }
}
