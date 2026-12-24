package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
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

    /** Her curses give back a tenth of her health in all, which is saved with her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void whatHerCursesGiveBackIsCapped(GameTestHelper helper) {
        Duel duel = duel(helper, 256, 8);
        duel.witch.setHealth(duel.witch.getMaxHealth() * 0.5F);
        float start = duel.witch.getHealth();
        // All but 0.6 of the cap is used up.
        float used = duel.witch.getMaxHealth() * 0.1F - 0.6F;
        CompoundTag saved = duel.witch.saveWithoutId(new CompoundTag());
        CompoundTag attached = saved.getCompound("fabric:attachments");
        attached.putFloat("slop_mob_affixes:hexmother_healed", used);
        saved.put("fabric:attachments", attached);
        duel.witch.load(saved);
        mark(duel.cow, 5);
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, start + 0.6, duel.witch.getHealth(), "no more than is left");
                    duel.end(helper, 256);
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
                    // Two seconds, five marks, 0.1 each a second.
                    near(helper, start + 1, duel.witch.getHealth(), "fed by the curse");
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

    /** The lantern dims with each special move, and when it is out every curse comes back. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "reckoning_fight")
    public void reckoningStartsByItselfOnceTheLanternIsOut(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 8, "crow_swarm");
        List<Float> glows = new ArrayList<>();
        glows.add(1F);
        long[] begun = {0};
        helper.onEachTick(() -> {
            BossPoses.Pose pose = BossPoses.pose(duel.witch, Keywords.HEXMOTHER);
            if (begun[0] > 0) {
                // Her crows are still diving, but they curse nobody now.
                if (helper.getTick() > begun[0]) {
                    helper.assertFalse(duel.cow.hasEffect(MobEffects.UNLUCK), "cursed again");
                }
                return;
            }
            if (Behaviors.isExposed(duel.witch)) {
                begun[0] = helper.getTick();
                same(helper, 6, glows.size(), "dimmed five times: " + glows);
                same(helper, 0F, pose.glow(), "dark");
                same(helper, "reckoning", pose.loop(), "loop");
                same(helper, BossBarColor.WHITE, Minibosses.barColor(duel.witch), "boss bar");
                return;
            }
            if (pose.glow() != glows.get(glows.size() - 1)) {
                helper.assertTrue(pose.glow() < glows.get(glows.size() - 1), "only dimmer");
                glows.add(pose.glow());
            }
            if (glows.size() < 6 && !Behaviors.isAttacking(duel.witch)) {
                Behaviors.startMove(duel.witch, "crow_swarm");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(begun[0] > 0 && helper.getTick() > begun[0] + 80, "not yet");
            floor(helper, 40, Blocks.AIR);
            duel.witch.discard();
            duel.cow.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "reckoning_players")
    public void reckoningAddsUpTheCursesOfAllWhoAreNear(GameTestHelper helper) {
        floor(helper, 40, Blocks.STONE);
        Mob witch = witch(helper, 40, 3);
        Vec3 at = witch.position();
        ServerPlayer first = player(helper, at.add(0, 0, 6));
        ServerPlayer second = player(helper, at.add(3, 0, 6));
        ServerPlayer milk = player(helper, at.add(-3, 0, 6));
        ServerPlayer far = player(helper, at.add(0, 0, 30));
        far.setNoGravity(true);
        mark(first, 3);
        mark(second, 4);
        mark(milk, 5);
        mark(far, 5);
        // Just in time for nothing to come back from this one.
        new ItemStack(Items.MILK_BUCKET).finishUsingItem(helper.getLevel(), milk);
        helper.assertTrue(Behaviors.startMove(witch, "vulnerable"), "the command starts it");
        helper.assertFalse(first.hasEffect(MobEffects.UNLUCK), "first cleansed");
        helper.assertFalse(second.hasEffect(MobEffects.UNLUCK), "second cleansed");
        helper.assertTrue(far.hasEffect(MobEffects.UNLUCK), "too far to be taken");
        near(helper, 1.25 + 7 * 0.15, opening(helper, witch), "seven curses");
        remove(helper, first, second, milk, far);
        witch.discard();
        floor(helper, 40, Blocks.AIR);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "reckoning_cap")
    public void reckoningOpeningHasACap(GameTestHelper helper) {
        floor(helper, 40, Blocks.STONE);
        Mob witch = witch(helper, 40, 3);
        ServerPlayer first = player(helper, witch.position().add(0, 0, 6));
        ServerPlayer second = player(helper, witch.position().add(3, 0, 6));
        mark(first, 5);
        mark(second, 5);
        Behaviors.startMove(witch, "vulnerable");
        near(helper, 2.5, opening(helper, witch), "ten curses");
        remove(helper, first, second);
        witch.discard();
        floor(helper, 40, Blocks.AIR);
        helper.succeed();
    }

    /** With nothing to take back it still happens, at its smallest, and nothing can heal her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "reckoning_healing")
    public void reckoningWithoutCursesAllowsNoHealing(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 8);
        duel.witch.setHealth(duel.witch.getMaxHealth() * 0.5F);
        float start = duel.witch.getHealth();
        Behaviors.startMove(duel.witch, "vulnerable");
        near(helper, 1.25, opening(helper, duel.witch), "no curses");
        helper.runAtTickTime(
                10,
                () -> {
                    // As another witch's curse would be.
                    mark(duel.cow, 5);
                    duel.witch.heal(40);
                });
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, start, duel.witch.getHealth(), "not healed");
                    helper.assertTrue(Behaviors.isExposed(duel.witch), "still going");
                });
        helper.runAtTickTime(
                145,
                () -> {
                    helper.assertFalse(Behaviors.isExposed(duel.witch), "over after 7 s");
                    duel.end(helper, 40);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "reckoning_cloud")
    public void reckoningLosesACurseAndSpillsAPotionForEachStep(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 8);
        mark(duel.cow, 4);
        Behaviors.startMove(duel.witch, "vulnerable");
        near(helper, 1.85, opening(helper, duel.witch), "four curses");
        float step = duel.witch.getMaxHealth() * 0.05F;
        // All four are back and circle her.
        helper.runAtTickTime(
                4, () -> same(helper, 0, orbs(helper, duel.witch), "still on their way"));
        helper.runAtTickTime(
                33, () -> same(helper, 3, orbs(helper, duel.witch), "three left to circle her"));
        helper.runAtTickTime(
                5,
                () -> {
                    wound(helper, duel.witch, step * 0.5F);
                    near(helper, 1.85, opening(helper, duel.witch), "not yet a step");
                    // She drops it where she stands, so stand there.
                    duel.cow.setPos(duel.witch.position());
                    wound(helper, duel.witch, step * 0.6F);
                    near(helper, 1.7, opening(helper, duel.witch), "one knocked off");
                });
        helper.runAtTickTime(22, () -> near(helper, 0, duel.taken(), "a second to get out"));
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(duel.taken() > 0, "the potion bites");
                    helper.assertFalse(duel.cow.hasEffect(MobEffects.UNLUCK), "without a curse");
                    duel.cow.setPos(duel.cow.position().add(0, 0, 8));
                    // Two steps at once.
                    wound(helper, duel.witch, step * 2);
                    near(helper, 1.4, opening(helper, duel.witch), "two more");
                });
        helper.runAtTickTime(
                145,
                () -> {
                    same(helper, 0, orbs(helper, duel.witch), "gone with the state");
                    duel.end(helper, 40);
                });
    }

    /** Every two seconds, at most six blocks, away from whoever is near, and no smoke to choke. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "reckoning_steps")
    public void reckoningFleesWithSmokeStepsAndThenStandsToRelight(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 2);
        move(duel.witch, 0, 6);
        move(duel.cow, 0, 6);
        // It is put down past the floor's edge at times.
        duel.cow.setNoGravity(true);
        Behaviors.startMove(duel.witch, "vulnerable");
        Vec3[] last = {duel.witch.position()};
        List<Long> steps = new ArrayList<>();
        helper.onEachTick(() -> {
            Vec3 now = duel.witch.position();
            double moved = now.subtract(last[0]).horizontalDistance();
            if (moved > 1) {
                steps.add(helper.getTick());
                helper.assertTrue(moved <= 6.01, "too far: " + moved);
                double before = last[0].distanceTo(duel.cow.position());
                helper.assertTrue(now.distanceTo(duel.cow.position()) > before, "toward them");
                // Next to her again, on the other side, so that she has room to go back.
                duel.cow.setPos(now.add(0, 0, steps.size() % 2 == 1 ? 2 : -2));
            }
            last[0] = now;
        });
        helper.runAtTickTime(
                115,
                () -> {
                    same(helper, 3, steps.size(), "steps at " + steps);
                    same(helper, 40L, steps.get(1) - steps.get(0), "two seconds apart");
                    BossPoses.Pose pose = BossPoses.pose(duel.witch, Keywords.HEXMOTHER);
                    same(helper, "relight", pose.move(), "relighting");
                    helper.assertTrue(pose.glow() > 0 && pose.glow() < 1, "" + pose.glow());
                    helper.assertTrue(Behaviors.isImmobile(duel.witch), "stands");
                    near(helper, 0, duel.taken(), "no cloud, and no blow");
                });
        helper.runAtTickTime(
                145,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(duel.witch, Keywords.HEXMOTHER);
                    helper.assertFalse(Behaviors.isExposed(duel.witch), "relit");
                    same(helper, 1F, pose.glow(), "bright again");
                    same(helper, "", pose.loop(), "no loop");
                    same(helper, 3, steps.size(), "none while relighting");
                    duel.end(helper, 40);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "reckoning_breath")
    public void reckoningStandsForBreathAfterEachStep(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 2);
        move(duel.witch, 0, 6);
        move(duel.cow, 0, 6);
        // It is put down past the floor's edge.
        duel.cow.setNoGravity(true);
        duel.witch.setNoAi(false);
        Behaviors.startMove(duel.witch, "vulnerable");
        Vec3[] last = {duel.witch.position()};
        long[] stepped = {0};
        helper.onEachTick(() -> {
            Vec3 now = duel.witch.position();
            double moved = now.subtract(last[0]).horizontalDistance();
            long since = helper.getTick() - stepped[0];
            if (stepped[0] == 0 && moved > 1) {
                stepped[0] = helper.getTick();
                // On her other side, so that there is room to run on.
                duel.cow.setPos(now.add(0, 0, -2));
            } else if (stepped[0] > 0 && since < 16) {
                near(helper, 0, moved, "moved " + since + " ticks after the step");
                helper.assertTrue(Behaviors.isImmobile(duel.witch), "stands");
            }
            last[0] = now;
        });
        // Her first step comes a second in, and she pants for 16 ticks.
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(stepped[0] > 0, "stepped");
                    last[0] = duel.witch.position();
                });
        Vec3[] stood = new Vec3[1];
        helper.runAtTickTime(36, () -> stood[0] = duel.witch.position());
        helper.runAtTickTime(
                55,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(duel.witch), "free again");
                    helper.assertTrue(duel.witch.position().distanceTo(stood[0]) > 0.5, "runs on");
                    duel.end(helper, 40);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "reckoning_walls")
    public void reckoningStepsNeitherOffCliffsNorIntoWalls(GameTestHelper helper) {
        // A ledge of 3 by 3 with nothing around it, and a room of the same size on a wide floor.
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 40, z), Blocks.STONE);
            }
        }
        floor(helper, 60, Blocks.STONE);
        for (int y = 62; y <= 66; y++) {
            for (int x = 2; x <= 6; x++) {
                for (int z = 2; z <= 6; z++) {
                    if (x == 2 || x == 6 || z == 2 || z == 6) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
        }
        List<Mob> mobs = new ArrayList<>();
        List<Vec3> starts = new ArrayList<>();
        for (int height : new int[] {39, 60}) {
            Mob witch = witch(helper, height, 0);
            Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.above(height).south());
            cow.setNoGravity(true);
            witch.setTarget(cow);
            Behaviors.startMove(witch, "vulnerable");
            mobs.add(witch);
            mobs.add(cow);
            starts.add(witch.position());
        }
        helper.runAtTickTime(
                135,
                () -> {
                    same(helper, starts.get(0), mobs.get(0).position(), "stays on the ledge");
                    same(helper, starts.get(1), mobs.get(2).position(), "stays in the room");
                    mobs.forEach(Mob::discard);
                    for (int x = 0; x < 9; x++) {
                        for (int z = 0; z < 9; z++) {
                            for (int y : new int[] {40, 61, 62, 63, 64, 65, 66}) {
                                helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                            }
                        }
                    }
                    floor(helper, 60, Blocks.AIR);
                    helper.succeed();
                });
    }

    /** Her own goals stay silent: she runs, and throws nothing. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "reckoning_runs")
    public void reckoningRunsAndDoesNotFightBack(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 2);
        move(duel.witch, 0, 6);
        move(duel.cow, 0, 6);
        duel.witch.setNoAi(false);
        Behaviors.startMove(duel.witch, "vulnerable");
        double start = duel.witch.distanceTo(duel.cow);
        helper.onEachTick(() -> {
            same(helper, 0, potions(helper, duel.witch).size(), "no potions");
            helper.assertFalse(Behaviors.isAttacking(duel.witch), "no moves");
        });
        // Before her first smoke step.
        helper.runAtTickTime(
                18,
                () -> {
                    double now = duel.witch.distanceTo(duel.cow);
                    helper.assertTrue(now > start + 1, "ran from " + start + " to " + now);
                });
        helper.runAtTickTime(80, () -> duel.end(helper, 40));
    }

    /** Whoever reckons first takes the curses, and the other keeps laying new ones. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "reckoning_two")
    public void reckoningOfTwoWitchesSharesNothingTwice(GameTestHelper helper) {
        Duel duel = duel(helper, 40, 8);
        Mob other = witch(helper, 40, 1);
        move(other, 3, 0);
        mark(duel.cow, 4);
        other.setTarget(duel.cow);
        Behaviors.startMove(duel.witch, "vulnerable");
        Behaviors.startMove(other, "vulnerable");
        near(helper, 1.85, opening(helper, duel.witch), "the first takes them");
        near(helper, 1.25, opening(helper, other), "nothing left for the second");
        helper.runAtTickTime(
                10,
                () -> {
                    mark(duel.cow, 3);
                    near(helper, 1.85, opening(helper, duel.witch), "taken only at the start");
                    duel.witch.kill();
                });
        helper.runAtTickTime(
                20,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(duel.witch, Keywords.HEXMOTHER);
                    same(helper, "", pose.loop(), "nothing left on the dead one");
                    same(helper, 1F, pose.glow(), "nor dark");
                    helper.assertTrue(Behaviors.isExposed(other), "the other goes on");
                    other.discard();
                    duel.end(helper, 40);
                });
    }

    private static Mob witch(GameTestHelper helper, int height, int north) {
        Mob witch = spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER);
        witch.setPos(witch.getX(), witch.getY() + height, witch.getZ() - north);
        TestMobs.onlyMoves(witch, Keywords.HEXMOTHER);
        return witch;
    }

    private static int orbs(GameTestHelper helper, Mob witch) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        Display.ItemDisplay.class,
                        new AABB(witch.position(), witch.position()).inflate(6))
                .size();
    }

    /** What a blow is multiplied by. */
    private static double opening(GameTestHelper helper, Mob witch) {
        return Behaviors.incomingDamageMultiplier(
                witch, helper.getLevel().damageSources().generic());
    }

    /** Takes this much health from her, whatever she is open for. */
    private static void wound(GameTestHelper helper, Mob witch, float health) {
        witch.invulnerableTime = 0;
        float damage = (float) (health / opening(helper, witch));
        witch.hurt(helper.getLevel().damageSources().generic(), damage);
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
