package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.testbed.BossMovesGameTest.Place;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

public final class KnockdownBossGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void gravelordSoloWait(GameTestHelper h) {
        fight(new Place(h, 180), false, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void avelineSoloWait(GameTestHelper h) {
        fight(new Place(h, 181), true, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void gravelordGroupWait(GameTestHelper h) {
        fight(new Place(h, 182), false, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void avelineGroupWait(GameTestHelper h) {
        fight(new Place(h, 183), true, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void gravelordSoloRoll(GameTestHelper h) {
        fight(new Place(h, 184), false, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void avelineSoloRoll(GameTestHelper h) {
        fight(new Place(h, 185), true, false, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void gravelordGroupRoll(GameTestHelper h) {
        fight(new Place(h, 186), false, true, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "boss_down", timeoutTicks = 420)
    public void avelineGroupRoll(GameTestHelper h) {
        fight(new Place(h, 187), true, true, true);
    }

    private static void fight(Place place, boolean aveline, boolean group, boolean roll) {
        var h = place.helper;
        var p = place.player(0, aveline ? 4.8 : 3);
        var other = group ? place.player(5, 0) : null;
        Mob boss;
        if (aveline) {
            place.spawn("aveline");
            boss = place.boss;
            place.boss.finishArrival();
            place.boss.setNoAi(true);
            place.boss.attacks().rest(500);
        } else {
            var zombie = new Zombie(place.level);
            var spot = place.spot(0, 0);
            zombie.moveTo(spot.x, spot.y, spot.z, 0, 0);
            zombie.setNoAi(true);
            AffixedMobs.assign(zombie, Tier.NETHERITE, List.of(Keywords.GRAVELORD), false);
            place.level.addFreshEntity(zombie);
            Cooldowns.start(zombie, "move.pause", 400);
            boss = zombie;
        }
        int[] down = {-1};
        h.runAfterDelay(
                65,
                () -> {
                    var spot = place.spot(0, 0);
                    boss.moveTo(spot.x, spot.y, spot.z, 0, 0);
                    for (var fighter : place.players) {
                        if (aveline)
                            place.boss.fight().join(fighter.getUUID(), place.level.getGameTime());
                        else
                            Aggro.lost(
                                    boss,
                                    boss.damageSources().playerAttack(fighter),
                                    fighter == p ? 10 : 1);
                    }
                    var target = place.spot(0, aveline ? 4.8 : 3);
                    p.teleportTo(place.level, target.x, target.y, target.z, 0, 0);
                    p.setDeltaMovement(0, 0, 0);
                    p.setOnGround(true);
                    boss.setTarget(p);
                    String strong = aveline ? "slop_bosses:aveline/verdict" : "affix:chain_drag";
                    h.assertTrue(hit(p, boss), "quick missed");
                    h.assertTrue(Knockdown.points(p) == 8, "quick");
                    BossBlows.strike(boss, strong, 30, () -> hit(p, boss));
                    h.assertTrue(Knockdown.points(p) == 33, "strong " + Knockdown.points(p));
                    for (int i = 0; i < 10; i++) hit(p, boss);
                    h.assertTrue(Knockdown.points(p) == 54 && !Knockdown.active(p), "ceiling");
                    if (aveline) {
                        place.boss.setNoAi(false);
                        place.boss.attacks().rest(500);
                        h.assertTrue(place.boss.attacks().castOver("split") == null, "split");
                    } else h.assertTrue(Behaviors.startMove(boss, "cleave"), "cleave");
                });
        h.onEachTick(() -> {
            if (down[0] < 0) {
                h.assertTrue(
                        h.getTick() < 115,
                        "no knockdown " + Knockdown.points(p) + " hp " + p.getHealth());
                if (!Knockdown.active(p)) return;
                down[0] = (int) Knockdown.impactTick(p);
            }
            int age = p.server.getTickCount() - down[0];
            if (age == 5) {
                h.assertFalse(BossBlows.mayTarget(p) || hit(p, boss), "early hit");
                if (group)
                    h.assertTrue(
                            BossBlows.mayTarget(other) && Knockdown.points(other) == 0,
                            "second player");
            }
            if (age == 10 && roll)
                h.assertTrue(Rolls.roll(p, 1, 1, 0) && !Knockdown.active(p), "roll");
            if (age == 11) {
                float before = p.getHealth();
                h.assertTrue(BossBlows.mayTarget(p), "not released");
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(boss), roll ? p.getMaxHealth() * 2 : 1);
                h.assertTrue(
                        p.isAlive() && (roll ? p.getHealth() == before : p.getHealth() < before),
                        "follow");
            }
            if (age == 13 && !roll) {
                h.assertFalse(BossBlows.mayTarget(p) || hit(p, boss), "second follow");
                var choice =
                        aveline ? place.boss.fight().choose(boss, 32, p) : Aggro.decide(boss, p);
                h.assertTrue(choice == other, "wrong follow-up target " + choice);
                if (group) h.assertTrue(hit(other, boss), "other not reachable");
            }
            if (age == 40) {
                h.assertTrue(BossBlows.mayTarget(p) && !Knockdown.active(p), "did not stand");
                boss.discard();
            }
            if (age == 239 || age == 240) {
                p.setOnGround(true);
                Stagger.add(p, p.damageSources().generic(), 100);
                h.assertTrue(Knockdown.active(p) == (age == 240), "protection at " + age);
                if (age == 240) place.end();
            }
        });
    }

    private static boolean hit(ServerPlayer p, Mob boss) {
        p.invulnerableTime = 0;
        return p.hurt(p.damageSources().mobAttack(boss), 1);
    }
}
