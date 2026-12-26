package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.impl.loot.BagStore;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** More than one player. */
public final class GroupGameTest implements FabricGameTest {
    private static final ResourceLocation BAG =
            ResourceLocation.fromNamespaceAndPath("slop_bosses", "placeholder");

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
                    scene.near(boss.toughness(), 1.5, 1.0E-6, "Half as much health more");
                    scene.hit(boss, first, 30);
                    scene.near(boss.getHealth(), 140, 0.01, "Each point counts for more");
                    scene.leave(second);
                    scene.near(boss.toughness(), 1.5, 1.0E-6, "It doesn't shrink in a fight");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void itDropsOnceAndEveryoneWhoTookPartGetsABag(GameTestHelper helper) {
        Scene scene = new Scene(helper, 41);
        ServerPlayer killer = scene.player(-10, 12);
        ServerPlayer scratched = scene.player(10, 12);
        ServerPlayer struck = scene.player(6, 14);
        ServerPlayer fallen = scene.player(-6, 14);
        ServerPlayer gone = scene.player(3, 15);
        ServerPlayer onlooker = scene.player(0, 16);
        Boss boss = scene.still("placeholder", 0, 0);
        scene.after(
                // Players can't be hurt in the first three seconds after joining.
                Scene.ARRIVED + 10,
                () -> {
                    boss.fight().join(onlooker.getUUID(), scene.level.getGameTime());
                    // The least there is counts as much as the most.
                    scene.hit(boss, scratched, 1);
                    scene.hit(boss, gone, 5);
                    scene.leave(gone);
                    struck.hurt(scene.level.damageSources().mobAttack(boss), 1);
                    // The first and only blow that this one was part of.
                    fallen.hurt(scene.level.damageSources().mobAttack(boss), 1000);
                    scene.check(fallen.isDeadOrDying(), "Dead");
                    scene.hit(boss, killer, 1000);
                    scene.check(boss.isDeadOrDying(), "Defeated: " + boss.getHealth());

                    List<ItemEntity> drops =
                            scene.drops(boss).stream()
                                    .filter(drop -> drop.getItem().is(Items.DIAMOND))
                                    .toList();
                    scene.check(drops.size() == 1, "One set, not " + drops.size());
                    scene.check(
                            !drops.getFirst().saveWithoutId(new CompoundTag()).contains("Owner"),
                            "For whoever takes it");
                    for (ServerPlayer player : List.of(killer, scratched, struck)) {
                        scene.check(bags(player) == 1, "One bag each");
                    }
                    scene.check(bags(onlooker) == 0, "None for looking on");
                    BagStore waiting = BagStore.of(scene.level.getServer());
                    for (ServerPlayer player : List.of(fallen, gone)) {
                        scene.check(
                                waiting.of(player.getUUID()).equals(Map.of(BAG, 1)),
                                "One waits for the dead and the one who left");
                    }
                    scene.check(waiting.of(onlooker.getUUID()).isEmpty(), "None waits");
                    scene.end();
                });
    }

    private static int bags(ServerPlayer player) {
        return player.getInventory().items.stream()
                .filter(stack -> Bags.kind(stack).filter(BAG::equals).isPresent())
                .mapToInt(ItemStack::getCount)
                .sum();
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
