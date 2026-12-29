package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Attacks that carry the player, and what full combos earn, with the colossus that only files add.
 * Players stand at z 1.5 and look south.
 */
public final class StepGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);

    // With the attack speed that these players have, every attack is over by then and hits in its
    // second tick.
    private static final int EVERY = 8;
    private static final int HIT = 2;
    private static final int MISS = -1;

    // How many light attacks the colossus' combo has.
    private static final int FULL = 5;

    private static final Map<Entity, List<Float>> HITS = new HashMap<>();

    static {
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (HITS.containsKey(target)) {
                HITS.get(target).add(damage);
            }
        });
    }

    private static ServerPlayer player(GameTestHelper helper, Item main, Item off) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "step-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        move(helper, player, PLAYER);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(main));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(off));
        player.setOnGround(true);
        return player;
    }

    /** One who fights fast, so that a test is soon over. */
    private static ServerPlayer colossus(GameTestHelper helper) {
        ServerPlayer player = player(helper, Items.DIAMOND_SHOVEL, Items.AIR);
        // The shovel takes 3 away.
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(7);
        return player;
    }

    private static void move(GameTestHelper helper, ServerPlayer player, Vec3 to) {
        Vec3 spot = helper.absoluteVec(to);
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.setHealth(1000);
        HITS.put(mob, new ArrayList<>());
        return mob;
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static boolean hits(ServerPlayer player, int number, Entity... targets) {
        List<Integer> ids = new ArrayList<>();
        for (Entity target : targets) {
            ids.add(target.getId());
        }
        return Swings.hits(player, number, ids);
    }

    /**
     * Swings one after another, from tick 1 on.
     *
     * @param kinds light, heavy or a light one that misses
     * @param after given each swing's number, from 1
     * @return the tick when all are over
     */
    private static int fight(
            GameTestHelper helper,
            ServerPlayer player,
            int first,
            int[] kinds,
            IntConsumer after,
            Entity... targets) {
        for (int i = 0; i < kinds.length; i++) {
            int number = first + i;
            int kind = kinds[i];
            int start = 1 + (number - 1) * EVERY;
            helper.runAtTickTime(
                    start,
                    () ->
                            helper.assertTrue(
                                    Swings.attack(player, number, Math.max(kind, 0)),
                                    "Swing " + number + " refused"));
            helper.runAtTickTime(
                    start + HIT,
                    () -> {
                        Entity[] hit = kind == MISS ? new Entity[0] : targets;
                        helper.assertTrue(hits(player, number, hit), "Hits " + number + " refused");
                    });
            helper.runAtTickTime(start + 5, () -> after.accept(number));
        }
        return 1 + (first - 1 + kinds.length) * EVERY;
    }

    private static void stacks(GameTestHelper helper, ServerPlayer player, int stacks) {
        int are = Swings.stacks(player);
        helper.assertTrue(are == stacks, are + " stacks, not " + stacks);
    }

    /** Two enemies in each swing: the same for both, and no more stacks for it. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void fullCombosStackAndRunOutTogether(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        Mob other = mob(helper, EntityType.HUSK, new Vec3(4.5, 2, 3.5));
        double[] parts = {1.2, 1.2, 1.4, 1.5, 1.3};
        int over =
                fight(
                        helper,
                        player,
                        1,
                        new int[6 * FULL + 1],
                        number -> {
                            stacks(helper, player, Math.min(number / FULL, 5));
                            // A stack counts from the swing after it.
                            double factor = 1 + 0.04 * Math.min((number - 1) / FULL, 5);
                            double first = HITS.get(husk).getFirst() / parts[0];
                            double expected = first * parts[(number - 1) % FULL] * factor;
                            for (Mob mob : List.of(husk, other)) {
                                double did = HITS.get(mob).getLast();
                                helper.assertTrue(
                                        HITS.get(mob).size() == number
                                                && Math.abs(did - expected) < 0.01,
                                        "Hit " + number + " did " + did + ", not " + expected);
                            }
                        },
                        husk,
                        other);
        // The last stack came with the last hit, a little before.
        helper.runAtTickTime(over + 125, () -> stacks(helper, player, 5));
        helper.runAtTickTime(
                over + 141,
                () -> {
                    stacks(helper, player, 0);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aMissKeepsTheStacksButEarnsNone(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        int[] kinds = {0, 0, 0, 0, 0, 0, MISS, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0};
        int over =
                fight(
                        helper,
                        player,
                        1,
                        kinds,
                        number -> stacks(helper, player, number < 5 ? 0 : number < 15 ? 1 : 2),
                        husk);
        helper.runAtTickTime(over, () -> end(helper, player));
    }

    /** The heavy attack begins the combo anew, so what was before it doesn't count. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aComboWithAHeavyAttackInItIsNotFull(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        int[] kinds = {0, 0, 1, 0, 0, 0, 0, 0};
        int over =
                fight(
                        helper,
                        player,
                        1,
                        kinds,
                        number -> stacks(helper, player, number < 8 ? 0 : 1),
                        husk);
        helper.runAtTickTime(over, () -> end(helper, player));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void harmlessAnimalsEarnNothing(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob cow = mob(helper, EntityType.COW, NEAR);
        int over =
                fight(
                        helper,
                        player,
                        1,
                        new int[FULL],
                        number -> {
                            helper.assertTrue(HITS.get(cow).size() == number, "Not hit");
                            stacks(helper, player, 0);
                        },
                        cow);
        helper.runAtTickTime(over, () -> end(helper, player));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aPauseOrAnotherWeaponEndsTheCombo(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        IntConsumer none = number -> stacks(helper, player, 0);
        int over = fight(helper, player, 1, new int[2], none, husk);
        helper.runAtTickTime(over - 2, () -> player.getInventory().selected = 1);
        helper.runAtTickTime(over - 1, () -> player.getInventory().selected = 0);
        // With the first two, the third of these would make it full.
        over = fight(helper, player, 3, new int[4], none, husk);
        // Then nothing for longer than a combo waits.
        fight(helper, player, 13, new int[4], none, husk);
        over = fight(helper, player, 17, new int[1], number -> stacks(helper, player, 1), husk);
        int last = over;
        helper.runAtTickTime(
                last,
                () -> {
                    // They wait in the bag with the weapon.
                    player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
                    player.getInventory().selected = 1;
                    stacks(helper, player, 0);
                    player.getInventory().selected = 0;
                    stacks(helper, player, 1);
                    player.setHealth(0);
                });
        helper.runAtTickTime(
                last + 2,
                () -> {
                    player.setHealth(20);
                    stacks(helper, player, 0);
                    end(helper, player);
                });
    }

    /** Both weapons' blows get stronger, each once, and the pair's own rule stays as it is. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aPairEarnsStacksForBothHands(GameTestHelper helper) {
        ServerPlayer player = player(helper, Items.WOODEN_SWORD, Items.IRON_SWORD);
        player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(5.1);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        List<Float> did = HITS.get(husk);
        int[] kinds = new int[12];
        int over =
                fight(
                        helper,
                        player,
                        1,
                        kinds,
                        number -> {
                            stacks(helper, player, Math.min(number / 3, 3));
                            // Main, off and both: four hits in each combo.
                            int hits = number / 3 * 4 + number % 3;
                            helper.assertTrue(did.size() == hits, did + " after " + number);
                        },
                        husk);
        helper.runAtTickTime(
                over,
                () -> {
                    for (int i = 0; i < did.size(); i++) {
                        double expected = did.get(i % 4) * (1 + 0.1 * (i / 4));
                        helper.assertTrue(
                                Math.abs(did.get(i) - expected) < 0.01,
                                "Hit " + i + " did " + did.get(i) + ", not " + expected);
                    }
                    end(helper, player);
                });
    }

    /** One swing with this key, and its hits from where the player is by then. */
    private static void step(
            GameTestHelper helper, int before, Steering held, Vec3 to, boolean taken) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        int start = fight(helper, player, 1, new int[before], number -> {}, husk);
        int number = before + 1;
        helper.runAtTickTime(
                start,
                () -> helper.assertTrue(Swings.attack(player, number, 0, held), "Swing refused"));
        helper.runAtTickTime(
                start + HIT,
                () -> {
                    move(helper, player, to);
                    helper.assertTrue(
                            hits(player, number, husk) == taken,
                            taken ? "Hits refused" : "Hits from too far away");
                    helper.assertTrue(
                            player.position().distanceTo(helper.absoluteVec(to)) < 0.01
                                    || Math.abs(player.getX()) > 1.0E6,
                            "The player was put back");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitsFromTheStepsEndCount(GameTestHelper helper) {
        step(helper, 4, Steering.of(0, -1), PLAYER.add(-2, 0, 0), true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDashBackCounts(GameTestHelper helper) {
        step(helper, 4, Steering.of(-1, 0), PLAYER.add(0, 0, -2), true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepTheWrongWayIsRefused(GameTestHelper helper) {
        step(helper, 4, Steering.of(0, -1), PLAYER.add(3.5, 0, 0), false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepTooFarIsRefused(GameTestHelper helper) {
        step(helper, 0, Steering.NONE, PLAYER.add(0, 0, 4.5), false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollCallsAStepOff(GameTestHelper helper) {
        // At its own speed, so that there is time before the hit.
        ServerPlayer player = player(helper, Items.DIAMOND_SHOVEL, Items.AIR);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        helper.runAtTickTime(
                1, () -> helper.assertTrue(Swings.attack(player, 1, 0), "Swing refused"));
        helper.runAtTickTime(
                3, () -> helper.assertTrue(Rolls.roll(player, 1, 0, 2), "Roll refused"));
        helper.runAtTickTime(
                8,
                () -> {
                    helper.assertTrue(!hits(player, 1, husk), "It hit all the same");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyStepsWhoIsCarried(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        helper.assertTrue(Steps.may(player), "Not on foot either");
        Entity boat = helper.spawn(EntityType.BOAT, new BlockPos(3, 2, 1));
        player.startRiding(boat, true);
        helper.assertTrue(!Steps.may(player), "While riding");
        player.stopRiding();
        player.startFallFlying();
        helper.assertTrue(!Steps.may(player), "While gliding");
        player.stopFallFlying();
        player.setSwimming(true);
        helper.assertTrue(!Steps.may(player), "While swimming");
        end(helper, player);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.06;
    }

    /** From a platform of one block above nothing, and down from it only as far as walking goes. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepStopsWhereTheGroundEnds(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        helper.setBlock(new BlockPos(3, 4, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 4, 2), Blocks.STONE_SLAB);
        move(helper, player, new Vec3(3.5, 5, 1.5));
        double lowest = player.getY() - player.maxUpStep();
        Vec3 aside = Steps.stayUp(player, new Vec3(1.5, 0, 0), lowest);
        // Half of the player may stand over the edge, as when sneaking.
        helper.assertTrue(near(aside.x, 0.8), "To the side: " + aside);
        Vec3 down = Steps.stayUp(player, new Vec3(0, 0, 1), lowest);
        helper.assertTrue(near(down.z, 1), "Down the half step: " + down);
        Vec3 beyond = Steps.stayUp(player, new Vec3(0, 0, 3), lowest);
        helper.assertTrue(near(beyond.z, 1.8), "Beyond it: " + beyond);
        // Who is in the air already isn't held there.
        move(helper, player, new Vec3(3.5, 7, 1.5));
        Vec3 falling = Steps.stayUp(player, new Vec3(1, 0, 0), lowest + 2);
        helper.assertTrue(near(falling.x, 1), "In the air: " + falling);
        end(helper, player);
    }

    /**
     * Lava that lies on the floor, in a hollow of the floor and a block deeper: none is entered.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepStopsBeforeLava(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        // A hollow, flush with the floor. A tick's movement never reaches across it.
        fill(helper, 2, Blocks.LAVA);
        move(helper, player, new Vec3(3.5, 3, 2.5));
        double lowest = player.getY() - player.maxUpStep();
        Vec3 hollow = Steps.stayUp(player, new Vec3(0, 0, 3), lowest);
        helper.assertTrue(near(hollow.z, 1.2), "Before the hollow: " + hollow);
        Vec3 beside = Steps.stayUp(player, new Vec3(1.5, 0, 0), lowest);
        helper.assertTrue(near(beside.x, 1.5), "Stone beside it is free: " + beside);
        // Lying on the floor itself.
        fill(helper, 2, Blocks.STONE);
        fill(helper, 3, Blocks.LAVA);
        Vec3 lying = Steps.stayUp(player, new Vec3(0, 0, 3), lowest);
        helper.assertTrue(near(lying.z, 1.2), "Before lava on the floor: " + lying);
        // Water is waded through as before.
        fill(helper, 3, Blocks.WATER);
        Vec3 water = Steps.stayUp(player, new Vec3(0, 0, 3), lowest);
        helper.assertTrue(near(water.z, 3), "Through water: " + water);
        // Who stands in lava already gets out of it.
        fill(helper, 3, Blocks.LAVA);
        helper.setBlock(new BlockPos(3, 3, 2), Blocks.LAVA);
        Vec3 out = Steps.stayUp(player, new Vec3(1.5, 0, 0), lowest);
        helper.assertTrue(near(out.x, 1.5), "Out of lava: " + out);
        helper.setBlock(new BlockPos(3, 3, 2), Blocks.AIR);
        fill(helper, 3, Blocks.AIR);
        end(helper, player);
    }

    private static void fill(
            GameTestHelper helper, int y, net.minecraft.world.level.block.Block block) {
        for (int z = 4; z <= 6; z++) {
            helper.setBlock(new BlockPos(3, y, z), block);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepStopsAtTheEnemy(GameTestHelper helper) {
        ServerPlayer player = colossus(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        // Two blocks between the middles, half a body each and a little room.
        Vec3 ahead = Steps.stopBeforeOthers(player, new Vec3(0, -0.1, 3));
        helper.assertTrue(near(ahead.z, 1.3) && ahead.y == -0.1, "Ahead: " + ahead);
        Vec3 past = Steps.stopBeforeOthers(player, new Vec3(2, 0, 0));
        helper.assertTrue(near(past.x, 2), "Past: " + past);
        move(helper, player, NEAR.add(0, 0, -0.5));
        Vec3 into = Steps.stopBeforeOthers(player, new Vec3(0, 0, 0.5));
        helper.assertTrue(near(into.z, 0), "Into: " + into);
        Vec3 away = Steps.stopBeforeOthers(player, new Vec3(0, 0, -0.5));
        helper.assertTrue(near(away.z, -0.5), "Away: " + away);
        husk.discard();
        Vec3 free = Steps.stopBeforeOthers(player, new Vec3(0, 0, 0.5));
        helper.assertTrue(near(free.z, 0.5), "Free: " + free);
        end(helper, player);
    }

    /** What is written in data reaches the engine, and what isn't there adds nothing. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theShippedKindsHaveNone(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (Item item : List.of(Items.DIAMOND_SWORD, Items.IRON_AXE, Items.GOLDEN_SHOVEL)) {
            var moveset = Movesets.of(registries, new ItemStack(item)).orElseThrow().moveset();
            helper.assertTrue(moveset.fullCombo().isEmpty(), item + " stacks");
            for (var attack : moveset.light()) {
                helper.assertTrue(
                        attack.step().isEmpty() && attack.choices().isEmpty(), item + " steps");
            }
        }
        var added = Movesets.of(registries, new ItemStack(Items.DIAMOND_SHOVEL)).orElseThrow();
        helper.assertTrue(added.moveset().fullCombo().isPresent(), "The colossus is missing");
        helper.succeed();
    }
}
