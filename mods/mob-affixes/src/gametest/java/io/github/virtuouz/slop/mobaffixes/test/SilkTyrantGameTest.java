package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SilkTyrantGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(SilkTyrantGameTest.class);
    // Where the boss stands, so that its targets have room to the south of it.
    private static final BlockPos NEST = new BlockPos(3, 2, 1);
    // Above the other tests, for shots that travel further than the structure is wide.
    private static final int HIGH = 60;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 130)
    public void slashStrikesAfterItsWindUpAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(2));
        float full = cow.getHealth();
        use(helper, boss, cow, "slash", 2);
        helper.runAtTickTime(18, () -> near(helper, full, cow.getHealth(), "before the strike"));
        helper.runAtTickTime(
                24,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "cut");
                    cow.setHealth(full);
                });
        use(helper, boss, cow, "slash", 70);
        helper.runAtTickTime(71, () -> move(helper, cow, NEST.south(5)));
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, full, cow.getHealth(), "stepped out of reach");
                    end(helper, boss, cow);
                });
    }

    /**
     * The Maw swings longer and harder, and what is caught doesn't make her deadlier than before.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void mawSlashesLaterAndHarder(GameTestHelper helper) {
        floor(helper);
        List<Mob> cows = new ArrayList<>();
        List<Mob> bosses = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Mob boss = spawn(helper, EntityType.SPIDER, Tier.NETHER_STAR, Keywords.SILK_TYRANT);
            boss.setPos(center(helper, new BlockPos(1 + 5 * i, 2, 1)));
            TestMobs.onlyMoves(boss, Keywords.SILK_TYRANT);
            Mob cow = cow(helper, new BlockPos(1 + 5 * i, 2, 3));
            cows.add(cow);
            bosses.add(boss);
        }
        Mob plain = cows.get(0);
        Mob caught = cows.get(1);
        use(helper, bosses.get(0), plain, "slash", 2);
        helper.runAtTickTime(22, () -> near(helper, 200, plain.getHealth(), "before the strike"));
        helper.runAtTickTime(
                27,
                () -> {
                    near(helper, 50 * 0.96, 200 - plain.getHealth(), "a plain blow");
                    bosses.get(0).discard();
                    caught.setHealth(200);
                    caught.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
                    Cooldowns.start(caught, "silk_tyrant.snared", 100);
                });
        use(helper, bosses.get(1), caught, "slash", 40);
        helper.runAtTickTime(
                66,
                () -> {
                    near(helper, 50 * 0.96 * 1.2, 200 - caught.getHealth(), "a blow on prey");
                    bosses.get(1).discard();
                    cows.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void webPounceSnaresTheMarkAndLandsOnIt(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        boss.setNoAi(false);
        BlockPos mark = new BlockPos(5, 2, 5);
        Mob cow = cow(helper, mark);
        float full = cow.getHealth();
        use(helper, boss, cow, "web_pounce", 5);
        helper.runAtTickTime(
                33,
                () -> {
                    same(helper, "web_pounce", pose(boss).move(), "animation");
                    same(helper, 0, webs(helper).size(), "warning first");
                    near(helper, full, cow.getHealth(), "before the strike");
                });
        helper.runAtTickTime(
                37,
                () -> {
                    same(helper, 5, webs(helper).size(), "webs");
                    helper.assertTrue(webs(helper).contains(mark), "web on the mark");
                    helper.assertTrue(!boss.onGround(), "in the air");
                    near(helper, full, cow.getHealth(), "not before it lands");
                });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "landed on it");
                });
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 0, webs(helper).size(), "webs gone");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void webPounceCanBeEscaped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        boss.setNoAi(false);
        Mob cow = cow(helper, new BlockPos(5, 2, 5));
        float full = cow.getHealth();
        use(helper, boss, cow, "web_pounce", 5);
        // After the mark stopped following.
        helper.runAtTickTime(28, () -> move(helper, cow, new BlockPos(0, 2, 7)));
        // Just after it lands.
        helper.runAtTickTime(
                50,
                () -> {
                    Vec3 mark = center(helper, new BlockPos(5, 2, 5));
                    double miss = boss.position().subtract(mark).horizontalDistance();
                    LOGGER.info("Pounce landed {} blocks from its mark", miss);
                    helper.assertTrue(miss < 0.6, "missed the mark by " + miss);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "escaped");
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void silkSpitSlowsAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(6));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_spit", 2);
        helper.runAtTickTime(
                21,
                () -> {
                    near(helper, full, cow.getHealth(), "before the strike");
                    helper.assertTrue(!cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "not yet");
                });
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "spat on");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                    helper.assertTrue(!Cooldowns.ready(cow, "silk_tyrant.snared"), "snared");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        use(helper, boss, cow, "silk_spit", 70);
        // After the aim locked.
        helper.runAtTickTime(86, () -> move(helper, cow, NEST.south(6).east(3)));
        helper.runAtTickTime(
                120,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    end(helper, boss, cow);
                });
    }

    /** A cow in a cobweb, or slowed by her silk, is cut harder. Other slowness doesn't count. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void preyIsCutHarder(GameTestHelper helper) {
        floor(helper);
        List<Mob> cows = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Mob boss = boss(helper, new BlockPos(2 * i, 2, 1));
            Mob cow = cow(helper, new BlockPos(2 * i, 2, 3));
            cows.add(cow);
            use(helper, boss, cow, "slash", 2);
        }
        helper.setBlock(2, 2, 3, Blocks.COBWEB);
        cows.get(2).addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        cows.get(3).addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        Cooldowns.start(cows.get(3), "silk_tyrant.snared", 100);
        helper.runAtTickTime(
                26,
                () -> {
                    float plain = 200 - cows.get(0).getHealth();
                    helper.assertTrue(plain > 0, "cut");
                    near(helper, plain * 1.6, 200 - cows.get(1).getHealth(), "in a web");
                    near(helper, plain, 200 - cows.get(2).getHealth(), "other slowness");
                    near(helper, plain * 1.6, 200 - cows.get(3).getHealth(), "her silk");
                    helper.setBlock(2, 2, 3, Blocks.AIR);
                    cows.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    /** It crosses from the boss's right to its left, so a target on the left is cut late. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void silkLashSweepsAnArc(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        BlockPos middle = NEST.south(5);
        Mob cow = cow(helper, middle);
        float full = cow.getHealth();
        List<Long> hits = new ArrayList<>();
        float[] health = {full};
        helper.onEachTick(() -> {
            if (cow.getHealth() < health[0]) {
                hits.add(helper.getTick());
            }
            health[0] = cow.getHealth();
        });
        use(helper, boss, cow, "silk_lash", 2);
        // Well off the middle, to the boss's left, after the aim locked.
        helper.runAtTickTime(26, () -> move(helper, cow, middle.east(3)));
        helper.runAtTickTime(31, () -> near(helper, full, cow.getHealth(), "before the strike"));
        helper.runAtTickTime(
                75,
                () -> {
                    same(helper, 1, hits.size(), "cut once at " + hits);
                    helper.assertTrue(hits.getFirst() >= 47, "late in the sweep: " + hits);
                    cow.setHealth(full);
                    health[0] = full;
                });
        // Behind it is out of the arc.
        use(helper, boss, cow, "silk_lash", 106);
        helper.runAtTickTime(130, () -> move(helper, cow, new BlockPos(3, 2, 0)));
        helper.runAtTickTime(
                176,
                () -> {
                    near(helper, full, cow.getHealth(), "out of the arc");
                    end(helper, boss, cow);
                });
    }

    /** One cow is high enough off the ground to clear the strand, the other isn't. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void silkLashIsJumpedOver(GameTestHelper helper) {
        floor(helper);
        Mob high = boss(helper, NEST.west(3));
        Mob low = boss(helper, NEST.east(3));
        Mob jumper = cow(helper, NEST.west(3).south(5));
        Mob hopper = cow(helper, NEST.east(3).south(5));
        float full = jumper.getHealth();
        use(helper, high, jumper, "silk_lash", 2);
        use(helper, low, hopper, "silk_lash", 2);
        helper.runAtTickTime(
                28,
                () -> {
                    lift(jumper, 0.9);
                    lift(hopper, 0.4);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    near(helper, full, jumper.getHealth(), "jumped over it");
                    helper.assertTrue(hopper.getHealth() < full, "caught by the shins");
                    high.discard();
                    jumper.discard();
                    end(helper, low, hopper);
                });
    }

    private static void lift(Mob cow, double up) {
        cow.setNoGravity(true);
        cow.setDeltaMovement(Vec3.ZERO);
        cow.setPos(cow.getX(), cow.getY() + up, cow.getZ());
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void silkLashIsStoppedByAWall(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_lash", 2);
        helper.runAtTickTime(
                20,
                () -> {
                    for (int x = 0; x < 8; x++) {
                        for (int y = 2; y < 6; y++) {
                            helper.setBlock(x, y, 4, Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, full, cow.getHealth(), "behind a wall");
                    end(helper, boss, cow);
                });
    }

    /** She vanishes at the strike and comes down on the mark, visible again. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void ambushVanishesAndDropsOnItsMark(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        BlockPos mark = new BlockPos(5, 2, 5);
        Mob cow = cow(helper, mark);
        float full = cow.getHealth();
        use(helper, boss, cow, "ambush", 2);
        helper.runAtTickTime(34, () -> helper.assertTrue(!boss.isInvisible(), "still climbing"));
        helper.runAtTickTime(
                42,
                () -> {
                    helper.assertTrue(boss.isInvisible(), "gone");
                    same(helper, "", pose(boss).move(), "hidden");
                });
        helper.runAtTickTime(
                68,
                () -> {
                    same(helper, "ambush_drop", pose(boss).move(), "animation");
                    helper.assertTrue(boss.isInvisible(), "still gone");
                });
        helper.runAtTickTime(
                86,
                () -> {
                    helper.assertTrue(!boss.isInvisible(), "seen as she falls");
                    near(helper, full, cow.getHealth(), "no damage before she lands");
                });
        helper.runAtTickTime(
                94,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "landed on it");
                    double off = boss.position().distanceTo(center(helper, mark));
                    helper.assertTrue(off < 0.5, "off the mark by " + off);
                });
        helper.runAtTickTime(
                120,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "over");
                    helper.assertTrue(!boss.isInvisible(), "visible");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 170)
    public void ambushCanBeEscapedAndComesSoonerWhenEnraged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        Mob cow = cow(helper, new BlockPos(5, 2, 5));
        Mob raging = boss(helper, new BlockPos(6, 2, 1));
        raging.setHealth(raging.getMaxHealth() * 0.3F);
        Mob other = cow(helper, new BlockPos(2, 2, 6));
        float full = cow.getHealth();
        use(helper, boss, cow, "ambush", 45);
        use(helper, raging, other, "ambush", 45);
        // The calm one lands at 133 ticks, the enraged one 15 before. The mark holds from 121.
        helper.runAtTickTime(110, () -> helper.assertTrue(other.getHealth() == full, "not yet"));
        helper.runAtTickTime(
                123,
                () -> {
                    helper.assertTrue(other.getHealth() < full, "enraged one is down already");
                    move(helper, cow, new BlockPos(1, 2, 6));
                });
        helper.runAtTickTime(
                126,
                () -> {
                    raging.discard();
                    other.discard();
                });
        helper.runAtTickTime(
                148,
                () -> {
                    near(helper, full, cow.getHealth(), "escaped");
                    end(helper, boss, cow);
                });
    }

    /** Neither death, saving nor losing its target leaves her invisible. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void invisibilityNeverStays(GameTestHelper helper) {
        floor(helper);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        Mob dying = boss(helper, new BlockPos(1, 2, 1));
        Mob saved = boss(helper, new BlockPos(3, 2, 1));
        use(helper, dying, cow, "ambush", 2);
        use(helper, saved, cow, "ambush", 2);
        helper.runAtTickTime(
                42,
                () -> {
                    helper.assertTrue(dying.isInvisible() && saved.isInvisible(), "gone");
                    kill(helper, dying);
                    helper.assertTrue(!dying.isInvisible(), "death shows her");
                    CompoundTag tag = new CompoundTag();
                    saved.save(tag);
                    saved.discard();
                    Mob loaded =
                            (Mob)
                                    EntityType.loadEntityRecursive(
                                            tag,
                                            helper.getLevel(),
                                            entity -> {
                                                helper.getLevel().addFreshEntity(entity);
                                                return entity;
                                            });
                    helper.runAfterDelay(
                            60,
                            () -> {
                                helper.assertTrue(!loaded.isInvisible(), "shown after a reload");
                                near(helper, full, cow.getHealth(), "and no drop");
                                dying.discard();
                                end(helper, loaded, cow);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
    public void enragedPounceRestsLessLong(GameTestHelper helper) {
        floor(helper);
        Mob calm = boss(helper, NEST);
        Mob raging = boss(helper, NEST.east(2));
        raging.setHealth(raging.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, NEST.south(5));
        // After the roar that enraging brings.
        helper.runAtTickTime(
                45,
                () -> {
                    for (Mob boss : List.of(calm, raging)) {
                        boss.setTarget(cow);
                        helper.assertTrue(Behaviors.startMove(boss, "web_pounce"), "starts");
                    }
                });
        helper.runAtTickTime(
                46,
                () -> {
                    helper.assertTrue(!rested(raging) && !rested(calm), "both resting");
                });
        // Nine seconds on: past the enraged rest of 8 s, within the calm one of 14 s.
        helper.runAtTickTime(
                45 + 180,
                () -> {
                    helper.assertTrue(rested(raging), "enraged one is ready");
                    helper.assertTrue(!rested(calm), "calm one still rests");
                    calm.discard();
                    raging.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    private static boolean rested(Mob mob) {
        return Cooldowns.ready(mob, "move.web_pounce");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enrageShrieksWithoutHurting(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(2, () -> Cooldowns.start(boss, "move.enrage", 0));
        helper.runAtTickTime(
                3,
                () -> {
                    boss.setTarget(cow);
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                });
        helper.runAtTickTime(10, () -> same(helper, "enrage", pose(boss).move(), "roar"));
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "harmless");
                    end(helper, boss, cow);
                });
    }

    /** Dying in a wind-up or in the middle of the sweep leaves nothing behind. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void deathCancelsItsMoves(GameTestHelper helper) {
        floor(helper);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        List<Mob> bosses = new ArrayList<>();
        List<String> moves = List.of("web_pounce", "ambush", "slash", "silk_spit");
        for (int i = 0; i < moves.size(); i++) {
            Mob boss = boss(helper, new BlockPos(1 + i, 2, 1));
            bosses.add(boss);
            use(helper, boss, cow, moves.get(i), 2);
        }
        Mob lasher = boss(helper, new BlockPos(5, 2, 1));
        bosses.add(lasher);
        use(helper, lasher, cow, "silk_lash", 2);
        helper.runAtTickTime(8, () -> bosses.forEach(boss -> kill(helper, boss)));
        helper.runAtTickTime(
                90,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage");
                    same(helper, 0, webs(helper).size(), "no webs");
                    for (Mob boss : bosses) {
                        boss.discard();
                    }
                    cow.discard();
                    helper.succeed();
                });
    }

    /** Long enough for their deaths to be seen to the end. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void theirBodiesStayAsLongAsTheyDie(GameTestHelper helper) {
        Mob matriarch = spawn(helper, EntityType.SPIDER, Tier.NETHERITE, Keywords.SILK_TYRANT);
        Mob maw = spawn(helper, EntityType.SPIDER, Tier.NETHER_STAR, Keywords.SILK_TYRANT);
        matriarch.kill();
        maw.kill();
        helper.succeedWhen(() -> {
            helper.assertTrue(matriarch.isRemoved() && maw.isRemoved(), "still there");
            same(helper, 90, matriarch.deathTime, "ticks of the Matriarch");
            same(helper, 98, maw.deathTime, "ticks of the Maw");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathMidSweepStopsTheLash(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        BlockPos left = NEST.south(5).east(3);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_lash", 2);
        helper.runAtTickTime(26, () -> move(helper, cow, left));
        // Before the sweep has got round to it.
        helper.runAtTickTime(36, () -> kill(helper, boss));
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage");
                    end(helper, boss, cow);
                });
    }

    /** Netherite with Protection IV survives each move at the highest tier. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1100, batch = "silk_players")
    public void movesLeaveNetheriteStandingAndShieldsBlock(GameTestHelper helper) {
        floor(helper);
        Mob boss =
                spawn(
                        helper,
                        EntityType.SPIDER,
                        Tier.NETHER_STAR,
                        Keywords.SILK_TYRANT,
                        Keywords.VENOMOUS);
        boss.setPos(center(helper, NEST));
        TestMobs.onlyMoves(boss, Keywords.SILK_TYRANT);
        Vec3 stand = center(helper, NEST.south(2));
        ServerPlayer player = tank(helper, stand);
        // A new player can't be hurt for 60 ticks.
        int at = 65;
        int moves = 0;
        for (String name :
                List.of("slash", "web_pounce", "silk_spit", "silk_lash", "ambush", "slash")) {
            // The last one is a slash on prey, the hardest she hits.
            boolean prey = ++moves == 6;
            helper.runAtTickTime(
                    at,
                    () -> {
                        ready(player, stand);
                        // The ambush left her somewhere else.
                        boss.setPos(center(helper, NEST));
                        if (prey) {
                            helper.setBlock(NEST.south(2), Blocks.COBWEB);
                        }
                        boss.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(boss, name), "starts " + name);
                        Cooldowns.start(boss, "move." + name, 1_000_000);
                    });
            helper.runAtTickTime(
                    at + 125,
                    () -> {
                        float damage = player.getMaxHealth() - player.getHealth();
                        LOGGER.info(
                                "{} did {} damage through Protection IV netherite", name, damage);
                        helper.assertTrue(damage > 0, name + " did no damage");
                        helper.assertTrue(player.isAlive() && damage < 15, name + " did " + damage);
                    });
            at += 140;
        }
        // The lash before it is still recovering.
        int blocked = at + 20;
        helper.runAtTickTime(
                blocked,
                () -> {
                    helper.setBlock(NEST.south(2), Blocks.AIR);
                    ready(player, stand);
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    boss.setTarget(player);
                    helper.assertTrue(Behaviors.startMove(boss, "silk_spit"), "starts");
                });
        helper.runAtTickTime(
                blocked + 50,
                () -> {
                    helper.assertTrue(player.isBlocking(), "shield up");
                    near(helper, player.getMaxHealth(), player.getHealth(), "blocked");
                    helper.assertTrue(
                            !player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "not slowed");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    boss.discard();
                    helper.succeed();
                });
    }

    /** She leaves her target for a player caught in a web, until milk or the web lets it go. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "silk_prey")
    public void sheGoesForWhoeverIsCaught(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(2));
        ServerPlayer player = tank(helper, center(helper, NEST.south(5).east(2)));
        boss.setTarget(cow);
        helper.runAtTickTime(
                10,
                () -> {
                    same(helper, cow, boss.getTarget(), "nobody is caught");
                    helper.setBlock(NEST.south(5).east(2), Blocks.COBWEB);
                });
        helper.runAtTickTime(
                20,
                () -> {
                    same(helper, player, boss.getTarget(), "caught in a web");
                    helper.setBlock(NEST.south(5).east(2), Blocks.AIR);
                    boss.setTarget(cow);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
                    Cooldowns.start(player, "silk_tyrant.snared", 200);
                });
        helper.runAtTickTime(
                30,
                () -> {
                    same(helper, player, boss.getTarget(), "slowed by her silk");
                    // Milk ends it.
                    player.removeAllEffects();
                    boss.setTarget(cow);
                });
        helper.runAtTickTime(
                40,
                () -> {
                    same(helper, cow, boss.getTarget(), "free again");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    end(helper, boss, cow);
                });
    }

    private static void ready(ServerPlayer player, Vec3 stand) {
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        // Facing north, toward the boss.
        player.teleportTo(player.serverLevel(), stand.x, stand.y, stand.z, 180, 0);
    }

    /** A survival player in netherite with Protection IV. */
    private static ServerPlayer tank(GameTestHelper helper, Vec3 stand) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "silk-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return false;
                    }

                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, stand.x, stand.y, stand.z, 180, 0);
        Holder<Enchantment> protection =
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        same(helper, 20, player.getArmorValue(), "armor");
        // And nothing else does either, which a raised shield needs.
        helper.onEachTick(() -> {
            if (player.isUsingItem()) {
                player.doTick();
            }
        });
        return player;
    }

    private static void wear(
            ServerPlayer player, EquipmentSlot slot, Item item, Holder<Enchantment> protection) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(protection, 4);
        player.setItemSlot(slot, stack);
    }

    /** A Silk Tyrant that only moves when told to. */
    private static Mob boss(GameTestHelper helper, BlockPos pos) {
        Mob boss = spawn(helper, EntityType.SPIDER, Tier.NETHERITE, Keywords.SILK_TYRANT);
        boss.setPos(center(helper, pos));
        TestMobs.onlyMoves(boss, Keywords.SILK_TYRANT);
        return boss;
    }

    private static Mob cow(GameTestHelper helper, BlockPos pos) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, pos);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        // Or a hit moves it out of the next one.
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return cow;
    }

    private static void use(GameTestHelper helper, Mob boss, Mob target, String move, int tick) {
        helper.runAtTickTime(
                tick,
                () -> {
                    boss.setTarget(target);
                    helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
                    // Or it would use it again by itself once it has rested.
                    Cooldowns.start(boss, "move." + move, 1_000_000);
                });
    }

    // Her weak state. Its spinning takes 30 ticks, the cocoon 120 and lying on her back 60.

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "cocoon_start")
    public void cocoonStartsByItselfAndByName(GameTestHelper helper) {
        floor(helper);
        Mob counted = boss(helper, new BlockPos(2, 2, 3));
        Mob named = boss(helper, new BlockPos(6, 2, 3));
        TestExposure.movesDone(counted, 5);
        helper.runAtTickTime(2, () -> cocoon(helper, named));
        helper.runAtTickTime(
                10,
                () -> {
                    for (Mob boss : List.of(counted, named)) {
                        helper.assertTrue(Behaviors.isExposed(boss), "in her state");
                        same(helper, "cocoon", pose(boss).loop(), "loop");
                        same(helper, "cocoon_spin", pose(boss).move(), "spinning");
                        same(
                                helper,
                                BossEvent.BossBarColor.WHITE,
                                Minibosses.barColor(boss),
                                "bar");
                        near(helper, 10, hit(boss, 10), "normal damage while spinning");
                    }
                });
        helper.runAtTickTime(
                45,
                () -> {
                    near(helper, 10, hit(named, 5), "in the cocoon");
                    counted.discard();
                    named.discard();
                    helper.succeed();
                });
    }

    /** She heals by the second, breaks out, throws webs as it bursts, unfolds and attacks. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 320, batch = "cocoon_burst")
    public void cocoonHealsThenBurstsIntoWebs(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(4, 2, 4));
        Cooldowns.start(boss, "move.slash", 0);
        // No target yet, so that she doesn't slash before the cocoon.
        boss.setHealth(150);
        cocoon(helper, boss);
        Mob cow = cow(helper, new BlockPos(0, 2, 0));
        List<BlockPos> kept = List.of(new BlockPos(2, 2, 4), new BlockPos(6, 2, 4));
        kept.forEach(pos -> helper.setBlock(pos, Blocks.TORCH));
        Set<String> seen = moves(helper, boss);
        helper.runAtTickTime(40, () -> near(helper, 150, boss.getHealth(), "spinning heals none"));
        helper.runAtTickTime(60, () -> near(helper, 163.5, boss.getHealth(), "one second"));
        helper.runAtTickTime(80, () -> near(helper, 177, boss.getHealth(), "two seconds"));
        helper.runAtTickTime(120, () -> same(helper, "", pose(boss).move(), "still wound up"));
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, "cocoon_hatch", pose(boss).move(), "breaking out");
                    helper.assertTrue(!MobLooks.isMarked(boss, "wrapped"), "drawn with it");
                    same(helper, 0, websAround(helper).size(), "no webs yet");
                    boss.setPos(center(helper, new BlockPos(4, 2, 4)));
                    move(helper, cow, new BlockPos(4, 2, 5));
                    boss.setTarget(cow);
                });
        helper.runAtTickTime(
                154,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "burst");
                    near(helper, 231, boss.getHealth(), "six heals");
                    helper.assertTrue(seen.contains("cocoon_burst"), "animation: " + seen);
                    same(helper, 6, websAround(helper).size(), "webs");
                    for (BlockPos pos : kept) {
                        helper.assertBlockPresent(Blocks.TORCH, pos);
                    }
                });
        helper.runAtTickTime(
                170, () -> helper.assertTrue(!Behaviors.isAttacking(boss), "unfolds first"));
        helper.runAtTickTime(
                190, () -> helper.assertTrue(Behaviors.isAttacking(boss), "then attacks"));
        helper.runAtTickTime(
                262,
                () -> {
                    same(helper, 0, websAround(helper).size(), "webs gone");
                    kept.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void cocoonHitsStopTheHealing(GameTestHelper helper) {
        floor(helper);
        Mob once = boss(helper, new BlockPos(2, 2, 3));
        Mob often = boss(helper, new BlockPos(6, 2, 3));
        for (Mob boss : List.of(once, often)) {
            boss.setHealth(150);
            cocoon(helper, boss);
        }
        // Just before her first heal, which then waits a second.
        helper.runAtTickTime(45, () -> hit(once, 1));
        for (int tick = 35; tick < 140; tick += 15) {
            helper.runAtTickTime(tick, () -> hit(often, 0.5F));
        }
        helper.runAtTickTime(60, () -> near(helper, 148, once.getHealth(), "not healing"));
        helper.runAtTickTime(80, () -> near(helper, 161.5, once.getHealth(), "healing again"));
        helper.runAtTickTime(
                140,
                () -> {
                    near(helper, 150 - 7, often.getHealth(), "never healed");
                    once.discard();
                    often.discard();
                    helper.succeed();
                });
    }

    /** 8% of her health tears it open. She lies on her back and can't heal or act. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void cocoonTornOpenLeavesHerOnHerBack(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(4, 2, 4));
        boss.setHealth(150);
        cocoon(helper, boss);
        float[] torn = new float[1];
        Set<String> seen = moves(helper, boss);
        // 20 of the 36 it takes.
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(MobLooks.isMarked(boss, "wrapped"), "drawn as a cocoon");
                    hit(boss, 10);
                    same(helper, "cocoon_frayed", pose(boss).loop(), "fraying");
                    helper.assertTrue(MobLooks.isMarked(boss, "cocoon_split_1"), "split");
                });
        helper.runAtTickTime(
                44,
                () -> {
                    near(helper, 20, hit(boss, 10), "the tearing hit");
                    same(helper, "cocoon_back", pose(boss).loop(), "on her back");
                    same(helper, "cocoon_torn", pose(boss).move(), "falling out");
                    helper.assertTrue(!MobLooks.isMarked(boss, "wrapped"), "drawn as herself");
                    helper.assertTrue(!MobLooks.isMarked(boss, "cocoon_split_1"), "whole again");
                    near(helper, 17.5, hit(boss, 10), "helpless");
                    torn[0] = boss.getHealth();
                });
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(boss), "still down");
                    near(helper, torn[0], boss.getHealth(), "no healing");
                });
        helper.runAtTickTime(
                112,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "up again");
                    helper.assertTrue(seen.contains("cocoon_rise"), "getting up: " + seen);
                    same(helper, "", pose(boss).loop(), "no loop");
                    same(helper, 0, webs(helper).size(), "no webs");
                    boss.discard();
                    helper.succeed();
                });
    }

    /** Burning, it doesn't heal, and hits count double toward tearing it. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void cocoonFearsFire(GameTestHelper helper) {
        floor(helper);
        Mob burning = boss(helper, new BlockPos(1, 2, 3));
        Mob struck = boss(helper, new BlockPos(4, 2, 3));
        Mob dry = boss(helper, new BlockPos(6, 2, 3));
        for (Mob boss : List.of(burning, struck, dry)) {
            boss.setHealth(150);
            cocoon(helper, boss);
        }
        helper.runAtTickTime(
                35,
                () -> {
                    burning.setRemainingFireTicks(400);
                    struck.setRemainingFireTicks(400);
                });
        // 13.5 damage: enough only if it counts twice.
        helper.runAtTickTime(
                45,
                () -> {
                    hit(struck, 9);
                    hit(dry, 9);
                    same(helper, "cocoon_back", pose(struck).loop(), "torn");
                    same(helper, "cocoon_frayed", pose(dry).loop(), "not torn");
                });
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(burning.getHealth() <= 150, "no healing while burning");
                    helper.assertTrue(dry.getHealth() > 150, "heals when not burning");
                    burning.discard();
                    struck.discard();
                    dry.discard();
                    helper.succeed();
                });
    }

    /** 30% of her health is all her cocoons ever give back, also after a restart. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 550)
    public void cocoonHealingIsCapped(GameTestHelper helper) {
        floor(helper);
        Mob first = boss(helper, new BlockPos(4, 2, 4));
        first.setHealth(360); // above the 35% that enrages her
        cocoon(helper, first);
        Mob[] boss = {first};
        helper.runAtTickTime(
                160,
                () -> {
                    near(helper, 441, boss[0].getHealth(), "one cocoon");
                    boss[0] = reload(helper, boss[0]);
                });
        helper.runAtTickTime(180, () -> cocoon(helper, boss[0]));
        helper.runAtTickTime(
                345,
                () -> {
                    near(helper, 495, boss[0].getHealth(), "capped at 135 in all");
                    cocoon(helper, boss[0]);
                });
        helper.runAtTickTime(
                510,
                () -> {
                    near(helper, 495, boss[0].getHealth(), "nothing left");
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    boss[0].discard();
                    helper.succeed();
                });
    }

    /** Neither death nor a restart leaves her held, on her back or wrapped up. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void cocoonNeverStays(GameTestHelper helper) {
        floor(helper);
        List<Mob> bosses = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Mob boss = boss(helper, new BlockPos(1 + 2 * i, 2, 3));
            bosses.add(boss);
            cocoon(helper, boss);
        }
        // The first two are torn open, the others still wound up.
        helper.runAtTickTime(
                40,
                () -> {
                    hit(bosses.get(0), 20);
                    hit(bosses.get(1), 20);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    List<Mob> after = new ArrayList<>();
                    for (int i = 0; i < 4; i++) {
                        Mob boss = bosses.get(i);
                        if (i % 2 == 0) {
                            kill(helper, boss);
                            after.add(boss);
                        } else {
                            after.add(reload(helper, boss));
                        }
                    }
                    helper.runAfterDelay(
                            5,
                            () -> {
                                for (Mob boss : after) {
                                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                                    helper.assertTrue(!boss.isInvisible(), "visible");
                                    same(helper, "", pose(boss).loop(), "no loop");
                                    helper.assertTrue(
                                            !boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE)
                                                    .hasModifier(
                                                            SlopMobAffixes.id("exposure_held")),
                                            "not held");
                                    boss.discard();
                                }
                                same(helper, 0, webs(helper).size(), "no webs");
                                helper.succeed();
                            });
                });
    }

    /** Damage from all players adds up, and one may leave in the middle. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160, batch = "cocoon_players")
    public void cocoonIsTornByPlayersTogether(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(3, 2, 4));
        ServerPlayer near = tank(helper, center(helper, new BlockPos(3, 2, 6)));
        ServerPlayer far = tank(helper, center(helper, new BlockPos(7, 2, 4)));
        Vec3 start = boss.position();
        cocoon(helper, boss);
        helper.runAtTickTime(
                25,
                () -> {
                    // Away from the nearer one, who stands to the south.
                    helper.assertTrue(boss.getZ() < start.z - 1, "backed north");
                    near(helper, start.x, boss.getX(), "straight");
                });
        helper.runAtTickTime(
                40,
                () -> {
                    // Her armor takes some of it.
                    strike(boss, near, 18);
                    same(helper, "cocoon_frayed", pose(boss).loop(), "one is not enough");
                });
        helper.runAtTickTime(45, () -> helper.getLevel().getServer().getPlayerList().remove(near));
        helper.runAtTickTime(
                55,
                () -> {
                    strike(boss, far, 18);
                    same(helper, "cocoon_back", pose(boss).loop(), "torn by the second");
                });
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    helper.getLevel().getServer().getPlayerList().remove(far);
                    boss.discard();
                    helper.succeed();
                });
    }

    /** Every animation it has been seen to start. One that struck is not told to newcomers. */
    private static Set<String> moves(GameTestHelper helper, Mob boss) {
        Set<String> seen = new HashSet<>();
        helper.onEachTick(() -> seen.add(pose(boss).move()));
        return seen;
    }

    /** A burst throws webs past the edge of the test's room too. */
    private static List<BlockPos> websAround(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(-2, 0, -2, 10, 4, 10)
                .filter(pos ->
                        helper.getLevel().getBlockState(helper.absolutePos(pos)).is(Blocks.COBWEB))
                .map(BlockPos::immutable)
                .toList();
    }

    private static void cocoon(GameTestHelper helper, Mob boss) {
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "starts the cocoon");
    }

    /** Hits it, and returns the health it lost. */
    private static float hit(Mob boss, float damage) {
        float before = boss.getHealth();
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().generic(), damage);
        return before - boss.getHealth();
    }

    private static void strike(Mob boss, ServerPlayer player, float damage) {
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().playerAttack(player), damage);
    }

    /** As after a restart: saved, gone and loaded again. */
    private static Mob reload(GameTestHelper helper, Mob mob) {
        CompoundTag tag = new CompoundTag();
        mob.save(tag);
        mob.discard();
        return (Mob)
                EntityType.loadEntityRecursive(
                        tag,
                        helper.getLevel(),
                        entity -> {
                            helper.getLevel().addFreshEntity(entity);
                            return entity;
                        });
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        Vec3 at = center(helper, to);
        mob.teleportTo(at.x, at.y, at.z);
    }

    private static Vec3 center(GameTestHelper helper, BlockPos pos) {
        return Vec3.atBottomCenterOf(helper.absolutePos(pos));
    }

    private static BossPoses.Pose pose(Mob boss) {
        return BossPoses.pose(boss, Keywords.SILK_TYRANT);
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        mob.hurt(helper.getLevel().damageSources().generic(), 100000);
    }

    private static void end(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static List<BlockPos> webs(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(0, 1, 0, 7, 4, 7)
                .filter(pos ->
                        helper.getLevel().getBlockState(helper.absolutePos(pos)).is(Blocks.COBWEB))
                .map(BlockPos::immutable)
                .toList();
    }
}
