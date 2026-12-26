package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;

/** More than one player. */
public final class GroupGameTest implements FabricGameTest {

    private static final Set<UUID> DOWN = Collections.synchronizedSet(new HashSet<>());

    static {
        // As a mod that brings players down says it.
        Downed.when(player -> DOWN.contains(player.getUUID()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void whoeverIsDownComesLastButStaysInTheFight(GameTestHelper helper) {
        Scene scene = new Scene(helper, 469);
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
                    DOWN.add(second.getUUID());
                });
        scene.after(
                Scene.ARRIVED + 30,
                () -> {
                    scene.check(boss.getTarget() == first, "Then to who stands");
                    scene.check(
                            boss.fight()
                                    .picks(boss, 64, Fight.Pick.FARTHEST)
                                    .equals(List.of(first)),
                            "The farthest who stands");
                    scene.check(
                            boss.fight().picks(boss, 64, Fight.Pick.OTHER).equals(List.of(second)),
                            "Nobody else is the other one");
                    scene.check(boss.fight().picks(boss, 64, Fight.Pick.ALL).size() == 2, "All");
                    scene.check(boss.fight().present(boss, 64).size() == 2, "Both count");
                    DOWN.add(first.getUUID());
                });
        scene.after(
                Scene.ARRIVED + 50,
                () -> {
                    scene.check(
                            boss.getTarget() != null && boss.fight().engaged(),
                            "It goes on with all of them down");
                    DOWN.clear();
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
                    scene.near(boss.toughness(), 1.5, 1.0E-6, "Half as much health more");
                    scene.hit(boss, first, 30);
                    scene.near(boss.getHealth(), 140, 0.01, "Each point counts for more");
                    scene.leave(second);
                    scene.near(boss.toughness(), 1.5, 1.0E-6, "It doesn't shrink in a fight");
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
