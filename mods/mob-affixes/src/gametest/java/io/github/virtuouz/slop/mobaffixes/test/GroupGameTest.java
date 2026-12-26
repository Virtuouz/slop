package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.Party.at;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.core.impl.loot.BagStore;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Steering;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.behavior.TestFight;
import io.github.virtuouz.slop.mobaffixes.behavior.TestPicks;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.TestBars;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Every boss mechanic with three players, and with one of them gone in the middle of it. Each test
 * has its own batch, so that its players are alone.
 */
public final class GroupGameTest implements FabricGameTest {
    private static final ResourceLocation BAG = SlopMobAffixes.id("netherite");

    // New players can't be hurt before this.
    private static final int HURTABLE = 65;

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_burnt_out", timeoutTicks = 200)
    public void theCreeperCrawlsToTheFireGuardedLeast(GameTestHelper helper) {
        // Two stand by the near fire, and the third far from both.
        Party party = new Party(helper, 0, at(-1.5, 6), at(1.5, 6), at(12, 0));
        Mob boss = burning(party);
        party.engage(boss);
        Party alone = new Party(helper, 1, at(-1.5, 6));
        Mob lone = burning(alone);
        alone.engage(lone);
        double[] from = new double[2];
        // Once they are over the knock of the hits.
        helper.runAtTickTime(
                30,
                () -> {
                    // Back to the middle, wherever their hits knocked it.
                    boss.moveTo(party.arena.spot(0, 0));
                    lone.moveTo(alone.arena.spot(0, 0));
                    from[0] = boss.getZ();
                    from[1] = lone.getZ();
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable");
                    helper.assertTrue(Behaviors.startMove(lone, "vulnerable"), "vulnerable");
                });
        double[] was = new double[1];
        helper.runAtTickTime(
                65,
                () -> {
                    was[0] = boss.getZ();
                    helper.assertTrue(
                            was[0] < from[0] - 0.3, "to the far fire, went " + (was[0] - from[0]));
                    helper.assertTrue(
                            lone.getZ() > from[1] + 0.3,
                            "alone, the nearest fire, went " + (lone.getZ() - from[1]));
                    // Its guards are gone, so the near fire is as good and nearer.
                    party.remove(party.players.get(0), Party.Gone.DIES);
                    party.remove(party.players.get(1), Party.Gone.LEAVES);
                });
        helper.runAtTickTime(
                100,
                () -> {
                    double z = boss.getZ();
                    helper.assertTrue(z > was[0] + 0.3, "turned back, went " + (z - was[0]));
                    alone.end();
                    party.end();
                });
    }

    /** A creeper between a lit campfire near it and one farther the other way. */
    private static Mob burning(Party party) {
        party.arena.fill(0, 1, 6, 0, 1, 6, Blocks.CAMPFIRE);
        party.arena.fill(0, 1, -11, 0, 1, -11, Blocks.CAMPFIRE);
        return party.boss(Keywords.WALKING_CATACLYSM, EntityType.CREEPER, 0, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_unburdened", timeoutTicks = 300)
    public void theZombieWhirlsOnWhoeverIsAtItsBack(GameTestHelper helper) {
        // The first is its main target in front of it, the second behind.
        Party party = new Party(helper, 2, at(0, 5), at(0, -5), at(8, 0));
        Party gone = new Party(helper, 3, at(0, 5), at(0, -5), at(8, 0));
        List<Mob> bosses =
                List.of(party, gone).stream()
                        .map(p -> {
                            Mob boss = p.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
                            p.engage(boss);
                            // Far ahead in damage: by itself it would never turn away.
                            p.take(boss, p.players.get(0), 90);
                            return boss;
                        })
                        .toList();
        boolean[] turned = new boolean[2];
        helper.runAtTickTime(
                2,
                () ->
                        bosses.forEach(boss -> {
                            boss.setYRot(0);
                            boss.yBodyRot = 0;
                            helper.assertTrue(
                                    Behaviors.startMove(boss, "vulnerable"), "vulnerable");
                        }));
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick < 30 || tick > 110) {
                return;
            }
            for (int i = 0; i < 2; i++) {
                Party p = i == 0 ? party : gone;
                Mob boss = bosses.get(i);
                ServerPlayer behind = p.players.get(1);
                turned[i] |= boss.getTarget() == behind;
                if (tick % 8 == 0 && behind.isAlive()) {
                    // Always at its back, however it stands.
                    Vec3 back =
                            boss.position()
                                    .subtract(
                                            Vec3.directionFromRotation(0, boss.yBodyRot).scale(3));
                    behind.teleportTo(back.x, back.y, back.z);
                    p.hit(boss, behind, 2);
                }
            }
            if (tick == 40) {
                gone.remove(gone.players.get(1), Party.Gone.DIES);
            }
        });
        helper.runAtTickTime(
                111,
                () -> {
                    helper.assertTrue(turned[0], "turned on the one behind it");
                    helper.assertFalse(turned[1], "not on one who died");
                    helper.assertTrue(
                            bosses.get(1).getTarget() == gone.players.get(0),
                            "still on its main target");
                    party.end();
                    gone.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_graves")
    public void anyoneSealsAGrave(GameTestHelper helper) {
        Party party = new Party(helper, 4, at(0, 8), at(5, 5), at(-5, 5));
        Vec3 spot = party.arena.spot(0, 0);
        TestFight.Grave grave = TestFight.grave(spot);
        party.move(party.players.get(1), 0, 0);
        for (int i = 0; i < 10; i++) {
            helper.assertTrue(grave.tick(party.level(), Keywords.GRAVELORD), "still open");
        }
        // The one sealing it dies: it starts again with whoever steps on next.
        party.remove(party.players.get(1), Party.Gone.DIES);
        helper.assertTrue(grave.tick(party.level(), Keywords.GRAVELORD), "open");
        party.move(party.players.get(2), 0, 0);
        int ticks = 0;
        while (grave.tick(party.level(), Keywords.GRAVELORD) && ticks < 200) {
            ticks++;
        }
        same(helper, party.players.get(2), grave.sealer(), "sealed by a third");
        helper.assertTrue(ticks >= 19, "from the start, took " + ticks);
        party.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_unstrung", timeoutTicks = 500)
    public void theSkullGetsOutAndItsGuardsSpread(GameTestHelper helper) {
        Party party = new Party(helper, 5, at(8, 0), at(-8, 0), at(0, 8));
        Mob boss = party.boss(Keywords.BONE_SOVEREIGN, EntityType.SKELETON, 0, 0);
        party.engage(boss);
        TestMobs.onlyMoves(boss, Keywords.BONE_SOVEREIGN);
        helper.assertTrue(Behaviors.startMove(boss, "royal_guard"), "royal_guard");
        helper.runAtTickTime(
                70, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable"));
        double[] highest = {0};
        helper.runAtTickTime(100, () -> surround(party, boss));
        helper.onEachTick(() -> {
            if (helper.getTick() > 100 && helper.getTick() < 130) {
                highest[0] = Math.max(highest[0], boss.getY() - party.arena.spot(0, 0).y);
            }
        });
        helper.runAtTickTime(
                140,
                () -> {
                    helper.assertTrue(highest[0] > 0.5, "leapt out, rose " + highest[0]);
                    surround(party, boss);
                });
        helper.runAtTickTime(
                152,
                () -> {
                    Set<ServerPlayer> covered = new HashSet<>();
                    for (Mob guard : Summons.of(boss)) {
                        BlockPos to = guard.getNavigation().getTargetPos();
                        if (to == null) {
                            continue;
                        }
                        Vec3 way = Vec3.atBottomCenterOf(to).subtract(boss.position()).normalize();
                        covered.add(
                                party.players.stream()
                                        .max((a, b) ->
                                                Double.compare(
                                                        toward(boss, a, way), toward(boss, b, way)))
                                        .orElseThrow());
                    }
                    helper.assertTrue(
                            covered.size() > 1,
                            "guards toward "
                                    + covered.size()
                                    + " of the players, "
                                    + Summons.of(boss).size()
                                    + " guards");
                    // Two are gone in the middle of the chase.
                    party.remove(party.players.get(0), Party.Gone.LEAVES);
                    party.remove(party.players.get(1), Party.Gone.CHANGES_WORLD);
                });
        helper.runAtTickTime(
                400,
                () -> {
                    helper.assertFalse(Behaviors.isExposed(boss), "rebuilt");
                    helper.assertFalse(Behaviors.isSkull(boss), "whole again");
                    Summons.of(boss).forEach(Mob::discard);
                    party.end();
                });
    }

    private static double toward(Mob boss, ServerPlayer player, Vec3 way) {
        return player.position().subtract(boss.position()).normalize().dot(way);
    }

    /** All three close around it, a third of the way round from each other. */
    private static void surround(Party party, Mob boss) {
        for (int i = 0; i < 3; i++) {
            double angle = Math.PI * 2 * i / 3;
            Vec3 spot = boss.position().add(Math.cos(angle) * 2.5, 0, Math.sin(angle) * 2.5);
            party.players.get(i).teleportTo(spot.x, party.arena.spot(0, 0).y, spot.z);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_crown", timeoutTicks = 400)
    public void aGroupNeedsMoreToCrackTheCrown(GameTestHelper helper) {
        // In plain health, not more of it for a group.
        TestFight.rules(0);
        Party three = new Party(helper, 6, at(8, 0), at(-8, 0), at(0, 8));
        Party left = new Party(helper, 7, at(8, 0), at(-8, 0), at(0, 8));
        Mob whole = three.boss(Keywords.BONE_SOVEREIGN, EntityType.SKELETON, 0, 0);
        Mob cracked = left.boss(Keywords.BONE_SOVEREIGN, EntityType.SKELETON, 0, 0);
        three.engage(whole);
        left.engage(cracked);
        near(helper, 2.2, TestFight.threshold(whole), "three");
        // One leaves before it starts, another after: it goes by those there at its start.
        left.remove(left.players.get(2), Party.Gone.LEAVES);
        near(helper, 1.6, TestFight.threshold(cracked), "two");
        helper.runAtTickTime(
                2,
                () -> {
                    helper.assertTrue(Behaviors.startMove(whole, "vulnerable"), "vulnerable");
                    helper.assertTrue(Behaviors.startMove(cracked, "vulnerable"), "vulnerable");
                });
        helper.runAtTickTime(
                40,
                () -> {
                    left.remove(left.players.get(1), Party.Gone.DIES);
                    // 5% of 900 is 45, or 99 for three and 72 for two.
                    three.take(whole, three.players.get(0), 90);
                    left.take(cracked, left.players.get(0), 60);
                    helper.runAtTickTime(41, () -> {});
                });
        helper.runAtTickTime(45, () -> left.take(cracked, left.players.get(0), 15));
        helper.runAtTickTime(
                235,
                () -> {
                    helper.assertFalse(Behaviors.isExposed(whole), "90 didn't crack it for three");
                    helper.assertTrue(Behaviors.isExposed(cracked), "75 did for two");
                    three.end();
                    TestFight.configRules();
                    left.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_cocoon", timeoutTicks = 300)
    public void aGroupNeedsMoreToTearTheCocoon(GameTestHelper helper) {
        // In plain health, not more of it for a group.
        TestFight.rules(0);
        Party three = new Party(helper, 8, at(8, 0), at(-8, 0), at(0, 8));
        Party leaver = new Party(helper, 9, at(8, 0), at(-8, 0), at(0, 8));
        Mob boss = three.boss(Keywords.SILK_TYRANT, EntityType.SPIDER, 0, 0);
        Mob second = leaver.boss(Keywords.SILK_TYRANT, EntityType.SPIDER, 0, 0);
        three.engage(boss);
        leaver.engage(second);
        leaver.remove(leaver.players.get(2), Party.Gone.DIES);
        helper.runAtTickTime(
                2,
                () -> {
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable");
                    helper.assertTrue(Behaviors.startMove(second, "vulnerable"), "vulnerable");
                });
        helper.runAtTickTime(
                40,
                () -> {
                    // 4% of 900 is 36, or 79 for three and 58 for two.
                    three.take(boss, three.players.get(1), 45);
                    helper.assertFalse(torn(boss), "one player's worth");
                    leaver.remove(leaver.players.get(1), Party.Gone.CHANGES_WORLD);
                    leaver.take(second, leaver.players.get(0), 45);
                    helper.assertFalse(torn(second), "still what two needed");
                    three.take(boss, three.players.get(2), 37);
                    helper.assertTrue(torn(boss), "all together tore it");
                    leaver.take(second, leaver.players.get(0), 15);
                    helper.assertTrue(torn(second), "the one left finishes it");
                    TestFight.configRules();
                    three.end();
                    leaver.end();
                });
    }

    private static boolean torn(Mob spider) {
        return BossPoses.pose(spider, Keywords.SILK_TYRANT).loop().equals("cocoon_back");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_web", timeoutTicks = 200)
    public void anotherPlayerFreesOneFromSilk(GameTestHelper helper) {
        Party party = new Party(helper, 10, at(0, 6), at(0, -9), at(1, -7));
        Mob boss = party.boss(Keywords.SILK_TYRANT, EntityType.SPIDER, 0, 0);
        party.engage(boss);
        ServerPlayer caught = party.players.get(2);
        BlockPos web = caught.blockPosition();
        party.level().setBlock(web, Blocks.COBWEB.defaultBlockState(), 2);
        same(helper, caught, aimed(helper, boss, "web_pounce"), "the caught one comes first");
        Mob next = party.boss(Keywords.SILK_TYRANT, EntityType.SPIDER, 0, 0);
        party.engage(next);
        party.move(party.players.get(1), 1, -6);
        helper.assertTrue(
                party.players.get(1).gameMode.destroyBlock(web), "another breaks the web");
        helper.assertTrue(party.level().getBlockState(web).isAir(), "freed");
        party.move(party.players.get(1), 0, -9);
        same(helper, party.players.get(1), aimed(helper, next, "web_pounce"), "no longer caught");
        party.end();
    }

    private static Object aimed(GameTestHelper helper, Mob boss, String move) {
        helper.assertTrue(Behaviors.startMove(boss, move), move);
        return TestPicks.target(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_sightless", timeoutTicks = 200)
    public void theEndermanGoesToTheLoudest(GameTestHelper helper) {
        Party party = new Party(helper, 11, at(0, 6), at(9, 0), at(-10, 0));
        Mob boss = party.boss(Keywords.VOID_HERALD, EntityType.ENDERMAN, 0, 0);
        party.engage(boss);
        helper.runAtTickTime(
                2, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable"));
        ServerPlayer[] runner = {party.players.get(2)};
        runner[0].setSprinting(true);
        helper.onEachTick(() -> {
            ServerPlayer player = runner[0];
            double step = helper.getTick() % 16 < 8 ? 0.3 : -0.3;
            player.teleportTo(player.getX(), player.getY(), player.getZ() + step);
            player.setOnGround(true);
        });
        helper.runAtTickTime(
                30,
                () -> {
                    hears(helper, boss, party.players.get(2), "the one running, not the nearest");
                    party.remove(party.players.get(2), Party.Gone.DIES);
                    runner[0] = party.players.get(1);
                    runner[0].setSprinting(true);
                });
        helper.runAtTickTime(
                70,
                () -> {
                    hears(helper, boss, party.players.get(1), "the next to make noise");
                    party.end();
                });
    }

    private static void hears(GameTestHelper helper, Mob boss, ServerPlayer player, String what) {
        Vec3 heard = TestExposure.heard(boss);
        helper.assertTrue(
                heard != null && heard.distanceTo(player.position()) < 3,
                what + ": heard " + heard + ", they are at " + player.position());
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_reckoning", timeoutTicks = 100)
    public void allCursesCountTogether(GameTestHelper helper) {
        Party three = new Party(helper, 12, at(0, 6), at(6, 0), at(-6, 0));
        Party fewer = new Party(helper, 13, at(0, 6), at(6, 0), at(-6, 0));
        Mob boss = cursed(three);
        Mob second = cursed(fewer);
        fewer.remove(fewer.players.get(2), Party.Gone.DIES);
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable");
        helper.assertTrue(Behaviors.startMove(second, "vulnerable"), "vulnerable");
        // 1.25, and 0.15 for each of 6 or 3 curses.
        near(helper, 2.15, multiplier(three, boss), "everyone's");
        near(helper, 1.7, multiplier(fewer, second), "without the dead one's");
        three.players.forEach(
                player -> helper.assertFalse(player.hasEffect(MobEffects.UNLUCK), "cleansed"));
        fewer.remove(fewer.players.get(1), Party.Gone.LEAVES);
        near(helper, 1.7, multiplier(fewer, second), "what came back stays");
        three.end();
        fewer.end();
    }

    /** A witch and three players with 1, 2 and 3 curses. */
    private static Mob cursed(Party party) {
        Mob boss = party.boss(Keywords.HEXMOTHER, EntityType.WITCH, 0, 0);
        double each =
                SlopMobAffixes.CONFIG.get().value(Keywords.HEXMOTHER, "curse_mark_seconds") * 20;
        for (int i = 0; i < 3; i++) {
            int ticks = (int) Math.round((i + 1) * each);
            party.players.get(i).addEffect(new MobEffectInstance(MobEffects.UNLUCK, ticks), boss);
        }
        return boss;
    }

    private static double multiplier(Party party, Mob boss) {
        return Behaviors.incomingDamageMultiplier(
                boss, party.level().damageSources().playerAttack(party.players.get(0)));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_congregation", timeoutTicks = 200)
    public void aGroupCallsMoreFollowers(GameTestHelper helper) {
        double[][] spots = {at(0, 8), at(8, 0), at(-8, 0)};
        Party three = new Party(helper, 14, spots);
        Party fewer = new Party(helper, 15, spots);
        Party alone = new Party(helper, 16, spots[0]);
        List<Party> parties = List.of(three, fewer, alone);
        List<Mob> bosses =
                parties.stream()
                        .map(party -> {
                            Mob boss = party.boss(Keywords.ARCHSUMMONER, EntityType.EVOKER, 0, 0);
                            party.engage(boss);
                            return boss;
                        })
                        .toList();
        fewer.remove(fewer.players.get(2), Party.Gone.LEAVES);
        bosses.forEach(boss -> {
            helper.assertTrue(Behaviors.startMove(boss, "dark_congregation"), "congregation");
            TestMobs.onlyMoves(boss, Keywords.ARCHSUMMONER);
        });
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, 6, Summons.of(bosses.get(0)).size(), "three players");
                    same(helper, 5, Summons.of(bosses.get(1)).size(), "two players");
                    same(helper, 4, Summons.of(bosses.get(2)).size(), "alone, as before");
                    helper.assertTrue(
                            Behaviors.startMove(bosses.get(0), "vulnerable"), "vulnerable");
                    // In the middle of Blood Price.
                    three.remove(three.players.get(0), Party.Gone.DIES);
                });
        helper.runAtTickTime(
                150,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(bosses.get(0)), "still paying");
                    helper.assertTrue(
                            Summons.of(bosses.get(0)).stream().allMatch(Steering::isHeld),
                            "they still walk to him");
                });
        helper.runAtTickTime(
                190,
                () -> {
                    bosses.forEach(boss -> Summons.of(boss).forEach(Mob::discard));
                    parties.forEach(Party::end);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_effects")
    public void aBossesEffectsDontFollowAPlayerAway(GameTestHelper helper) {
        Party party = new Party(helper, 17, at(0, 6), at(6, 0), at(-6, 0));
        Mob boss = party.boss(Keywords.HEXMOTHER, EntityType.WITCH, 0, 0);
        for (ServerPlayer player : party.players) {
            player.addEffect(new MobEffectInstance(MobEffects.UNLUCK, 400), boss);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 400), boss);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400));
        }
        ServerPlayer moved = party.players.get(0);
        ServerPlayer left = party.players.get(1);
        ServerPlayer stayed = party.players.get(2);
        party.remove(moved, Party.Gone.CHANGES_WORLD);
        // A real connection's end tells the mods before the player is saved; a test's doesn't.
        ServerPlayConnectionEvents.DISCONNECT
                .invoker()
                .onPlayDisconnect(left.connection, party.level().getServer());
        party.remove(left, Party.Gone.LEAVES);
        helper.runAtTickTime(
                2,
                () -> {
                    for (ServerPlayer gone : List.of(moved, left)) {
                        helper.assertFalse(
                                gone.hasEffect(MobEffects.UNLUCK),
                                "curse taken back from " + (gone == moved ? "moved" : "left"));
                        helper.assertFalse(
                                gone.hasEffect(MobEffects.DARKNESS), "darkness taken back");
                        helper.assertTrue(
                                gone.hasEffect(MobEffects.MOVEMENT_SPEED), "their own stays");
                    }
                    helper.assertTrue(stayed.hasEffect(MobEffects.UNLUCK), "not moved to another");
                    // Nobody's ticks run these down.
                    same(
                            helper,
                            400,
                            stayed.getEffect(MobEffects.UNLUCK).getDuration(),
                            "nor grown");
                    party.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_chain", timeoutTicks = 300)
    public void theChainLetsGoOfOneWhoIsGone(GameTestHelper helper) {
        personal(helper, 20, Keywords.GRAVELORD, EntityType.ZOMBIE, "chain_drag");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_ray", timeoutTicks = 300)
    public void theLanternsThreadSnapsForOneWhoIsGone(GameTestHelper helper) {
        personal(helper, 30, Keywords.HEXMOTHER, EntityType.WITCH, "lantern_ray");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_prison", timeoutTicks = 300)
    public void thePrisonHoldsNobodyElse(GameTestHelper helper) {
        personal(helper, 40, Keywords.BONE_SOVEREIGN, EntityType.SKELETON, "bone_prison");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_sigil", timeoutTicks = 300)
    public void theSigilStaysWhereItWasDrawn(GameTestHelper helper) {
        personal(helper, 50, Keywords.ARCHSUMMONER, EntityType.EVOKER, "blood_sigil");
    }

    /**
     * A move aimed at one player, who dies, leaves or changes world in the middle of it. Nothing of
     * it goes to the other two, who stand well out of its way.
     */
    private static void personal(
            GameTestHelper helper,
            int number,
            Keyword title,
            EntityType<? extends Mob> type,
            String move) {
        for (Party.Gone how : Party.Gone.values()) {
            Party party =
                    new Party(helper, number + how.ordinal(), at(0, 6), at(9, -6), at(-9, -6));
            Mob boss = party.boss(title, type, 0, 0);
            party.engage(boss);
            TestMobs.onlyMoves(boss, title);
            ServerPlayer[] meant = new ServerPlayer[1];
            Vec3[] others = new Vec3[3];
            helper.runAtTickTime(
                    HURTABLE,
                    () -> {
                        helper.assertTrue(Behaviors.startMove(boss, move), move);
                        TestMobs.onlyMoves(boss, title);
                        meant[0] = (ServerPlayer) TestPicks.target(boss);
                        for (int i = 0; i < 3; i++) {
                            others[i] = party.players.get(i).position();
                        }
                    });
            // In the warning for one, and once it has hold of them for another.
            int when = HURTABLE + (move.equals("blood_sigil") ? 10 : 50);
            helper.runAtTickTime(when, () -> party.remove(meant[0], how));
            helper.runAtTickTime(
                    HURTABLE + 180,
                    () -> {
                        for (ServerPlayer other : party.players) {
                            if (other == meant[0]) {
                                continue;
                            }
                            String who = move + " after one " + how;
                            near(helper, 20, other.getHealth(), who + " hurt another");
                            helper.assertTrue(
                                    other.getActiveEffects().isEmpty(), who + " affected another");
                            near(
                                    helper,
                                    0,
                                    other.getDeltaMovement().horizontalDistance(),
                                    who + " pulled another");
                        }
                        party.end();
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_bar", timeoutTicks = 100)
    public void theBarIsForEveryoneInTheFight(GameTestHelper helper) {
        Party party = new Party(helper, 18, at(0, 6), at(6, 0), at(-6, 0));
        Mob boss = party.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        party.engage(boss);
        ServerPlayer[] late = new ServerPlayer[1];
        helper.runAtTickTime(
                10,
                () -> {
                    // Farther than the bar reaches, but in the fight.
                    party.move(party.players.get(1), 0, -40);
                    late[0] = party.join(3, 3);
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "vulnerable");
                });
        helper.runAtTickTime(
                25,
                () -> {
                    var bar = TestBars.bar(boss);
                    for (ServerPlayer player : party.players) {
                        helper.assertTrue(bar.getPlayers().contains(player), "shown the bar");
                    }
                    near(
                            helper,
                            boss.getHealth() / boss.getMaxHealth(),
                            bar.getProgress(),
                            "its health as it is");
                    same(helper, "WHITE", bar.getColor().name(), "in its weak state");
                    party.remove(party.players.get(1), Party.Gone.LEAVES);
                });
        helper.runAtTickTime(
                40,
                () -> {
                    same(helper, 3, TestBars.bar(boss).getPlayers().size(), "without who left");
                    party.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_calm", timeoutTicks = 1700)
    public void aBossWithNobodyLeftCalmsDown(GameTestHelper helper) {
        Party party = new Party(helper, 19, at(0, 8), at(8, 0), at(-8, 0));
        Mob boss = party.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        party.engage(boss);
        // What it raises mustn't decide the test by killing one of them.
        party.players.forEach(player -> player.setInvulnerable(true));
        helper.assertTrue(Behaviors.startMove(boss, "raise_dead"), "raise_dead");
        TestMobs.onlyMoves(boss, Keywords.GRAVELORD);
        float[] health = new float[1];
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertFalse(Summons.of(boss).isEmpty(), "raised");
                    TestExposure.movesDone(boss, 4);
                    boss.setHealth(150);
                    health[0] = boss.getHealth();
                    party.remove(party.players.get(0), Party.Gone.DIES);
                    party.remove(party.players.get(1), Party.Gone.LEAVES);
                });
        helper.runAtTickTime(
                750,
                () -> {
                    helper.assertFalse(Summons.of(boss).isEmpty(), "one is still there");
                    near(helper, health[0], boss.getHealth(), "no healing");
                    party.remove(party.players.get(2), Party.Gone.CHANGES_WORLD);
                });
        helper.runAtTickTime(
                1300,
                () -> {
                    helper.assertFalse(Summons.of(boss).isEmpty(), "not before 30 seconds");
                    near(helper, health[0], boss.getHealth(), "no healing yet");
                });
        helper.runAtTickTime(
                1420,
                () -> {
                    helper.assertTrue(Summons.of(boss).isEmpty(), "the called go");
                    helper.assertTrue(boss.getHealth() > health[0], "healing");
                    helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "slowly");
                    same(helper, 0, TestExposure.movesDone(boss), "moves counted anew");
                });
        helper.runAtTickTime(
                1690,
                () -> {
                    near(helper, boss.getMaxHealth(), boss.getHealth(), "full again");
                    party.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_health")
    public void healthCountsForMoreOnlyWhenSwitchedOn(GameTestHelper helper) {
        TestFight.rules(0);
        Party off = new Party(helper, 21, at(0, 8), at(8, 0), at(-8, 0));
        Mob plain = off.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        off.engage(plain);
        float loses = lost(off, plain);
        TestFight.rules(50);
        Party on = new Party(helper, 22, at(0, 8), at(8, 0), at(-8, 0));
        Mob boss = on.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        near(helper, loses, lost(on, boss), "alone, as ever");
        on.engage(boss);
        near(helper, loses / 2, lost(on, boss), "twice the health for three");
        near(helper, 1.1, TestFight.threshold(boss), "thresholds in damage still grow by 60%");
        boss.setHealth(100);
        TestFight.flatHeal(boss, 10);
        near(helper, 105, boss.getHealth(), "a heal is worth no more either");
        on.remove(on.players.get(1), Party.Gone.LEAVES);
        on.remove(on.players.get(2), Party.Gone.DIES);
        near(helper, loses / 2, lost(on, boss), "it never shrinks");
        TestFight.configRules();
        off.end();
        on.end();
    }

    /** What a hit of the first player takes from it. */
    private static float lost(Party party, Mob boss) {
        float before = boss.getHealth();
        party.hit(boss, party.players.get(0), 20);
        return before - boss.getHealth();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_pauses")
    public void onlyOnABossBlowsDontBlockEachOther(GameTestHelper helper) {
        Party party = new Party(helper, 74, at(0, 6), at(3, 6));
        for (Tier tier : List.of(Tier.NETHERITE, Tier.NETHER_STAR)) {
            Mob boss =
                    party.arena.boss(
                            new Arena.Boss(Keywords.GRAVELORD, EntityType.ZOMBIE), tier, 0, 0);
            helper.assertTrue(blow(party, boss, 0), "the first");
            helper.assertTrue(blow(party, boss, 1), "the second in the same tick");
            helper.assertFalse(blow(party, boss, 0), "the first again");
            helper.assertFalse(blow(party, boss, 1), "the second again");
            boss.discard();
        }
        for (Tier tier : List.of(Tier.NONE, Tier.DIAMOND)) {
            Mob ordinary = EntityType.ZOMBIE.create(party.level());
            ordinary.moveTo(party.arena.spot(0, 0));
            if (tier != Tier.NONE) {
                AffixedMobs.assign(ordinary, tier, List.of(), false);
            }
            helper.assertTrue(blow(party, ordinary, 0), "the first on an ordinary one");
            helper.assertFalse(blow(party, ordinary, 1), "the second, as the game has it");
            ordinary.discard();
        }
        party.end();
    }

    private static boolean blow(Party party, Mob mob, int player) {
        return mob.hurt(party.level().damageSources().playerAttack(party.players.get(player)), 5);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "group_rewards", timeoutTicks = 200)
    public void oneSetOfDropsAndABagForEveryoneWhoTookPart(GameTestHelper helper) {
        Party party = new Party(helper, 23, at(0, 8), at(8, 0), at(-8, 0), at(6, 6), at(-6, 6));
        // Players can't be hurt in the first three seconds after joining.
        helper.runAfterDelay(65, () -> rewarded(helper, party));
    }

    private static void rewarded(GameTestHelper helper, Party party) {
        ServerPlayer killer = party.players.get(0);
        ServerPlayer leaves = party.players.get(1);
        ServerPlayer struck = party.players.get(2);
        ServerPlayer fallen = party.players.get(3);
        ServerPlayer onlooker = party.players.get(4);
        Mob boss = party.boss(Keywords.GRAVELORD, EntityType.ZOMBIE, 0, 0);
        party.take(boss, leaves, 1);
        party.remove(leaves, Party.Gone.LEAVES);
        struck.hurt(party.level().damageSources().mobAttack(boss), 1);
        fallen.hurt(party.level().damageSources().mobAttack(boss), 10_000);
        helper.assertTrue(fallen.isDeadOrDying(), "dead");
        party.take(boss, killer, boss.getHealth() + 100);
        helper.assertFalse(boss.isAlive(), "killed");

        List<ItemEntity> scrap =
                party.level()
                        .getEntitiesOfClass(
                                ItemEntity.class,
                                boss.getBoundingBox().inflate(6),
                                drop -> drop.getItem().is(Items.NETHERITE_SCRAP));
        same(helper, 1, scrap.size(), "one set");
        helper.assertFalse(
                scrap.getFirst().saveWithoutId(new CompoundTag()).contains("Owner"),
                "for whoever takes it");
        same(helper, 1, bags(killer), "for the killer");
        same(helper, 1, bags(struck), "for one it only hurt");
        same(helper, 0, bags(onlooker), "for one who looked on");
        BagStore waiting = BagStore.of(party.level().getServer());
        same(helper, Map.of(BAG, 1), waiting.of(leaves.getUUID()), "for one who left");
        same(helper, Map.of(BAG, 1), waiting.of(fallen.getUUID()), "for one it killed");
        same(helper, Map.of(), waiting.of(onlooker.getUUID()), "nothing waits");
        party.end();
    }

    private static int bags(ServerPlayer player) {
        return player.getInventory().items.stream()
                .filter(stack -> Bags.kind(stack).filter(BAG::equals).isPresent())
                .mapToInt(ItemStack::getCount)
                .sum();
    }
}
