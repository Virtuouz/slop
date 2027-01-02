package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.ShieldCover;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

public final class ShieldGameTest implements FabricGameTest {

    @GameTest(template = EMPTY_STRUCTURE)
    public void ramStopsAtBigTarget(GameTestHelper test) {
        test.setBlock(3, 1, 2, net.minecraft.world.level.block.Blocks.STONE);
        test.setBlock(3, 1, 3, net.minecraft.world.level.block.Blocks.STONE);
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.RAVAGER, FRONT);
        var start = player.position();
        var target = mob.position();
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setOnGround(true);
        test.assertTrue(Blocks.skill(player, 2), "ram");
        test.runAfterDelay(
                17,
                () -> {
                    test.assertTrue(
                            StaggerBars.points(mob) == 15
                                    && !StaggerBars.open(mob)
                                    && mob.position().equals(target)
                                    && player.position().equals(start),
                            "only stagger points");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ramCarriesFirst(GameTestHelper test) {
        for (int z = 0; z <= 6; z++)
            test.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        var player = knight(test);
        var first = test.spawnWithNoFreeWill(EntityType.HUSK, FRONT);
        var second = test.spawnWithNoFreeWill(EntityType.HUSK, FRONT.add(.5, 0, 1));
        var start = player.position();
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setOnGround(true);
        test.assertTrue(Blocks.skill(player, 2), "ram");
        test.runAfterDelay(
                22,
                () -> {
                    test.assertTrue(
                            first.getZ() > player.getZ()
                                    && Math.abs(second.getX() - start.x) > 1
                                    && !StaggerBars.open(first),
                            "carry and push");
                    player.stopUsingItem();
                    double z = player.getZ();
                    test.runAfterDelay(
                            3,
                            () -> {
                                test.assertTrue(player.getZ() == z, "release");
                                player.server.getPlayerList().remove(player);
                                test.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void edge(GameTestHelper test) {
        var player = knight(test);
        player.setPos(player.position().add(0, 5, 0));
        player.setOnGround(true);
        player.startUsingItem(InteractionHand.OFF_HAND);
        double z = player.getZ();
        test.assertTrue(Blocks.skill(player, 2), "ram");
        test.runAfterDelay(
                4,
                () -> {
                    test.assertTrue(player.getZ() == z, "deep drop");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wallLimit(GameTestHelper test) {
        var player = knight(test);
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setOnGround(true);
        test.assertTrue(Blocks.skill(player, 3), "wall");
        test.runAfterDelay(79, () -> test.assertTrue(Blocks.wall(player), "still planted"));
        test.runAfterDelay(
                82,
                () -> {
                    test.assertTrue(!Blocks.wall(player) && !Blocks.skill(player, 3), "timeout");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void planted(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setOnGround(true);
        test.assertTrue(Blocks.skill(player, 3) && Blocks.wall(player), "wall");
        test.assertTrue(
                !Blocks.attack(player, Steering.NONE) && !Blocks.skill(player, 2), "planted");
        var start = mob.getZ();
        player.stopUsingItem();
        mob.setNoGravity(true);
        test.assertTrue(!Blocks.wall(player) && mob.getZ() == start, "windup");
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(!Blocks.skill(player, 3), "cooldown");
        test.runAfterDelay(
                6,
                () -> {
                    test.assertTrue(Math.abs(mob.getZ() - start - 2) < .01, "release");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 840)
    public void sprint(GameTestHelper test) {
        for (int z = 0; z <= 6; z++)
            test.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        for (int i = 0; i < 20; i++) {
            int at = i * 40 + 1;
            test.runAfterDelay(
                    at,
                    () -> {
                        var player = knight(test);
                        var mob = test.spawn(EntityType.ZOMBIE, FRONT);
                        mob.setBaby(false);
                        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                        mob.setTarget(player);
                        player.setOnGround(true);
                        test.assertTrue(
                                !Blocks.attack(player, Steering.NONE, true, false),
                                "no raised shield");
                        double start = player.getZ();
                        player.startUsingItem(InteractionHand.OFF_HAND);
                        test.assertTrue(
                                Blocks.attack(player, Steering.NONE, true, false), "sprint");
                        test.runAfterDelay(
                                18,
                                () -> {
                                    test.assertTrue(StaggerBars.interrupted(mob), "run over");
                                    test.assertTrue(
                                            !Blocks.attack(player, Steering.NONE, true, false),
                                            "cooldown");
                                });
                        test.runAfterDelay(
                                33,
                                () -> {
                                    test.assertTrue(
                                            Math.abs(player.getZ() - start - 4) < .01,
                                            "travel " + (player.getZ() - start));
                                    mob.discard();
                                    player.server.getPlayerList().remove(player);
                                });
                    });
        }
        test.runAfterDelay(805, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void feet(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.HUSK, FRONT);
        mob.setNoGravity(true);
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.setBlock(3, 1, 1, net.minecraft.world.level.block.Blocks.STONE);
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        test.assertTrue(
                !Blocks.skill(player, 2) && !Blocks.attack(player, Steering.NONE, false, true),
                "no ram or drop");
        test.assertTrue(
                Blocks.attack(player, Steering.NONE)
                        && !StaggerBars.interrupted(mob)
                        && !StaggerBars.open(mob),
                "feet");
        var from = player.position();
        test.runAfterDelay(2, () -> player.setPos(from.add(0, 0, .5)));
        test.runAfterDelay(
                22,
                () -> {
                    test.assertTrue(StaggerBars.interrupted(mob), "trip contact");
                    test.assertTrue(player.distanceToSqr(from) < .001, "held");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drop(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.HUSK, FRONT);
        mob.setNoGravity(true);
        player.startUsingItem(InteractionHand.OFF_HAND);
        player.setOnGround(false);
        test.assertTrue(!Blocks.attack(player, Steering.NONE, true, false), "air sprint");
        test.assertTrue(
                Blocks.attack(player, Steering.NONE, false, true)
                        && player.getDeltaMovement().y < 0
                        && !StaggerBars.open(mob),
                "fall");
        player.setOnGround(true);
        test.runAfterDelay(
                20,
                () -> {
                    test.assertTrue(StaggerBars.open(mob), "landing");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 840)
    public void ram(GameTestHelper test) {
        for (int z = 0; z <= 6; z++)
            test.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        for (int y = 2; y <= 4; y++)
            test.setBlock(3, y, 6, net.minecraft.world.level.block.Blocks.STONE);
        for (int i = 0; i < 20; i++) {
            int at = i * 40 + 1;
            test.runAfterDelay(
                    at,
                    () -> {
                        var player = knight(test);
                        var mob = test.spawn(EntityType.ZOMBIE, FRONT);
                        mob.setBaby(false);
                        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                        mob.setTarget(player);
                        player.setOnGround(true);
                        test.assertTrue(!Blocks.skill(player, 2), "no raised shield");
                        player.startUsingItem(InteractionHand.OFF_HAND);
                        test.assertTrue(Blocks.skill(player, 2), "ram");
                        test.runAfterDelay(
                                37,
                                () -> {
                                    test.assertTrue(
                                            StaggerBars.open(mob),
                                            "wall opening "
                                                    + mob.position().subtract(player.position()));
                                    test.assertTrue(!Blocks.skill(player, 2), "cooldown");
                                    mob.discard();
                                    player.server.getPlayerList().remove(player);
                                });
                    });
        }
        test.runAfterDelay(805, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cover(GameTestHelper test) {
        var knight = knight(test);
        var friend = knight(test);
        friend.setPos(knight.position().add(0, 0, -1));
        var team = knight.getScoreboard().addPlayerTeam("cover1191");
        for (var p : java.util.List.of(knight, friend))
            p.getScoreboard().addPlayerToTeam(p.getScoreboardName(), team);
        knight.startUsingItem(InteractionHand.OFF_HAND);
        var foe = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        float hp = friend.getHealth();
        friend.hurt(friend.damageSources().mobAttack(foe), 6);
        test.assertTrue(friend.getHealth() == hp - 3, "half");

        knight.setOnGround(true);
        test.assertTrue(Blocks.skill(knight, 3), "plant");
        test.assertTrue(
                ShieldCover.protect(friend, friend.damageSources().mobAttack(foe), 6) == 0,
                "front");
        test.assertTrue(
                ShieldCover.protect(friend, friend.damageSources().explosion(foe, foe), 6) == 3,
                "explosion");
        var arrow =
                new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, friend.level());
        var tag = arrow.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        tag.putByte("PierceLevel", (byte) 1);
        arrow.load(tag);
        arrow.setPos(friend.getEyePosition());
        arrow.setDeltaMovement(0, 0, -1);
        test.assertTrue(
                ShieldCover.protect(friend, friend.damageSources().arrow(arrow, foe), 6) == 3,
                "pierce");
        arrow.setDeltaMovement(0, 0, 1);
        test.assertTrue(
                ShieldCover.protect(friend, friend.damageSources().arrow(arrow, foe), 6) == 6,
                "rear");
        knight.getScoreboard().removePlayerTeam(team);
        if (knight.server.isPvpAllowed())
            test.assertTrue(
                    ShieldCover.protect(friend, friend.damageSources().mobAttack(foe), 6) == 6,
                    "hostile");
        for (var p : java.util.List.of(knight, friend)) p.server.getPlayerList().remove(p);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void repeatBashOnlyPushes(GameTestHelper test) {
        var player = knight(test);
        player.startUsingItem(InteractionHand.OFF_HAND);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        mob.setNoGravity(true);
        test.assertTrue(Blocks.attack(player, Steering.NONE) && !StaggerBars.open(mob), "windup");
        test.runAfterDelay(11, () -> test.assertTrue(StaggerBars.open(mob), "first contact"));
        test.runAfterDelay(
                35,
                () -> {
                    mob.setPos(player.position().add(0, 0, 1.3));
                    mob.setDeltaMovement(Vec3.ZERO);
                    test.assertTrue(Blocks.attack(player, Steering.NONE), "second bash");
                    test.runAfterDelay(
                            10,
                            () -> {
                                test.assertTrue(
                                        !StaggerBars.open(mob)
                                                && (mob.getDeltaMovement().z > 0
                                                        || mob.getZ() > player.getZ() + 1.3),
                                        "push without renewal");
                                player.server.getPlayerList().remove(player);
                                test.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void releaseCancelsCounter(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        mob.doHurtTarget(player);
        player.stopUsingItem();
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(!Blocks.attack(player, Steering.of(-1, 0)), "released");
        player.server.getPlayerList().remove(player);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bigEnemy(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.RAVAGER, FRONT);
        mob.setNoGravity(true);
        var at = mob.position();
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(Blocks.attack(player, Steering.NONE), "attack");
        test.runAfterDelay(
                11,
                () -> {
                    test.assertTrue(
                            !StaggerBars.open(mob) && StaggerBars.points(mob) == 15, "points only");
                    test.assertTrue(
                            mob.position().equals(at)
                                    && mob.getDeltaMovement().horizontalDistanceSqr() == 0,
                            "no displacement");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void earnedSide(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        mob.setNoGravity(true);
        mob.setPos(player.position().add(0, 0, 1.3));
        player.startUsingItem(InteractionHand.OFF_HAND);
        Blocks.steer(player, Steering.of(0, 1));
        mob.doHurtTarget(player);
        Blocks.steer(player, Steering.of(0, -1));
        var health = mob.getHealth();
        test.assertTrue(
                Blocks.attack(player, Steering.of(-1, 0)), "counter precedes reserved back");
        test.runAfterDelay(
                12,
                () -> {
                    test.assertTrue(
                            mob.getHealth() < health && player.isBlocking(), "last direction");
                    test.assertTrue(!Blocks.attack(player, Steering.NONE), "single spend");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void normalCounter(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        mob.setNoGravity(true);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        test.runAfterDelay(
                9,
                () -> {
                    double before = io.github.virtuouz.slop.combat.api.Stamina.get(player);
                    mob.doHurtTarget(player);
                    test.assertTrue(
                            io.github.virtuouz.slop.combat.api.Stamina.get(player) < before,
                            "ordinary catch paid");
                });
        test.runAfterDelay(
                23,
                () -> {
                    var health = mob.getHealth();
                    test.assertTrue(!StaggerBars.open(mob), "ordinary guard");
                    test.assertTrue(
                            Blocks.attack(player, Steering.of(-1, 0)),
                            "counter accepted on tick 14");
                    test.runAfterDelay(
                            19,
                            () -> {
                                test.assertTrue(
                                        mob.getHealth() < health,
                                        "thrust at " + mob.position().subtract(player.position()));
                                player.server.getPlayerList().remove(player);
                                test.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void expired(GameTestHelper test) {
        var player = knight(test);
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        mob.doHurtTarget(player);
        test.runAfterDelay(
                22,
                () -> {
                    test.assertTrue(!Blocks.attack(player, Steering.of(-1, 0)), "expired");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wall(GameTestHelper test) {
        var player = knight(test);
        for (int y = 1; y <= 4; y++)
            test.setBlock(3, y, 2, net.minecraft.world.level.block.Blocks.STONE);
        test.setBlock(3, 1, 1, net.minecraft.world.level.block.Blocks.STONE);
        player.setOnGround(true);
        var start = player.position();
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(Blocks.attack(player, Steering.of(1, 0)), "step");
        test.runAfterDelay(
                9,
                () -> {
                    test.assertTrue(player.getZ() - start.z < .3 && !StaggerBars.open(mob), "wall");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void advance(GameTestHelper test) {
        var player = knight(test);
        for (int z = 0; z < 7; z++)
            test.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        player.setOnGround(true);
        var start = player.position();
        var mob = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(Blocks.attack(player, Steering.of(1, 0)), "advance accepted");
        // Vanilla replies to a position update with onGround false even on this stone floor.
        test.runAfterDelay(2, () -> player.setOnGround(false));
        test.runAfterDelay(
                26,
                () -> {
                    test.assertTrue(
                            Math.abs(player.getZ() - start.z - 2.5) < .02,
                            "advance distance " + player.position().subtract(start));
                    test.assertTrue(
                            mob.getZ() > player.getZ()
                                    && StaggerBars.open(mob)
                                    && player.isBlocking(),
                            "drive");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 650)
    public void bashes(GameTestHelper test) {
        var player = knight(test);
        test.assertTrue(!Blocks.attack(player, Steering.NONE), "guard down");
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(!Blocks.attack(player, Steering.of(-1, 0)), "back reserved");
        for (int i = 0; i < 20; i++) {
            test.runAfterDelay(
                    1 + i * 30,
                    () -> {
                        var mob = test.spawn(EntityType.ZOMBIE, FRONT);
                        mob.setPos(player.position().add(0, 0, 1.4));
                        mob.setBaby(false);
                        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                        mob.setNoGravity(true);
                        double before = mob.getZ();
                        test.assertTrue(Blocks.attack(player, Steering.NONE), "bash");
                        test.assertTrue(!Blocks.attack(player, Steering.NONE), "recovery");
                        test.runAfterDelay(
                                10,
                                () -> {
                                    test.assertTrue(
                                            player.isBlocking() && StaggerBars.open(mob),
                                            "closed and open");
                                    test.assertTrue(
                                            mob.getZ() > before || mob.getDeltaMovement().z > 0,
                                            "push");
                                    mob.discard();
                                });
                    });
        }
        test.runAfterDelay(
                605,
                () -> {
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rim(GameTestHelper test) {
        var player = knight(test);
        player.startUsingItem(InteractionHand.OFF_HAND);
        var left = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        left.setNoGravity(true);
        var right = test.spawnWithNoFreeWill(EntityType.ZOMBIE, FRONT);
        right.setNoGravity(true);
        left.setPos(player.position().add(1.4, 0, .4));
        right.setPos(player.position().add(-1.4, 0, .4));
        test.assertTrue(Blocks.attack(player, Steering.of(0, 1)), "sweep");
        test.runAfterDelay(
                12,
                () -> {
                    test.assertTrue(
                            StaggerBars.open(left) && !StaggerBars.open(right), "left only");
                    test.assertTrue(player.isBlocking(), "closed");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void ordinaryGuard(GameTestHelper test) {
        guards(test, null);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void front(GameTestHelper test) {
        guards(test, StepWay.FORWARD);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void left(GameTestHelper test) {
        guards(test, StepWay.LEFT);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void right(GameTestHelper test) {
        guards(test, StepWay.RIGHT);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void back(GameTestHelper test) {
        guards(test, StepWay.BACK);
    }

    private static void guards(GameTestHelper test, StepWay way) {
        var player = knight(test);
        for (int i = 0; i < 20; ++i) {
            int start = i * 21 + 1;
            test.runAfterDelay(start, () -> player.startUsingItem(InteractionHand.OFF_HAND));
            test.runAfterDelay(
                    start + (way == null ? 9 : 2),
                    () -> {
                        var mob = test.spawn(EntityType.ZOMBIE, FRONT);
                        mob.setBaby(false);
                        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                        mob.setPos(player.position().add(0, 0, 1.3));
                        var origin = mob.position();
                        if (way != null)
                            Blocks.steer(
                                    player,
                                    new Steering(
                                            way == StepWay.LEFT || way == StepWay.RIGHT
                                                    ? StepWay.NONE
                                                    : way,
                                            way == StepWay.LEFT || way == StepWay.RIGHT
                                                    ? way
                                                    : StepWay.NONE));
                        player.invulnerableTime = 0;
                        float health = player.getHealth();
                        mob.doHurtTarget(player);
                        test.assertTrue(
                                player.isBlocking() && player.getHealth() == health, "blocked");
                        test.assertTrue(
                                mob.hurtTime == 0 && mob.getHealth() == mob.getMaxHealth(),
                                "blocking must not hurt the attacker");
                        test.assertTrue(
                                StaggerBars.open(mob) == (way != null), "perfect only " + way);
                        if (way == StepWay.FORWARD)
                            test.assertTrue(
                                    Math.abs(mob.getZ() - origin.z - 2) < .01, "two blocks");
                        if (way == StepWay.BACK)
                            test.assertTrue(mob.getZ() < player.getZ(), "behind");
                        if (way == StepWay.LEFT || way == StepWay.RIGHT) {
                            test.assertTrue(
                                    mob.position().subtract(player.position()).dot(way.in(0)) > 1,
                                    "past");
                            test.assertTrue(mob.getLookAngle().dot(way.in(0)) > .8, "turned");
                        }
                        player.stopUsingItem();
                        mob.discard();
                    });
        }
        test.runAfterDelay(
                421,
                () -> {
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arrow(GameTestHelper test) {
        var player = knight(test);
        player.startUsingItem(InteractionHand.OFF_HAND);
        var shot =
                new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, player.level());
        shot.setPos(player.getEyePosition().add(0, 0, 1.5));
        shot.setDeltaMovement(.1, 0, -2);
        player.level().addFreshEntity(shot);
        shot.tick();
        test.assertTrue(
                shot.getOwner() == player && shot.getDeltaMovement().z > 1.8, "returned arrow");
        shot.discard();
        player.server.getPlayerList().remove(player);
        test.succeed();
    }

    private static final Vec3 FRONT = new Vec3(3.5, 2, 3);

    @GameTest(template = EMPTY_STRUCTURE)
    public void braceOnlyWithTrialPair(GameTestHelper test) {
        var player = knight(test);
        test.assertTrue(!ShieldRules.braced(player), "guard down");
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(ShieldRules.braced(player), "raised");
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        test.assertTrue(!ShieldRules.braced(player), "weapon change");
        player.stopUsingItem();
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(!ShieldRules.braced(player), "default off");
        player.server.getPlayerList().remove(player);
        test.succeed();
    }

    private static ServerPlayer knight(GameTestHelper test) {
        var player = StaggerGameTest.player(test);
        // Let vanilla spawn protection expire before the first contact.
        for (int i = 0; i < 61; i++) player.tick();
        var shield = new ItemStack(Items.SHIELD);
        CustomData.update(
                DataComponents.CUSTOM_DATA, shield, tag -> tag.putBoolean("slop_knight", true));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        player.setItemSlot(EquipmentSlot.OFFHAND, shield);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void opening(GameTestHelper test) {
        var player = knight(test);
        var target = test.spawnWithNoFreeWill(EntityType.HUSK, FRONT);
        var boss = test.spawnWithNoFreeWill(EntityType.PIG, FRONT);
        test.assertTrue(
                !StaggerBars.expose(boss, player, true) && StaggerBars.points(boss) == 15,
                "boss bar");
        test.assertTrue(StaggerBars.expose(target, player, true), "first bash");
        test.assertTrue(!StaggerBars.expose(target, player, false), "no renewal");
        player.invulnerableTime = 0;
        float health = player.getHealth();
        target.doHurtTarget(player);
        test.assertTrue(player.getHealth() == health, "no attack");
        var victim = test.spawnWithNoFreeWill(EntityType.COW, FRONT);
        StaggerBars.expose(victim, player, true);
        victim.hurt(player.damageSources().playerAttack(player), 4);
        test.assertTrue(victim.getHealth() == 4, "damage bonus");
        test.runAfterDelay(
                30,
                () -> {
                    test.assertTrue(
                            !StaggerBars.open(target) && !StaggerBars.expose(target, player, true),
                            "push only");
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }
}
