package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Hexmother's moves and curse. Each test has its own height, far from the others. */
public final class HexmotherGameTest implements FabricGameTest {
    // Netherite tier: the damage from the config doubled.
    private static final float TIER = 2;
    private static final float HEALTH = 500;
    private static final Logger LOGGER = LoggerFactory.getLogger("hexmother-test");
    // How long one curse mark lasts.
    private static final int MARK_TICKS = 160;

    /** A witch and the cow she is after, on their own floor. */
    private record Duel(Mob witch, Mob cow) {
        void end(GameTestHelper helper, int height) {
            witch.discard();
            cow.discard();
            floor(helper, height, Blocks.AIR);
            helper.succeed();
        }

        float taken() {
            return HEALTH - cow.getHealth();
        }
    }

    /**
     * @param away how far south of the witch the cow stands
     */
    private static Duel duel(GameTestHelper helper, int height, double away, String... moves) {
        floor(helper, height, Blocks.STONE);
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + height, witch.getZ() - 3);
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER, moves);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.above(height));
        cow.setPos(witch.getX(), witch.getY(), witch.getZ() + away);
        cow.setPersistenceRequired();
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        cow.setHealth(HEALTH);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        witch.setTarget(cow);
        return new Duel(witch, cow);
    }

    private static void floor(GameTestHelper helper, int height, Block block) {
        // The floor is larger than the test's structure, and only that is sure to be ticking.
        // Without this the tests depend on where the chunk borders happen to fall.
        for (int x = -8; x <= 24; x += 8) {
            for (int z = -8; z <= 32; z += 8) {
                BlockPos pos = helper.absolutePos(new BlockPos(x, 0, z));
                helper.getLevel().setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            }
        }
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 16; z++) {
                helper.setBlock(new BlockPos(x, height + 1, z), block);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void potionBoltThrowsARealPotionThatHurtsAndCurses(GameTestHelper helper) {
        Duel duel = duel(helper, 200, 8, "potion_bolt");
        helper.runAtTickTime(
                15,
                () -> {
                    same(helper, 0, potions(helper, duel.witch).size(), "not before the strike");
                    BossPoses.Pose pose = BossPoses.pose(duel.witch, Keywords.HEXMOTHER);
                    same(helper, "potion_bolt", pose.move(), "animation");
                });
        helper.runAtTickTime(
                24,
                () -> {
                    same(helper, 1, potions(helper, duel.witch).size(), "a potion in the air");
                    near(helper, 0, duel.taken(), "nothing before it lands");
                    helper.assertFalse(duel.cow.hasEffect(MobEffects.UNLUCK), "no mark yet");
                });
        helper.runAtTickTime(
                45,
                () -> {
                    helper.assertTrue(duel.taken() >= 7 * TIER, "splashed: " + duel.taken());
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.POISON), "poisoned");
                    marks(helper, duel.cow, 1);
                    duel.end(helper, 200);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void potionBoltCanBeSidestepped(GameTestHelper helper) {
        Duel duel = duel(helper, 208, 8, "potion_bolt");
        // Out of the marked spot once it has stopped following.
        helper.runAtTickTime(16, () -> move(duel.cow, 4, 0));
        helper.runAtTickTime(
                50,
                () -> {
                    near(helper, 0, duel.taken(), "dodged");
                    duel.end(helper, 208);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void tripleHexCursesAfterItsWarning(GameTestHelper helper) {
        Duel duel = duel(helper, 216, 8, "triple_hex");
        helper.runAtTickTime(
                35,
                () -> {
                    near(helper, 0, duel.taken(), "no damage during the warning");
                    helper.assertFalse(duel.cow.hasEffect(MobEffects.WEAKNESS), "not yet cursed");
                });
        helper.runAtTickTime(
                48,
                () -> {
                    near(helper, 8 * TIER, duel.taken(), "the hex");
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.WEAKNESS), "Weakness");
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Slowness");
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.POISON), "Poison");
                    marks(helper, duel.cow, 1);
                    duel.end(helper, 216);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void tripleHexCanBeLeft(GameTestHelper helper) {
        Duel duel = duel(helper, 224, 8, "triple_hex");
        helper.runAtTickTime(20, () -> move(duel.cow, 0, 6));
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, 0, duel.taken(), "walked out of it");
                    helper.assertFalse(duel.cow.hasEffect(MobEffects.WEAKNESS), "not cursed");
                    duel.end(helper, 224);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void curseMarksMakeHerHitsWorse(GameTestHelper helper) {
        Duel duel = duel(helper, 232, 8, "triple_hex");
        mark(duel.cow, 5);
        helper.runAtTickTime(
                48,
                () -> {
                    // Five marks, each 0.15 more.
                    near(helper, 8 * TIER * 1.75, duel.taken(), "cursed hex");
                    marks(helper, duel.cow, 5);
                    duel.end(helper, 232);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void sheHealsWhileTheCursedAreNear(GameTestHelper helper) {
        Duel duel = duel(helper, 240, 8);
        duel.witch.setHealth(duel.witch.getMaxHealth() * 0.5F);
        float start = duel.witch.getHealth();
        float[] after = new float[1];
        helper.runAtTickTime(
                30,
                () -> {
                    near(helper, start, duel.witch.getHealth(), "nothing without marks");
                    mark(duel.cow, 5);
                });
        helper.runAtTickTime(
                70,
                () -> {
                    // Two seconds, five marks, 0.4 each a second.
                    near(helper, start + 4, duel.witch.getHealth(), "fed by the curse");
                    after[0] = duel.witch.getHealth();
                    duel.cow.setNoGravity(true);
                    move(duel.cow, 0, 25);
                });
        helper.runAtTickTime(
                95,
                () -> {
                    near(helper, after[0], duel.witch.getHealth(), "not from far away");
                    duel.end(helper, 240);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "hexmother_milk")
    public void milkWashesTheCurseOff(GameTestHelper helper) {
        floor(helper, 40, Blocks.STONE);
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + 40, witch.getZ() - 3);
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER, "triple_hex");
        ServerPlayer player = player(helper, witch.position().add(0, 0, 8));
        helper.runAtTickTime(
                65,
                () -> {
                    witch.setTarget(player);
                    helper.assertTrue(Behaviors.startMove(witch, "triple_hex"), "hex");
                    witch.setTarget(player);
                });
        helper.runAtTickTime(
                110,
                () -> {
                    marks(helper, player, 1);
                    ItemStack milk = new ItemStack(Items.MILK_BUCKET);
                    milk.finishUsingItem(helper.getLevel(), player);
                    helper.assertFalse(player.hasEffect(MobEffects.UNLUCK), "washed off");
                    remove(helper, player);
                    witch.discard();
                    floor(helper, 40, Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "hexmother_players")
    public void enragedTripleHexCatchesThoseBesideTheFirstCircle(GameTestHelper helper) {
        floor(helper, 40, Blocks.STONE);
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + 40, witch.getZ() - 3);
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER, "triple_hex");
        witch.setHealth(witch.getMaxHealth() * 0.3F);
        Vec3 spot = witch.position().add(0, 0, 8);
        ServerPlayer target = player(helper, spot);
        ServerPlayer left = player(helper, spot.add(-6.4, 0, 0));
        ServerPlayer right = player(helper, spot.add(6.4, 0, 0));
        ServerPlayer outside = player(helper, spot.add(0, 0, 6));
        // A new player can't be hurt for 60 ticks.
        helper.runAtTickTime(65, () -> witch.setTarget(target));
        helper.runAtTickTime(
                120,
                () -> {
                    helper.assertTrue(target.hasEffect(MobEffects.WEAKNESS), "first circle");
                    helper.assertTrue(
                            left.hasEffect(MobEffects.WEAKNESS)
                                    != right.hasEffect(MobEffects.WEAKNESS),
                            "a second circle on one side");
                    helper.assertFalse(outside.hasEffect(MobEffects.WEAKNESS), "outside both");
                    remove(helper, target, left, right, outside);
                    witch.discard();
                    floor(helper, 40, Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void smokeStepGetsAwayAndLeavesAChokingCloud(GameTestHelper helper) {
        Duel duel = duel(helper, 248, 2, "smoke_step");
        // Further south, so that there is floor to retreat over.
        move(duel.witch, 0, 9);
        move(duel.cow, 0, 9);
        Vec3 start = duel.witch.position();
        helper.runAtTickTime(
                8, () -> same(helper, start, duel.witch.position(), "not before the strike"));
        helper.runAtTickTime(
                14,
                () -> {
                    helper.assertTrue(
                            duel.witch.distanceTo(duel.cow) > 7,
                            "got away: " + duel.witch.distanceTo(duel.cow));
                    // Into the smoke she left.
                    duel.cow.setPos(start);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(duel.taken() > 0, "the smoke stings");
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.BLINDNESS), "blinds");
                    marks(helper, duel.cow, 1);
                    duel.end(helper, 248);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void smokeStepStaysWithoutASafeSpot(GameTestHelper helper) {
        // One block, so there is nowhere to go.
        helper.setBlock(POS.above(255), Blocks.STONE);
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + 254, witch.getZ());
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER, "smoke_step");
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.above(256).south(2));
        cow.setNoGravity(true);
        Vec3 start = witch.position();
        witch.setTarget(cow);
        helper.runAtTickTime(
                30,
                () -> {
                    same(helper, start, witch.position(), "stays");
                    helper.assertFalse(Behaviors.isAttacking(witch), "does not even try");
                    witch.discard();
                    cow.discard();
                    helper.setBlock(POS.above(255), Blocks.AIR);
                    helper.succeed();
                });
    }

    /** Stepping aside doesn't help against the tether, and it feeds her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lanternTetherHoldsAndDrains(GameTestHelper helper) {
        Duel duel = duel(helper, 264, 8, "lantern_ray");
        duel.witch.setHealth(duel.witch.getMaxHealth() * 0.4F);
        float health = duel.witch.getHealth();
        helper.runAtTickTime(
                25,
                () -> {
                    near(helper, 0, duel.taken(), "no damage during the warning");
                    near(helper, health, duel.witch.getHealth(), "not fed yet");
                });
        helper.runAtTickTime(45, () -> move(duel.cow, 4, 0));
        helper.runAtTickTime(
                150,
                () -> {
                    // Four drains, each worse than the one before by a mark.
                    near(helper, 4 * TIER * (1 + 1.15 + 1.3 + 1.45), duel.taken(), "drained");
                    marks(helper, duel.cow, 4);
                    float fed = Math.min(duel.witch.getMaxHealth(), health + duel.taken() / 2);
                    helper.assertTrue(
                            duel.witch.getHealth() >= fed - 0.01F,
                            "half of it heals her: " + duel.witch.getHealth() + " of " + fed);
                    duel.end(helper, 264);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lanternTetherBreaksOutOfReach(GameTestHelper helper) {
        Duel duel = duel(helper, 272, 8, "lantern_ray");
        duel.cow.setNoGravity(true);
        float[] taken = new float[1];
        helper.runAtTickTime(
                45,
                () -> {
                    taken[0] = duel.taken();
                    helper.assertTrue(taken[0] > 0, "latched on");
                    move(duel.cow, 0, 9);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    // Back in reach, but the tether stays broken.
                    move(duel.cow, 0, -9);
                    helper.assertFalse(Behaviors.isAttacking(duel.witch), "over early");
                });
        helper.runAtTickTime(
                90,
                () -> {
                    near(helper, taken[0], duel.taken(), "broken for good");
                    duel.end(helper, 272);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lanternTetherBreaksBehindAWall(GameTestHelper helper) {
        Duel duel = duel(helper, 280, 8, "lantern_ray");
        float[] taken = new float[1];
        helper.runAtTickTime(
                45,
                () -> {
                    taken[0] = duel.taken();
                    helper.assertTrue(taken[0] > 0, "latched on");
                    wall(helper, 280, Blocks.STONE);
                });
        helper.runAtTickTime(60, () -> wall(helper, 280, Blocks.AIR));
        helper.runAtTickTime(
                90,
                () -> {
                    near(helper, taken[0], duel.taken(), "broken by the wall");
                    duel.end(helper, 280);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void crowsDiveOneAfterAnotherAndStealGoodEffects(GameTestHelper helper) {
        Duel duel = duel(helper, 288, 8, "crow_swarm");
        duel.cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2000));
        duel.cow.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000));
        duel.cow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 2000));
        List<Long> hits = hits(helper, duel);
        boolean[] first = new boolean[1];
        helper.onEachTick(() -> {
            if (hits.size() == 1 && !first[0]) {
                first[0] = true;
                same(helper, 1L, good(duel.cow), "one good effect torn away");
            }
        });
        helper.runAtTickTime(20, () -> near(helper, 0, duel.taken(), "no damage yet"));
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 5, hits.size(), "crows at " + hits);
                    near(helper, 4 * TIER * 6.5, duel.taken(), "five crows, each worse");
                    same(helper, 0L, good(duel.cow), "all good effects gone");
                    helper.assertTrue(duel.cow.hasEffect(MobEffects.WEAKNESS), "bad ones stay");
                    marks(helper, duel.cow, 5);
                    duel.end(helper, 288);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void crowsMissThoseWhoKeepMoving(GameTestHelper helper) {
        Duel duel = duel(helper, 296, 8, "crow_swarm");
        duel.cow.setNoGravity(true);
        helper.onEachTick(() -> {
            if (helper.getTick() > 20 && helper.getTick() < 120) {
                duel.cow.setPos(duel.cow.position().add(0, 0.25, 0));
            }
        });
        helper.runAtTickTime(
                120,
                () -> {
                    near(helper, 0, duel.taken(), "never where they dive");
                    duel.end(helper, 296);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enragedSendsMoreCrows(GameTestHelper helper) {
        Duel duel = duel(helper, 304, 8, "crow_swarm");
        duel.witch.setTarget(null);
        duel.witch.setHealth(duel.witch.getMaxHealth() * 0.3F);
        List<Long> hits = hits(helper, duel);
        helper.runAtTickTime(5, () -> duel.witch.setTarget(duel.cow));
        helper.runAtTickTime(
                190,
                () -> {
                    same(helper, 7, hits.size(), "crows at " + hits);
                    marks(helper, duel.cow, 5);
                    duel.end(helper, 304);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void crowsBreakOnAWall(GameTestHelper helper) {
        Duel duel = duel(helper, 312, 8, "crow_swarm");
        helper.runAtTickTime(24, () -> wall(helper, 312, Blocks.STONE));
        helper.runAtTickTime(
                140,
                () -> {
                    near(helper, 0, duel.taken(), "behind the wall");
                    wall(helper, 312, Blocks.AIR);
                    duel.end(helper, 312);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void hexmotherThatDiesLeavesNothingBehind(GameTestHelper helper) {
        // During a warning, with crows aloft, and with the tether on.
        Duel hex = duel(helper, 320, 8, "triple_hex");
        Duel crows = duel(helper, 328, 8, "crow_swarm");
        Duel tether = duel(helper, 336, 8, "lantern_ray");
        float[] taken = new float[1];
        helper.runAtTickTime(20, hex.witch::kill);
        helper.runAtTickTime(26, crows.witch::kill);
        helper.runAtTickTime(
                40,
                () -> {
                    taken[0] = tether.taken();
                    tether.witch.kill();
                });
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, 0, hex.taken(), "cancelled hex");
                    near(helper, 0, crows.taken(), "crows gone with her");
                    near(helper, taken[0], tether.taken(), "tether gone with her");
                    helper.assertFalse(Behaviors.isAttacking(tether.witch), "move over");
                    hex.cow.discard();
                    floor(helper, 320, Blocks.AIR);
                    tether.cow.discard();
                    floor(helper, 336, Blocks.AIR);
                    crows.end(helper, 328);
                });
    }

    /** No single move may come close to killing a well armored player, even fully cursed. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "hexmother_armor")
    public void hexmotherMovesAreSurvivableInNetherite(GameTestHelper helper) {
        floor(helper, 40, Blocks.STONE);
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHER_STAR, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + 40, witch.getZ() - 3);
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER);
        ServerPlayer player = player(helper, witch.position().add(0, 0, 8));
        armor(helper, player);
        String[] moves = {"potion_bolt", "triple_hex", "lantern_ray", "crow_swarm"};
        // A new player can't be hurt for 60 ticks.
        for (int i = 0; i < moves.length; i++) {
            String move = moves[i];
            helper.runAtTickTime(
                    65 + i * 140L,
                    () -> {
                        player.removeAllEffects();
                        player.setHealth(player.getMaxHealth());
                        mark(player, 5);
                        witch.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(witch, move), "start " + move);
                        // The move keeps its victim. Without a target she starts no others.
                        witch.setTarget(null);
                    });
            helper.runAtTickTime(
                    65 + i * 140L + 135,
                    () -> {
                        float lost = player.getMaxHealth() - player.getHealth();
                        LOGGER.info("{} did {} through Protection IV netherite", move, lost);
                        helper.assertTrue(lost > 0, move + " did nothing");
                        helper.assertTrue(player.isAlive() && lost < 15, move + " did " + lost);
                    });
        }
        helper.runAtTickTime(
                640,
                () -> {
                    remove(helper, player);
                    witch.discard();
                    floor(helper, 40, Blocks.AIR);
                    helper.succeed();
                });
    }

    private static void mark(LivingEntity victim, int marks) {
        victim.addEffect(new MobEffectInstance(MobEffects.UNLUCK, marks * MARK_TICKS));
    }

    /** The marks are the time left of the curse. */
    private static void marks(GameTestHelper helper, LivingEntity victim, int marks) {
        MobEffectInstance curse = victim.getEffect(MobEffects.UNLUCK);
        int ticks = curse == null ? 0 : curse.getDuration();
        int shown = (ticks + MARK_TICKS - 1) / MARK_TICKS;
        // Players in these tests are ticked, and so are the cows.
        same(helper, marks, shown, "curse marks, " + ticks + " ticks left,");
    }

    private static long good(LivingEntity victim) {
        List<Holder<MobEffect>> good =
                List.of(MobEffects.MOVEMENT_SPEED, MobEffects.FIRE_RESISTANCE);
        return good.stream().filter(victim::hasEffect).count();
    }

    private static void move(Mob mob, double x, double z) {
        mob.setPos(mob.getX() + x, mob.getY(), mob.getZ() + z);
    }

    /** A wall across the floor, between the witch and a cow eight blocks south of her. */
    private static void wall(GameTestHelper helper, int height, Block block) {
        for (int x = 0; x < 9; x++) {
            for (int y = 2; y < 7; y++) {
                helper.setBlock(new BlockPos(x, height + y, 5), block);
            }
        }
    }

    /** The ticks at which the cow lost health. */
    private static List<Long> hits(GameTestHelper helper, Duel duel) {
        List<Long> hits = new ArrayList<>();
        float[] health = {duel.cow.getHealth()};
        helper.onEachTick(() -> {
            if (duel.cow.getHealth() < health[0]) {
                hits.add(helper.getTick());
            }
            health[0] = duel.cow.getHealth();
        });
        return hits;
    }

    private static List<ThrownPotion> potions(GameTestHelper helper, Mob witch) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        ThrownPotion.class,
                        new AABB(witch.position(), witch.position()).inflate(12),
                        potion -> potion.getOwner() == witch);
    }

    /** A survival player that area attacks can find. */
    private static ServerPlayer player(GameTestHelper helper, Vec3 pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "hex-test"), false);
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
        player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** Full netherite with Protection IV. */
    private static void armor(GameTestHelper helper, ServerPlayer player) {
        Holder<Enchantment> protection =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        Vec3 pos = player.position();
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, 0, 0);
        same(helper, 20, player.getArmorValue(), "armor");
    }

    private static void wear(
            ServerPlayer player, EquipmentSlot slot, Item item, Holder<Enchantment> protection) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(protection, 4);
        player.setItemSlot(slot, stack);
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }
}
