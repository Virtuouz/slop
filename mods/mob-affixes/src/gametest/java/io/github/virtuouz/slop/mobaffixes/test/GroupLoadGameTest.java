package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.Party.at;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** How much tick time a Nether Star boss with all it has costs with five players around it. */
public final class GroupLoadGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_mob_affixes_test");
    private static final int EACH = 400;
    private static final double LIMIT_MILLIS = 5;

    private static final List<Long> TIMES = new ArrayList<>();
    private static boolean measuring;
    private static long startedAt;

    static {
        ServerTickEvents.START_SERVER_TICK.register(server -> startedAt = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (measuring && startedAt != 0) {
                TIMES.add(System.nanoTime() - startedAt);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_load", timeoutTicks = 3200)
    public void everyNetherStarBossStaysCheapWithFivePlayers(GameTestHelper helper) {
        Party party = new Party(helper, 60, at(0, 6), at(6, 0), at(-6, 0), at(0, -6), at(5, 5));
        for (ServerPlayer player : party.players) {
            // They last, and still get what is thrown at them.
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1_000_000, 3));
        }
        Mob[] boss = new Mob[1];
        helper.onEachTick(() -> {
            party.players.forEach(player -> player.setHealth(player.getMaxHealth()));
            int tick = (int) helper.getTick();
            int number = tick / EACH;
            if (number >= Arena.Boss.ALL.size()) {
                return;
            }
            if (tick % EACH == 0) {
                boss[0] = spawn(party, Arena.Boss.ALL.get(number));
                measuring = false;
                TIMES.clear();
            }
            if (tick % EACH == 70) {
                party.engage(boss[0]);
                // Enraged, so that everything is in use.
                boss[0].setHealth(boss[0].getMaxHealth() * 0.3F);
                measuring = true;
            }
            if (tick % 13 == 0 && tick % EACH > 70 && boss[0].getHealth() > 100) {
                party.hit(boss[0], party.players.get(tick / 13 % 5), 11);
            }
            if (tick % EACH == EACH - 1) {
                report(helper, boss[0]);
            }
        });
        helper.runAtTickTime(EACH * Arena.Boss.ALL.size() + 5, party::end);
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

    private static void report(GameTestHelper helper, Mob boss) {
        measuring = false;
        List<Long> sorted = TIMES.stream().sorted().toList();
        double mean = TIMES.stream().mapToLong(t -> t).average().orElse(0) / 1e6;
        double median = sorted.get(sorted.size() / 2) / 1e6;
        double most = sorted.get(sorted.size() * 95 / 100) / 1e6;
        LOG.info(
                "Group load, {} with {}: whole server tick mean {} ms, median {} ms, 95th {} ms",
                boss.getType().toShortString(),
                AffixedMobs.get(boss).keywords().stream().map(k -> k.id()).toList(),
                String.format("%.3f", mean),
                String.format("%.3f", median),
                String.format("%.3f", most));
        Summons.of(boss).forEach(Mob::discard);
        boss.discard();
        helper.assertTrue(median < LIMIT_MILLIS, "median tick " + median + " ms");
    }
}
