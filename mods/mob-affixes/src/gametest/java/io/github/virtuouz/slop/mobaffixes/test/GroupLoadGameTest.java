package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.Party.at;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * How much tick time a Nether Star boss with all it has costs with five players around it. Machines
 * differ and may be busy, so it is held against plain mobs in the same arena with the same players,
 * measured in turns with the bosses, in the processor time of the server thread.
 */
public final class GroupLoadGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_mob_affixes_test");
    private static final int EACH = 400;
    private static final int SETTLE = 70;
    private static final int PLAIN_MOBS = 30;
    private static final double MOST_TIMES_PLAIN = 3;

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_load", timeoutTicks = 6400)
    public void everyNetherStarBossStaysCheapWithFivePlayers(GameTestHelper helper) {
        Party party = new Party(helper, 60, at(0, 6), at(6, 0), at(-6, 0), at(0, -6), at(5, 5));
        for (ServerPlayer player : party.players) {
            // They last, and still get what is thrown at them.
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1_000_000, 3));
        }
        List<Mob> mobs = new ArrayList<>();
        double[] plain = new double[1];
        long[] before = new long[1];
        // It counts from its first use.
        ServerCpu.inTicks();
        List<String> tooDear = new ArrayList<>();
        // The first turn only warms up. Then plain mobs and a boss take turns.
        int turns = 1 + 2 * Arena.Boss.ALL.size();
        helper.onEachTick(() -> {
            party.players.forEach(player -> player.setHealth(player.getMaxHealth()));
            int tick = (int) helper.getTick();
            int turn = tick / EACH;
            if (turn >= turns) {
                return;
            }
            boolean bossTurn = turn > 0 && turn % 2 == 0;
            if (tick % EACH == 0) {
                if (bossTurn) {
                    mobs.add(spawn(party, Arena.Boss.ALL.get(turn / 2 - 1)));
                } else {
                    for (int i = 0; i < PLAIN_MOBS; i++) {
                        mobs.add(husk(party, i));
                    }
                }
            }
            if (tick % EACH == SETTLE) {
                if (bossTurn) {
                    Mob boss = mobs.getFirst();
                    party.engage(boss);
                    // Enraged, so that everything is in use.
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                } else {
                    for (int i = 0; i < mobs.size(); i++) {
                        mobs.get(i).setTarget(party.players.get(i % 5));
                    }
                }
                before[0] = ServerCpu.inTicks();
            }
            if (bossTurn && tick % 13 == 0 && tick % EACH > SETTLE) {
                Mob boss = mobs.getFirst();
                if (boss.getHealth() > 100) {
                    party.hit(boss, party.players.get(tick / 13 % 5), 11);
                }
            }
            if (tick % EACH == EACH - 1) {
                // The mean over the turn, so that work that only comes now and then counts in full.
                double millis = (ServerCpu.inTicks() - before[0]) / 1e6 / (EACH - 1 - SETTLE);
                if (!bossTurn) {
                    plain[0] = millis;
                    LOG.info("Group load, {} plain husks: {} ms a tick", PLAIN_MOBS, millis);
                } else {
                    report(mobs.getFirst(), millis, plain[0], tooDear);
                }
                clear(party, mobs);
            }
        });
        helper.runAtTickTime(
                EACH * turns + 5,
                () -> {
                    helper.assertTrue(tooDear.isEmpty(), "Too dear: " + tooDear);
                    party.end();
                });
    }

    private static Mob spawn(Party party, Arena.Boss kind) {
        Mob boss = kind.type().create(party.level());
        Vec3 spot = party.arena.spot(0, 0);
        boss.moveTo(spot);
        boss.setPersistenceRequired();
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), boss.getRandom());
        AffixedMobs.assign(
                boss,
                Tier.NETHER_STAR,
                roller.rollKeywords(Tier.NETHER_STAR, AffixedMobs.typeOf(boss), false),
                false);
        party.level().addFreshEntity(boss);
        return boss;
    }

    private static Mob husk(Party party, int number) {
        Mob husk = EntityType.HUSK.create(party.level());
        double angle = number * 2 * Math.PI / PLAIN_MOBS;
        husk.moveTo(party.arena.spot(14 * Math.cos(angle), 14 * Math.sin(angle)));
        husk.setPersistenceRequired();
        // Given nothing, so that the mod doesn't roll it something as it comes in.
        AffixedMobs.assign(husk, Tier.NONE, List.of(), false);
        party.level().addFreshEntity(husk);
        return husk;
    }

    private static void report(Mob boss, double millis, double plain, List<String> tooDear) {
        String name = boss.getType().toShortString();
        LOG.info(
                "Group load, {} with {}: {} ms a tick, {} times the plain mobs before it",
                name,
                AffixedMobs.get(boss).keywords().stream().map(k -> k.id()).toList(),
                String.format("%.3f", millis),
                String.format("%.2f", millis / plain));
        if (millis > MOST_TIMES_PLAIN * plain) {
            tooDear.add(name + " " + String.format("%.2f", millis / plain) + " times");
        }
    }

    /** Whatever the turn leaves behind would count in the next one. */
    private static void clear(Party party, List<Mob> mobs) {
        mobs.forEach(mob -> Summons.of(mob).forEach(Mob::discard));
        mobs.clear();
        AABB around = new AABB(party.arena.spot(-24, -24), party.arena.spot(24, 24));
        party.level()
                .getEntitiesOfClass(
                        Entity.class,
                        around.expandTowards(0, 30, 0),
                        entity -> !(entity instanceof Player))
                .forEach(Entity::discard);
    }
}
