package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.Wounds;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The weapon mod gives its weapons movesets by data only, so only both mods together show it. */
public final class WeaponMovesetGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void combatTabOffersTheBattleAxe(GameTestHelper helper) {
        var level = helper.getLevel();
        CreativeModeTabs.tryRebuildTabContents(
                level.enabledFeatures(), false, level.registryAccess());
        var items =
                BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.COMBAT).getDisplayItems();
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        helper.assertTrue(
                items.stream().filter(stack -> stack.is(axe)).count() == 1,
                "Expected one battle axe");
        var hammer =
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:great_hammer"));
        helper.assertTrue(
                items.stream().filter(stack -> stack.is(hammer)).count() == 1,
                "Expected one great hammer");
        var scythe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:scythe"));
        helper.assertTrue(
                items.stream().filter(stack -> stack.is(scythe)).count() == 1,
                "Expected one scythe");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void greatHammerUsesApprovedSet(GameTestHelper helper) {
        var data = helper.getLevel().registryAccess();
        var id = ResourceLocation.parse("slop_weapons:great_hammer");
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        var shape =
                Calibration.find(data, ResourceLocation.parse("sketch:great_hammer")).orElseThrow();
        helper.assertTrue(
                shape.sections().keySet().equals(java.util.Set.of("face", "head", "haft")),
                "Missing hammer sections");
        helper.assertTrue(
                Sizes.length(stack, data, null).orElseThrow() == 1.7125, "Approved length");
        helper.assertTrue(
                Math.abs(Sizes.factor(stack, data).orElseThrow() * .85 - 4) < .00001,
                "Hammer scale");
        helper.assertTrue(
                Movesets.of(data, stack).orElseThrow().id().toString().equals("sketch:cut"),
                "Approved hammer");
        helper.assertTrue(AbilityData.slots(data, stack).isEmpty(), "Hammer has an ability");
        var scythe =
                new ItemStack(
                        BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:scythe")));
        var slots =
                AbilityData.slots(data, scythe).stream()
                        .map(slot -> slot.orElseThrow().toString())
                        .toList();
        helper.assertTrue(
                slots.equals(java.util.List.of("sketch:grip", "sketch:harvest", "sketch:halo")),
                "Scythe slots " + slots);
        for (String graph :
                new String[] {
                    "cut", "heavy", "scythe", "scythe_special", "scythe_harvest", "scythe_halo"
                }) {
            String kind = graph.startsWith("scythe") ? "scythe" : "great_hammer";
            helper.assertTrue(
                    WeaponRule.forMove(ResourceLocation.parse("sketch:" + graph))
                            .kind()
                            .equals("slop_combat:" + kind),
                    "Missing rule for " + graph);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWeaponsHaveTheirMovesets(GameTestHelper helper) {
        for (String name : new String[] {"sword", "dagger", "hammer", "ultra_greatsword"}) {
            ItemStack stack =
                    new ItemStack(
                            BuiltInRegistries.ITEM.get(
                                    ResourceLocation.fromNamespaceAndPath("slop_weapons", name)));
            String moveset =
                    Movesets.of(helper.getLevel().registryAccess(), stack)
                            .map(found -> found.id().toString())
                            .orElse("none");
            String namespace = name.equals("ultra_greatsword") ? "slop_weapons:" : "slop_combat:";
            helper.assertTrue(moveset.equals(namespace + name), name + " has " + moveset);
        }
        helper.succeed();
    }

    private static void check(
            GameTestHelper helper,
            net.minecraft.server.level.ServerPlayer player,
            int after,
            Runnable assertion) {
        helper.runAfterDelay(
                after,
                () -> {
                    try {
                        assertion.run();
                    } catch (RuntimeException | Error failure) {
                        Leaving.leave(player);
                        throw failure;
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void battleAxeMainHitsThroughTheInputHandler(GameTestHelper helper) {
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        var player = SwingEffectGameTest.player(helper, new ItemStack(axe));
        var husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.2));
        var frenzy = ResourceLocation.parse("slop_combat:frenzy");
        check(helper, player, 3, () -> helper.assertTrue(Cuts.tap(player), "Main refused"));
        check(
                helper,
                player,
                8,
                () -> {
                    var run = Engine.of(player).orElseThrow();
                    helper.assertTrue(
                            run.plan().id().toString().equals("slop_combat:battle_axe/main"),
                            "Unexpected attack " + run.plan().id());
                    helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "Hit during windup");
                });
        check(helper, player, 16, () -> helper.assertTrue(Cuts.tap(player), "Next hit refused"));
        check(
                helper,
                player,
                21,
                () -> {
                    helper.assertTrue(
                            husk.getHealth() < husk.getMaxHealth(), "Missed first contact");
                    helper.assertTrue(States.count(player, frenzy, player) == 1, "Missing Frenzy");
                    helper.assertTrue(
                            Engine.of(player).orElseThrow().node().equals("follow_1"), "Next hit");
                });
        check(
                helper,
                player,
                85,
                () -> {
                    helper.assertTrue(
                            States.count(player, frenzy, player) == 0, "Frenzy persisted");
                    Leaving.leave(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axe_repeat", timeoutTicks = 120)
    public void freshSixthPressLoopsWithoutReplayingTheOpener(GameTestHelper helper) {
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        var player = SwingEffectGameTest.player(helper, new ItemStack(axe));
        // A random affix can move the target out of the sweep and correctly end the chain.
        var target = new net.minecraft.world.entity.monster.Zombie(helper.getLevel());
        target.setPos(player.position().add(0, 0, 1.72));
        target.setNoAi(true);
        io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                target,
                io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE,
                java.util.List.of(),
                false);
        helper.getLevel().addFreshEntity(target);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(1000);
        target.getAttribute(
                        net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)
                .setBaseValue(1);
        target.setHealth(1000);
        target.setItemSlot(
                net.minecraft.world.entity.EquipmentSlot.HEAD,
                new ItemStack(net.minecraft.world.item.Items.STONE_BUTTON));
        for (int tick : new int[] {3, 16, 27, 37, 46, 59}) {
            check(
                    helper,
                    player,
                    tick,
                    () -> helper.assertTrue(Cuts.tap(player), "Press refused at " + tick));
        }
        check(
                helper,
                player,
                73,
                () -> {
                    var run = Engine.of(player).orElseThrow();
                    helper.assertTrue(
                            run.node().equals("repeat_main"),
                            "Expected repeated load, got " + run.node());
                    Leaving.leave(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "axe_orbit")
    public void orbitFacesTheActualBoss(GameTestHelper helper) {
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        var player = SwingEffectGameTest.player(helper, new ItemStack(axe));
        var level = helper.getLevel();
        var boss = io.github.virtuouz.slop.bosses.entity.Bosses.type("aveline").create(level);
        var spot = player.position().add(0, 0, 1.74);
        boss.moveTo(spot.x, spot.y, spot.z, 180, 0);
        boss.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(boss.blockPosition()),
                net.minecraft.world.entity.MobSpawnType.COMMAND,
                null);
        level.addFreshEntity(boss);
        boss.finishArrival();
        boss.setNoAi(true);
        boss.attacks().rest(500);
        check(helper, player, 5, () -> helper.assertTrue(Cuts.tap(player), "Main refused"));
        check(
                helper,
                player,
                10,
                () ->
                        helper.assertTrue(
                                Engine.of(player).orElseThrow().node().equals("orbit"),
                                "Expected orbit"));
        check(
                helper,
                player,
                24,
                () -> {
                    helper.assertTrue(
                            boss.getHealth() < boss.getMaxHealth() && Wounds.view(player).due() > 0,
                            "Orbit missed a boss straight ahead");
                    helper.assertTrue(
                            boss.position().subtract(spot).horizontalDistance() < .05,
                            "Boss displaced");
                    boss.discard();
                    Leaving.leave(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void battleAxeWaitsForRelease(GameTestHelper helper) {
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        var player = SwingEffectGameTest.player(helper, new ItemStack(axe));
        int still = Steering.NONE.code();
        check(
                helper,
                player,
                3,
                () ->
                        helper.assertTrue(
                                PlayerMoves.input(
                                        player,
                                        new InputMessage(1, InputMessage.Kind.PRESS, still)),
                                "Press refused"));
        check(
                helper,
                player,
                9,
                () ->
                        helper.assertTrue(
                                PlayerMoves.input(
                                        player,
                                        new InputMessage(2, InputMessage.Kind.HOLD, still, 1)),
                                "Hold refused"));
        check(
                helper,
                player,
                35,
                () -> {
                    helper.assertTrue(
                            Engine.of(player).orElseThrow().charge() != null, "Released early");
                    helper.assertTrue(
                            PlayerMoves.input(
                                    player,
                                    new InputMessage(3, InputMessage.Kind.RELEASE, still, 1)),
                            "Release refused");
                });
        check(
                helper,
                player,
                39,
                () -> {
                    helper.assertTrue(
                            Engine.of(player).orElseThrow().node().equals("release"), "No sweep");
                    Leaving.leave(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void axeDefersOnlyHostileWounds(GameTestHelper helper) {
        var axe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:battle_axe"));
        var player = SwingEffectGameTest.player(helper, new ItemStack(axe));
        var mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4));
        check(
                helper,
                player,
                65,
                () -> {
                    Wounds.renew(player, 8, 0, 1);
                    player.invulnerableTime = 0;
                    float before = player.getHealth();
                    helper.assertTrue(
                            player.hurt(player.damageSources().mobAttack(mob), 8),
                            "No combat wound");
                    float immediate = before - player.getHealth();
                    helper.assertTrue(
                            immediate > 2
                                    && Math.abs(Wounds.view(player).debt() - immediate) < .001,
                            "Half deferred");
                    Wounds.renew(player, 8, 2, 2);
                    helper.assertTrue(
                            Math.abs(Wounds.view(player).debt() - (immediate - 2)) < .001,
                            "Oldest wound paid");
                    player.getInventory().setItem(player.getInventory().selected, ItemStack.EMPTY);
                });
        check(
                helper,
                player,
                75,
                () -> {
                    helper.assertTrue(
                            Wounds.view(player).debt() == 0 && Wounds.recovering(player),
                            "Stowing cannot avoid payment");
                    Leaving.leave(player);
                    helper.succeed();
                });
    }
}
