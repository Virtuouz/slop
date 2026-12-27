package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.OneBlow;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * Kinds of weapons with the same damage over time set effects off the same, whether their swing is
 * one blow or several small ones.
 */
public final class ShareGameTest implements FabricGameTest {
    private static final double[] ONE = {1};
    private static final double[] THIRDS = {1.0 / 3, 1.0 / 3, 1.0 / 3};
    private static final double[] UNEVEN = {0.5, 0.2, 0.3};
    private static final List<double[]> SWINGS = List.of(ONE, THIRDS, UNEVEN);

    private static final Map<ServerPlayer, Integer> ACTED = new HashMap<>();
    private static int blows;

    static {
        Effects.BEFORE.register(context -> {
            ACTED.merge(context.owner(), 1, Integer::sum);
            return true;
        });
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, String effect) {
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(new RolledEffect(ResourceLocation.parse(effect), 0.1)),
                                List.of(),
                                Optional.empty(),
                                1)));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // The first writes a new weapon's numbers, the second applies them.
        player.doTick();
        player.doTick();
        player.getRandom().setSeed(481);
        return player;
    }

    private static Mob husk(GameTestHelper helper) {
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, 1, 2, 1);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        husk.setHealth(1000);
        return husk;
    }

    /** As the combat engine reports one blow, which may catch several. */
    private static void blow(ServerPlayer player, double share, LivingEntity... targets) {
        Object key = ++blows;
        for (LivingEntity target : targets) {
            HitShare.during(
                    player,
                    share,
                    () ->
                            OneBlow.during(
                                    key,
                                    () ->
                                            CombatSignals.HIT
                                                    .invoker()
                                                    .onHit(
                                                            player,
                                                            target,
                                                            (float) (10 * share),
                                                            false,
                                                            0)));
        }
    }

    private static void swing(ServerPlayer player, double[] shares, LivingEntity... targets) {
        for (double share : shares) {
            blow(player, share, targets);
        }
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < 0.01, what + ": expected " + want + ", got " + got);
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** What so many swings of each kind come to, which must be the same for all. */
    private static void same(
            GameTestHelper helper,
            String effect,
            int swings,
            double want,
            ToDoubleFunction<Fight> got) {
        for (double[] shares : SWINGS) {
            Fight fight = new Fight(player(helper, effect), husk(helper));
            fight.player.setHealth(1);
            for (int i = 0; i < swings; i++) {
                swing(fight.player, shares, fight.husk);
            }
            near(
                    helper,
                    want,
                    got.applyAsDouble(fight),
                    effect + " with " + shares.length + " blows");
            leave(helper, fight.player);
        }
    }

    private record Fight(ServerPlayer player, Mob husk) {}

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatActsEveryTimeActsByItsShare(GameTestHelper helper) {
        same(helper, "slop_weapons_test:here", 6, 1 + 6, fight -> fight.player.getHealth());
        helper.succeed();
    }

    /** Seven swings: two in full, and one that still waits. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyThirdHitIsEveryThirdSwing(GameTestHelper helper) {
        same(helper, "slop_weapons_test:third", 7, 2 * 5, fight -> 1000 - fight.husk.getHealth());
        same(helper, "slop_weapons:gravemaker", 12, 2, fight -> ACTED.get(fight.player));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatRestsWaitsForAWholeSwing(GameTestHelper helper) {
        // All in one tick, so it acts once.
        same(helper, "slop_weapons_test:rests", 1, 1 + 1, fight -> fight.player.getHealth());
        ServerPlayer player = player(helper, "slop_weapons_test:rests");
        Mob husk = husk(helper);
        player.setHealth(1);
        blow(player, 0.5, husk);
        near(helper, 1, player.getHealth(), "Half a swing");
        blow(player, 0.5, husk);
        near(helper, 2, player.getHealth(), "A whole one");
        leave(helper, player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aChanceIsTheSameForEachSwing(GameTestHelper helper) {
        int swings = 4000;
        for (double[] shares : SWINGS) {
            ServerPlayer player = player(helper, "slop_weapons:grave_chill");
            Mob husk = husk(helper);
            for (int i = 0; i < swings; i++) {
                swing(player, shares, husk);
            }
            double part = ACTED.getOrDefault(player, 0) / (double) swings;
            helper.assertTrue(
                    Math.abs(part - 0.2) < 0.02, shares.length + " blows: " + part + ", not 0.2");
            leave(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bleedingAddsUpToTheSameAndEndsAtTheSame(GameTestHelper helper) {
        // Below the most, and far above it.
        for (int swings : new int[] {4, 10}) {
            Mob[] husks = new Mob[SWINGS.size()];
            for (int i = 0; i < husks.length; i++) {
                ServerPlayer player = player(helper, "slop_weapons:bleeding");
                husks[i] = husk(helper);
                for (int n = 0; n < swings; n++) {
                    swing(player, SWINGS.get(i), husks[i]);
                }
                helper.runAfterDelay(80, () -> leave(helper, player));
            }
            helper.runAfterDelay(
                    70,
                    () -> {
                        double lost = 1000 - husks[0].getHealth();
                        near(helper, Math.min(swings, 6) * 12.8 * 0.1 / 1.6, lost, "Whole swings");
                        for (Mob husk : husks) {
                            near(helper, lost, 1000 - husk.getHealth(), swings + " swings");
                        }
                    });
        }
        helper.runAfterDelay(81, helper::succeed);
    }

    /** A wide blow meets its victims over several ticks, and two hands may strike in one. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aCountOnOneEnemyGoesByTheBlow(GameTestHelper helper) {
        ServerPlayer player = player(helper, "slop_weapons:gravemaker");
        Mob husk = husk(helper);
        Mob other = husk(helper);
        for (int i = 0; i < 4; i++) {
            blow(player, 1, other, husk);
        }
        helper.assertFalse(ACTED.containsKey(player), "Too soon");
        blow(player, 1, other, husk);
        helper.assertTrue(
                ACTED.getOrDefault(player, 0) == 1, "Acted " + ACTED.get(player) + " times");
        leave(helper, player);
        helper.succeed();
    }
}
