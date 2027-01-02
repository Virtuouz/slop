package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** Two server connections, with actions delivered three ticks (150 ms) after input. */
public final class WeaponActionsGameTest implements FabricGameTest {
    private record Pair(ServerPlayer a, ServerPlayer b, long sent) {
        Pair(GameTestHelper test) {
            this(
                    StaggerGameTest.player(test),
                    StaggerGameTest.player(test),
                    test.getLevel().getServer().getTickCount());
        }

        void delayed(GameTestHelper test, Runnable check) {
            test.runAfterDelay(
                    3,
                    () -> {
                        try {
                            check.run();
                        } catch (RuntimeException | Error failure) {
                            close(test);
                            throw failure;
                        }
                    });
            test.runAfterDelay(
                    10,
                    () -> {
                        close(test);
                        test.succeed();
                    });
        }

        void close(GameTestHelper test) {
            var players = test.getLevel().getServer().getPlayerList();
            players.remove(a);
            players.remove(b);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void chargeStrength(GameTestHelper test) {
        var pair = new Pair(test);
        var hold = new WeaponActions.Hold(pair.sent, 6);
        var other = new WeaponActions.Hold(pair.sent, 3);
        pair.delayed(
                test,
                () -> {
                    long now = test.getLevel().getServer().getTickCount();
                    test.assertTrue(
                            hold.release(now) == .5 && hold.release(now) == 0, "One release");
                    test.assertTrue(other.release(now) == 1, "Independent second charge");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void parrySource(GameTestHelper test) {
        var pair = new Pair(test);
        WeaponActions.guard(pair.a, 2, 3, 4);
        var parry = new WeaponActions.Parry(pair.sent + 2, pair.sent + 5);
        test.assertTrue(!parry.catchHit(pair.b.getUUID(), pair.sent, 4), "Early parry");
        pair.delayed(
                test,
                () -> {
                    long now = test.getLevel().getServer().getTickCount();
                    pair.a.setYHeadRot(0);
                    pair.b.setPos(pair.a.position().add(0, 0, 1));
                    var amount =
                            new io.github.virtuouz.slop.combat.impl.Blocks.Amount() {
                                private float value = 5;

                                public float get() {
                                    return value;
                                }

                                public void set(float number) {
                                    value = number;
                                }
                            };
                    test.assertTrue(
                            io.github.virtuouz.slop.combat.impl.Blocks.hit(
                                    pair.a,
                                    pair.b.damageSources().playerAttack(pair.b),
                                    false,
                                    amount),
                            "Incoming attack");
                    test.assertTrue(
                            WeaponActions.counter(pair.a, pair.b.getUUID())
                                    && !WeaponActions.counter(pair.a, pair.b.getUUID()),
                            "Counter consumed once");
                    test.assertTrue(parry.catchHit(pair.b.getUUID(), now, 4), "Catch during parry");
                    test.assertTrue(
                            !parry.counter(pair.a.getUUID(), now)
                                    && parry.counter(pair.b.getUUID(), now)
                                    && !parry.counter(pair.b.getUUID(), now),
                            "One counter against attacker");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void returnToMovingOwner(GameTestHelper test) {
        var pair = new Pair(test);
        var flight = new WeaponActions.Flight();
        var target = pair.b.getUUID();
        Vec3 launch = pair.a.getEyePosition();
        test.assertTrue(flight.hit(target) && !flight.hit(target), "One outbound hit");
        pair.delayed(
                test,
                () -> {
                    pair.a.setPos(pair.a.position().add(1, 0, 0));
                    var caught = flight.home(launch.add(0, 0, 5), pair.a, 1);
                    test.assertTrue(
                            caught.distanceTo(pair.a.getEyePosition()) < 1e-6
                                    && caught.distanceTo(launch) > .5
                                    && flight.hit(target)
                                    && !flight.hit(target),
                            "One return hit and a moving catch");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void slackChain(GameTestHelper test) {
        var pair = new Pair(test);
        pair.delayed(
                test,
                () -> {
                    var hand = pair.a.getEyePosition();
                    var head = pair.b.getEyePosition().add(2, 0, 0);
                    test.assertTrue(
                            WeaponActions.chain(hand, head, 4, .5).y < hand.y, "Slack hangs down");
                    test.assertTrue(
                            WeaponActions.chain(hand, head, 4, 1).distanceTo(head) < 1e-6,
                            "Head stays attached");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void pullLeavesBossInPlace(GameTestHelper test) {
        var pair = new Pair(test);
        var pig = test.spawnWithNoFreeWill(EntityType.PIG, new Vec3(1.5, 2, 3.5));
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 3.5));
        pair.delayed(
                test,
                () -> {
                    test.assertTrue(
                            !WeaponActions.pull(pig, pair.a.position(), .4), "Boss stays put");
                    test.assertTrue(
                            WeaponActions.pull(zombie, pair.b.position(), .4),
                            "Ordinary victim moves");
                    test.assertTrue(
                            WeaponActions.pull(pair.a, zombie.position(), .4), "Owner can reel in");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void sharedStagger(GameTestHelper test) {
        var pair = new Pair(test);
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 3.5));
        test.setBlock(4, 1, 3, net.minecraft.world.level.block.Blocks.STONE);
        pair.delayed(
                test,
                () -> {
                    zombie.setOnGround(true);
                    Stagger.add(zombie, pair.a, 12);
                    test.assertTrue(Knockdown.points(zombie) == 12, "Middle impact");
                    Stagger.add(zombie, pair.b, 100);
                    test.assertTrue(Knockdown.active(zombie), "Knockdown impact");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "weapon_actions")
    public void marksExpire(GameTestHelper test) {
        var pair = new Pair(test);
        var mark = ResourceLocation.fromNamespaceAndPath("slop_combat_test", "opening");
        pair.delayed(
                test,
                () -> {
                    States.give(pair.b, mark, pair.a, null, false);
                    test.assertTrue(
                            States.count(pair.b, mark, pair.a) == 1
                                    && States.count(pair.a, mark, pair.b) == 0,
                            "Opening belongs to victim");
                });
        test.runAfterDelay(
                9,
                () -> test.assertTrue(States.count(pair.b, mark, pair.a) == 0, "Opening expires"));
    }
}
