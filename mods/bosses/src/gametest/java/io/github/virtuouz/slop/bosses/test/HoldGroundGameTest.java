package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Nothing leaps out of a fight, and nobody stays held after it. */
public final class HoldGroundGameTest implements FabricGameTest {
    private static boolean mayLeap(ServerPlayer player) {
        boolean may =
                MayMove.refusal(
                                new MayMove.Request(
                                        player,
                                        ResourceLocation.parse("slop_armor:flow"),
                                        Optional.empty()))
                        .isEmpty();
        // Whoever is held is in the fight, for every mod that asks, and nobody else is.
        if (may == BossFights.includes(player)) {
            throw new GameTestAssertException("In the fight or not: the answers differ");
        }
        return may;
    }

    /** The placeholder has no arena, so all that counts is where it is just now. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aBossThatWandersTakesItsFightAlong(GameTestHelper helper) {
        Scene scene = new Scene(helper, 46);
        ServerPlayer fighter = scene.player(-6, 8);
        ServerPlayer onlooker = scene.player(6, 8);
        onlooker.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        Boss boss = scene.still("placeholder", 0, 0);
        double range = boss.settings().calmRange();
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.check(mayLeap(onlooker), "Who isn't in the fight is held");
                    scene.hit(boss, fighter, 20);
                    scene.check(!mayLeap(fighter), "Who fights leaps away");
                    scene.check(Choices.locked(fighter), "Free to reorder during a boss fight");
                    scene.check(!Choices.locked(onlooker), "Onlooker caught in the fight");
                    // Both walk on together, far from where it began.
                    boss.setPos(boss.position().add(20, 0, 20));
                    scene.move(fighter, boss.position().add(3, 0, 0));
                    scene.check(!mayLeap(fighter), "Free once it wandered off");
                    scene.move(fighter, boss.position().add(range + 5, 0, 0));
                    scene.check(mayLeap(fighter), "Held out of its range");
                    scene.move(fighter, boss.position().add(3, 0, 0));
                    scene.check(!mayLeap(fighter), "Free after coming back");
                    scene.hit(boss, fighter, 100_000);
                    scene.check(boss.isDeadOrDying(), "It lives");
                    scene.check(mayLeap(fighter), "Held by a dead boss");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void nobodyStaysHeldAfterDyingOrLeaving(GameTestHelper helper) {
        Scene scene = new Scene(helper, 47);
        ServerPlayer dies = scene.player(-6, 8);
        ServerPlayer leaves = scene.player(6, 8);
        ServerPlayer travels = scene.player(0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    for (ServerPlayer player : new ServerPlayer[] {dies, leaves, travels}) {
                        scene.hit(boss, player, 5);
                        scene.check(!mayLeap(player), "Not held in the fight");
                    }
                    dies.setHealth(0);
                    scene.check(mayLeap(dies), "Held while dead");
                    ServerPlayer again =
                            scene.level
                                    .getServer()
                                    .getPlayerList()
                                    .respawn(dies, false, Entity.RemovalReason.KILLED);
                    scene.check(mayLeap(again), "Held after a respawn far away");

                    scene.leave(leaves);
                    scene.check(mayLeap(leaves), "Held after leaving the game");

                    var nether =
                            scene.level
                                    .getServer()
                                    .getLevel(net.minecraft.world.level.Level.NETHER);
                    travels.teleportTo(nether, 0, 100, 0, 0, 0);
                    scene.check(mayLeap(travels), "Held in another world");
                    scene.level.getServer().getPlayerList().remove(again);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aBossThatGivesUpOrGoesAwayHoldsNobody(GameTestHelper helper) {
        Scene scene = new Scene(helper, 48);
        ServerPlayer player = scene.player(-6, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, player, 5);
                    scene.check(!mayLeap(player), "Not held in the fight");
                    boss.giveUp();
                    scene.check(mayLeap(player), "Held after it gave up");
                    scene.hit(boss, player, 5);
                    scene.check(!mayLeap(player), "Not held in the next fight");
                    boss.discard();
                    scene.check(mayLeap(player), "Held by a boss that is gone");
                    scene.end();
                });
    }
}
