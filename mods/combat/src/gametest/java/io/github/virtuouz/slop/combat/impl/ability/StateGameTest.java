package io.github.virtuouz.slop.combat.impl.ability;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.CombatStates;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** What states do to damage, how they count and end, and how a cooldown keeps its time. */
public final class StateGameTest implements FabricGameTest {
    private static final Vec3 SPOT = new Vec3(1.5, 2, 1.5);

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_combat_test", name);
    }

    /** A cow has no armor, so what it loses is what it was dealt. */
    private static Mob cow(GameTestHelper helper) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        cow.setNoAi(true);
        return cow;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player =
                FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "state-test"));
        Vec3 spot = helper.absoluteVec(SPOT);
        player.setPos(spot.x, spot.y, spot.z);
        return player;
    }

    private static float lost(LivingEntity body, Runnable hurt) {
        body.invulnerableTime = 0;
        float before = body.getHealth();
        hurt.run();
        return before - body.getHealth();
    }

    private static void near(GameTestHelper helper, double is, double should, String what) {
        helper.assertTrue(Math.abs(is - should) < 1.0E-4, what + ": " + is + ", not " + should);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void crackedHelpsEveryAttackerOnce(GameTestHelper helper) {
        for (int size : new int[] {1, 4}) {
            Mob target = cow(helper);
            ServerPlayer[] attackers = new ServerPlayer[size];
            for (int i = 0; i < size; i++) {
                attackers[i] = player(helper);
            }
            near(helper, round(target, attackers), size, "Plain");
            States.give(target, id("cracked"), attackers[0], null, false);
            near(helper, round(target, attackers), size * 1.2, "One source");
            target.setHealth(target.getMaxHealth());
            for (ServerPlayer attacker : attackers) {
                States.give(target, id("cracked"), attacker, null, false);
            }
            near(helper, round(target, attackers), size * 1.2, "All sources");
        }
        helper.succeed();
    }

    private static double round(Mob target, ServerPlayer[] attackers) {
        double total = 0;
        for (ServerPlayer attacker : attackers) {
            total +=
                    lost(
                            target,
                            () -> target.hurt(target.damageSources().playerAttack(attacker), 1));
        }
        return total;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStateChangesWhatItsHolderTakesAndStatesDoNotMultiply(GameTestHelper helper) {
        Mob cow = cow(helper);
        near(helper, lost(cow, () -> cow.hurt(cow.damageSources().generic(), 2)), 2, "Without");
        helper.assertTrue(States.give(cow, id("marked"), null, null, false) == 1, "Not given");
        near(helper, lost(cow, () -> cow.hurt(cow.damageSources().generic(), 2)), 3, "Marked");
        // Given again by somebody else it is renewed, not doubled.
        helper.assertTrue(
                States.give(cow, id("marked"), player(helper), null, false) == 1, "Twice");
        States.give(cow, id("cracked"), null, null, false);
        near(helper, States.takes(cow), 1.5, "Two that raise it");
        States.give(cow, id("braced"), null, null, false);
        near(helper, States.takes(cow), 0.75, "The highest and the lowest");
        near(helper, lost(cow, () -> cow.hurt(cow.damageSources().generic(), 2)), 1.5, "All three");
        helper.assertTrue(States.take(cow, id("marked"), null) == 1, "Not taken");
        near(helper, States.takes(cow), 0.6, "Without the first");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStateChangesItsHoldersOwnAttacksOnly(GameTestHelper helper) {
        Mob cow = cow(helper);
        ServerPlayer player = player(helper);
        States.give(player, id("reckless"), player, null, false);
        near(
                helper,
                lost(cow, () -> cow.hurt(cow.damageSources().playerAttack(player), 2)),
                3,
                "A blow");
        near(
                helper,
                lost(cow, () -> cow.hurt(cow.damageSources().indirectMagic(player, player), 2)),
                2,
                "Magic");
        near(helper, States.takes(player), 1.5, "What it takes itself");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onABossItIsWeaker(GameTestHelper helper) {
        // The tests' own files make it one.
        Mob boss = helper.spawnWithNoFreeWill(EntityType.MOOSHROOM, SPOT);
        boss.setNoAi(true);
        Mob cow = cow(helper);
        States.give(boss, id("weak"), null, null, false);
        States.give(cow, id("weak"), null, null, false);
        States.give(boss, id("marked"), null, null, false);
        near(helper, States.deals(cow), 0.5, "A cow");
        near(helper, States.deals(boss), 0.75, "A boss deals");
        near(helper, States.takes(boss), 1.25, "A boss takes");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void itCountsUpAndIsSpentByABlow(GameTestHelper helper) {
        Mob cow = cow(helper);
        Mob other = cow(helper);
        // Each time the holder is hurt it gets another, up to three.
        States.give(cow, id("braced"), null, null, false);
        for (int i = 1; i <= 4; i++) {
            lost(cow, () -> cow.hurt(cow.damageSources().generic(), 1));
            int count = States.count(cow, id("edge"), null);
            helper.assertTrue(count == Math.min(i, 3), "After " + i + " hits: " + count);
        }
        near(helper, States.deals(cow), 1.6, "Three of them");
        CombatSignals.HIT.invoker().onHit(cow, other, 1, false, 1);
        // The blow that spent it still has it, for whomever else it meets.
        near(helper, States.deals(cow), 1.6, "During the blow");
        helper.runAfterDelay(
                2,
                () -> {
                    near(helper, States.deals(cow), 1, "After the blow");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void eachGiverCanHaveACountOfTheirOwn(GameTestHelper helper) {
        Mob cow = cow(helper);
        ServerPlayer one = player(helper);
        ServerPlayer other = player(helper);
        ResourceLocation biters = id("biters");
        for (int i = 0; i < 7; i++) {
            CombatStates.give(cow, biters, one);
        }
        CombatStates.give(cow, biters, other);
        CombatStates.give(cow, biters, other);
        helper.assertTrue(CombatStates.count(cow, biters, one) == 5, "The first's");
        helper.assertTrue(CombatStates.count(cow, biters, other) == 2, "The second's");
        near(helper, States.takes(cow), 1.5, "By the highest count");
        helper.assertTrue(CombatStates.take(cow, biters, one) == 5, "Used up");
        helper.assertTrue(CombatStates.count(cow, biters, one) == 0, "Still there");
        helper.assertTrue(CombatStates.count(cow, biters, other) == 2, "The other's went too");
        near(helper, States.takes(cow), 1.2, "By what is left");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void itEndsWithItsTimeAndWithItsHolder(GameTestHelper helper) {
        Mob cow = cow(helper);
        Mob gone = cow(helper);
        States.give(cow, id("finished"), null, null, false);
        States.give(gone, id("marked"), null, null, false);
        // Nothing would ever end one that lasts as long as a move, without a move.
        helper.assertTrue(States.give(cow, id("covered"), null, null, false) == 0, "Given");
        helper.assertTrue(States.give(cow, id("nowhere"), null, null, false) == 0, "No file");
        gone.discard();
        helper.runAfterDelay(
                39, () -> helper.assertTrue(States.count(cow, id("finished"), null) == 1, "Early"));
        helper.runAfterDelay(
                41,
                () -> {
                    helper.assertTrue(States.count(cow, id("finished"), null) == 0, "Late");
                    helper.assertTrue(States.count(gone, id("marked"), null) == 0, "Left behind");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSteadyAreNotPushed(GameTestHelper helper) {
        Mob cow = cow(helper);
        cow.knockback(1, 1, 0);
        helper.assertTrue(cow.getDeltaMovement().horizontalDistance() > 0.1, "Nothing pushes");
        cow.setDeltaMovement(Vec3.ZERO);
        States.give(cow, id("braced"), null, null, false);
        cow.knockback(1, 1, 0);
        helper.assertTrue(cow.getDeltaMovement().horizontalDistance() == 0, "It was pushed");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCooldownGoesByGameTimeAndIsNeverLongerThanItsOwn(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ResourceLocation id = id("brace");
        Ability brace = AbilityData.ability(player.registryAccess(), id).orElseThrow();
        Cooldowns.spend(player, id, brace);
        helper.assertTrue(Cooldowns.left(player, id, brace) == 280, "At first");
        // What /time set and sleeping change.
        long day = helper.getLevel().getDayTime();
        helper.getLevel().setDayTime(day + 100_000);
        helper.assertTrue(Cooldowns.left(player, id, brace) == 280, "After the night");
        helper.getLevel().setDayTime(day);
        // A world that was put back: the stored time lies far ahead.
        Cooldowns.keep(player, id, helper.getLevel().getGameTime() + 5_000_000, 5_000_000);
        helper.assertTrue(
                Cooldowns.left(player, id, brace) == 280,
                "Far ahead: " + Cooldowns.left(player, id, brace));
        helper.assertTrue(
                Cooldowns.lock(player) == 0, "A stored lock survived with the setting off");
        helper.assertTrue(Cooldowns.message(player).lock() == 0, "Client would show a padlock");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ability_swap_lock")
    public void restoredLockIsCappedAtTheConfiguredDuration(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Cooldowns.keep(player, id("brace"), 0, helper.getLevel().getGameTime() + 5_000_000);
        helper.assertTrue(Cooldowns.message(player).lock() == 60, "Client lock");
        helper.assertTrue(Cooldowns.lock(player) == 60, "Lock: " + Cooldowns.lock(player));
        helper.succeed();
    }
}
