package io.github.virtuouz.slop.core.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class SharedInterfaceGameTest implements FabricGameTest {
    /**
     * One test, because registrations last for the whole run: the calls with nobody registered have
     * to come first.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void sharedInterfaceWorksWithAndWithoutListeners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob mob = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        new GameProfile(UUID.randomUUID(), "interface-test"),
                        ClientInformation.createDefault());
        LootRequest request =
                new LootRequest(
                        new ScoreRange(0, 265),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty());

        helper.assertFalse(CombatSignals.isActive(), "No engine is installed");
        fireAll(mob, player);
        Stagger.add(mob, player, 15);
        helper.assertTrue(Stagger.target(mob).isEmpty(), "Nobody gave the mob a bar");
        helper.assertFalse(WeakStates.isExposed(mob), "Nobody knows of a weak state");
        helper.assertTrue(
                LootRequests.create(request, level, null, level.random).isEmpty(),
                "Nobody makes loot");

        helper.assertTrue(
                ArmorWeight.of(player) == ArmorWeight.NONE, "Nobody knows how heavy armor is");

        ArmorWeight heavy = new ArmorWeight(2, 1, 1, 1, 1, 0);
        ArmorWeight.provide(wearer -> wearer == player ? heavy : null);
        helper.assertTrue(ArmorWeight.of(player) == heavy, "The weight didn't arrive");
        ArmorWeight.provide(wearer -> fail());
        helper.assertTrue(ArmorWeight.of(player) == ArmorWeight.NONE, "A broken weight counts");
        ArmorWeight.provide(wearer -> ArmorWeight.NONE);

        List<String> heard = new ArrayList<>();
        // Broken listeners go first, to show that the ones after them still run.
        CombatSignals.HIT.register((a, t, d, h, s) -> fail());
        CombatSignals.HIT.register((a, t, d, h, s) -> heard.add("hit"));
        CombatSignals.BLOCK.register((d, s, p) -> fail());
        CombatSignals.BLOCK.register((d, s, p) -> heard.add("block"));
        CombatSignals.PERFECT_BLOCK.register((d, s, p) -> fail());
        CombatSignals.PERFECT_BLOCK.register((d, s, p) -> heard.add("perfect"));
        CombatSignals.ROLL.register((p, s, d) -> fail());
        CombatSignals.ROLL.register((p, s, d) -> heard.add("roll"));
        WeakStates.STARTED.register(entity -> fail());
        WeakStates.STARTED.register(entity -> heard.add("started"));
        WeakStates.ENDED.register(entity -> fail());
        WeakStates.ENDED.register(entity -> heard.add("ended"));
        Stagger.ADDED.register((m, p, points) -> fail());
        Stagger.ADDED.register((m, p, points) -> heard.add("stagger " + points));
        Stagger.register(id("broken"), m -> fail());
        Stagger.register(
                id("zombie"),
                m ->
                        m != mob
                                ? null
                                : new StaggerTarget() {
                                    @Override
                                    public double capacity(Mob full) {
                                        return 150;
                                    }

                                    @Override
                                    public void onFull(Mob full) {
                                        fail();
                                    }
                                });
        WeakStates.register(id("broken"), entity -> fail());
        WeakStates.register(id("zombie"), entity -> entity == mob);
        LootRequests.register(id("broken"), (r, l, p, random) -> fail());
        LootRequests.register(id("empty"), (r, l, p, random) -> List.of());
        LootRequests.register(
                id("sticks"), (r, l, p, random) -> List.of(new ItemStack(Items.STICK)));

        // Twice, since a broken listener must stay harmless after its error was logged.
        for (int i = 0; i < 2; i++) {
            heard.clear();
            fireAll(mob, player);
            Stagger.add(mob, player, 15);
            helper.assertTrue(
                    heard.equals(
                            List.of(
                                    "hit",
                                    "block",
                                    "perfect",
                                    "roll",
                                    "started",
                                    "ended",
                                    "stagger 15.0")),
                    "Heard " + heard);
            StaggerTarget bar = Stagger.target(mob).orElseThrow();
            helper.assertTrue(bar.capacity(mob) == 150, "Wrong bar");
            bar.onFull(mob);
            helper.assertTrue(WeakStates.isExposed(mob), "The mob is exposed");
            List<ItemStack> loot = LootRequests.create(request, level, player, level.random);
            helper.assertTrue(
                    loot.size() == 1 && loot.get(0).is(Items.STICK), "Wrong loot: " + loot);
        }
        helper.succeed();
    }

    private static void fireAll(Mob mob, ServerPlayer player) {
        CombatSignals.HIT.invoker().onHit(player, mob, 5, false, 0);
        CombatSignals.BLOCK.invoker().onBlock(player, player.damageSources().generic(), 3);
        CombatSignals.PERFECT_BLOCK.invoker().onBlock(player, player.damageSources().generic(), 5);
        CombatSignals.ROLL.invoker().onRoll(player, Vec3.ZERO, new Vec3(0, 0, 1));
        WeakStates.STARTED.invoker().onChange(mob);
        WeakStates.ENDED.invoker().onChange(mob);
    }

    private static <T> T fail() {
        throw new IllegalStateException("A broken listener, thrown on purpose by a test");
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_core_test", path);
    }
}
