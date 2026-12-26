package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;

/** More than one player. */
public final class GroupGameTest implements FabricGameTest {
    /** On every boss, not only on Bula. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void nobodysBlowIsInTheWayOfAnothers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 49);
        ServerPlayer first = scene.player(-6, 8);
        ServerPlayer second = scene.player(6, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    var from = scene.level.damageSources();
                    scene.check(boss.hurt(from.playerAttack(first), 20), "The first");
                    scene.check(boss.hurt(from.playerAttack(second), 20), "The second as well");
                    float left = boss.getHealth();
                    scene.check(!boss.hurt(from.playerAttack(first), 20), "The first again");
                    scene.check(!boss.hurt(from.playerAttack(second), 20), "The second again");
                    scene.near(boss.getHealth(), left, 0, "One each");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aSecondPlayerMakesItTougher(GameTestHelper helper) {
        Scene scene = new Scene(helper, 40);
        ServerPlayer first = scene.player(-6, 8);
        ServerPlayer second = scene.player(6, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, first, 20);
                    scene.near(boss.toughness(), 1, 0, "Alone");
                    scene.hit(boss, second, 20);
                    scene.near(boss.toughness(), 2, 1.0E-6, "As much health again");
                    scene.hit(boss, first, 30);
                    scene.near(boss.getHealth(), 145, 0.01, "Each point counts for more");
                    scene.leave(second);
                    scene.near(boss.toughness(), 2, 1.0E-6, "It doesn't shrink in a fight");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void everyoneWhoDidEnoughGetsTheirOwnLoot(GameTestHelper helper) {
        Scene scene = new Scene(helper, 41);
        ServerPlayer first = scene.player(-10, 12);
        ServerPlayer second = scene.player(10, 12);
        ServerPlayer onlooker = scene.player(0, 16);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, onlooker, 2);
                    scene.hit(boss, second, 120);
                    scene.hit(boss, first, 1000);
                    scene.check(boss.isDeadOrDying(), "Dead: " + boss.getHealth());
                    List<ItemEntity> drops = scene.drops(boss);
                    scene.check(drops.size() == 2, "Two sets, not " + drops.size());
                    scene.check(
                            drops.stream().allMatch(drop -> drop.getItem().is(Items.DIAMOND)),
                            "The placeholder's diamond");
                    List<java.util.UUID> owners =
                            drops.stream()
                                    .map(drop ->
                                            drop.saveWithoutId(new CompoundTag()).getUUID("Owner"))
                                    .toList();
                    scene.check(
                            owners.contains(first.getUUID()) && owners.contains(second.getUUID()),
                            "One for each of the two");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void goesOnWithWhoeverStays(GameTestHelper helper) {
        Scene scene = new Scene(helper, 42);
        ServerPlayer first = scene.player(-6, 8);
        ServerPlayer second = scene.player(6, 16);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    scene.hit(boss, second, 30);
                    scene.hit(boss, first, 5);
                });
        scene.after(
                Scene.ARRIVED + 12,
                () -> {
                    scene.check(boss.getTarget() == second, "It turns to who hurts it most");
                    scene.check(
                            boss.fight().picks(boss, 64, Fight.Pick.OTHER).equals(List.of(first)),
                            "The other one");
                    scene.check(
                            boss.fight()
                                    .picks(boss, 64, Fight.Pick.FARTHEST)
                                    .equals(List.of(second)),
                            "The farthest one");
                    scene.check(boss.fight().picks(boss, 64, Fight.Pick.ALL).size() == 2, "Both");
                    scene.leave(second);
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.check(boss.getTarget() == first, "Then to the one left");
                    scene.check(boss.fight().engaged() && boss.getHealth() < 200, "No reset");
                    scene.end();
                });
    }
}
