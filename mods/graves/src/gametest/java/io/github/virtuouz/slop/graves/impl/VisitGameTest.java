package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** When Sorrow comes by itself, and when it goes. */
public final class VisitGameTest implements FabricGameTest {
    private static final String ALONE = "graves_visits";

    // What the tests say is going on.
    private static final List<BossFights.Running> FIGHTS = new ArrayList<>();
    private static boolean moon;

    static {
        BossFights.from((level, fights) -> FIGHTS.forEach(fights));
        WorldEvents.offer((level, event, pos) -> moon && event.equals(WorldEvents.BLOOD_MOON));
    }

    /** Somebody who wakes here and has a saved grave of diamond gear. */
    private static ServerPlayer guest(Party party) {
        // Of the test before, as one that leaves takes its time.
        party.level
                .getEntitiesOfClass(Sorrow.class, party.helper.getBounds().inflate(60))
                .forEach(Entity::discard);
        ServerPlayer player = party.join(4, 4);
        BlockPos bed = BlockPos.containing(party.at(4.5, 2, 4.5));
        player.setRespawnPosition(party.level.dimension(), bed, 0, true, false);
        for (int i = 0; i < 5; i++) {
            player.getInventory().setItem(i, new ItemStack(SaveGameTest.DIAMOND[i]));
        }
        Party.die(player);
        ServerPlayer fresh = party.respawn(player);
        fresh.setPos(party.at(4.5, 2, 4.5));
        return fresh;
    }

    private static void seconds(Party party, int count) {
        for (int i = 0; i < count; i++) {
            Deals.look(party.level.getServer());
            Visits.look(party.level.getServer());
        }
    }

    private static void ticks(Sorrow sorrow, int count) {
        for (int i = 0; i < count; i++) {
            sorrow.tick();
        }
    }

    private static Sorrow came(Party party, ServerPlayer player) {
        seconds(party, 6);
        Sorrow sorrow = Visits.of(player);
        party.helper.assertTrue(sorrow != null, "It didn't come");
        return sorrow;
    }

    private static void stays(Party party, ServerPlayer player, String why) {
        seconds(party, 12);
        party.helper.assertTrue(Visits.of(player) == null, "It came " + why);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = ALONE)
    public void itComesOnceSomethingIsSaved(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = guest(party);
            stays(party, player, "for a grave that still stands");
            SaveGameTest.timeUp(party, player);
            Sorrow sorrow = came(party, player);
            double away = sorrow.position().distanceTo(player.position());
            helper.assertTrue(away >= 3 && away <= 24, "It stands " + away + " blocks away");
            helper.assertTrue(sorrow.position().y == player.getY(), "Not on the ground");

            // Again after a death, and on joining.
            sorrow.discard();
            Visits.forget();
            Party.die(player);
            player = party.respawn(player);
            player.setPos(party.at(4.5, 2, 4.5));
            came(party, player).discard();
            Visits.forget();
            Moves.save(player);
            var profile = player.getGameProfile();
            party.leave(player);
            player = party.join(profile);
            helper.assertTrue(Visits.isExpected(player), "Forgotten after joining");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = ALONE)
    public void itNeverComesIntoAFight(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = guest(party);
            SaveGameTest.timeUp(party, player);
            Zombie zombie = EntityType.ZOMBIE.create(party.level);
            zombie.setNoAi(true);
            zombie.setPos(party.at(7, 2, 7));
            party.level.addFreshEntity(zombie);
            zombie.setTarget(player);
            stays(party, player, "while a zombie was after them");
            zombie.setTarget(null);
            zombie.hurt(party.level.damageSources().playerAttack(player), 1);
            zombie.setTarget(null);
            stays(party, player, "right after a blow");
            zombie.discard();
            Party.with(
                    new GravesConfig(true, 30, false, 1, new MerchantRules(10, 0, 24, 2, 192)),
                    () -> {
                        FIGHTS.add(new BossFights.Running(player.position(), 30, List.of()));
                        stays(party, player, "to a boss");
                        FIGHTS.clear();
                        moon = true;
                        stays(party, player, "at the blood moon");
                        moon = false;
                        Sorrow sorrow = came(party, player);
                        // One that begins later drives it away, and it comes again.
                        moon = true;
                        seconds(party, 2);
                        helper.assertTrue(sorrow.isLeaving(), "It stays at the blood moon");
                        stays(party, player, "back at the blood moon");
                        moon = false;
                        helper.assertTrue(came(party, player) != sorrow, "The same one");
                    });
        } finally {
            FIGHTS.clear();
            moon = false;
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = ALONE)
    public void itNeedsFreeGroundAlsoBehindIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            BlockPos feet = BlockPos.containing(party.at(4.5, 2, 5.5));
            BlockPos before = feet.north(5);
            for (int x = -3; x <= 3; x++) {
                for (int z = -4; z <= 7; z++) {
                    party.level.setBlockAndUpdate(
                            feet.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                    for (int y = 0; y < 5; y++) {
                        party.level.setBlockAndUpdate(
                                feet.offset(x, y, z), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            Stand stand = Stand.at(party.level, feet, before, 3.9);
            helper.assertTrue(stand != null && stand.yaw() == 180, "Not on open ground: " + stand);
            BlockPos behind = feet.south(3);
            // Whatever way it turns, something is in it then.
            for (BlockPos wall : List.of(behind, feet.north(3), feet.east(3), feet.west(3))) {
                party.level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            }
            helper.assertTrue(
                    Stand.at(party.level, feet, before, 3.9) == null, "Out of a wall behind it");
            party.level.setBlockAndUpdate(behind, Blocks.AIR.defaultBlockState());
            helper.assertTrue(
                    Stand.at(party.level, feet, before, 3.9) != null, "Not on the only free way");
            party.level.setBlockAndUpdate(behind.below(), Blocks.LAVA.defaultBlockState());
            helper.assertTrue(
                    Stand.at(party.level, feet, before, 3.9) == null, "Over a pool of lava");
            party.level.setBlockAndUpdate(behind.below(), Blocks.STONE.defaultBlockState());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = ALONE)
    public void twoWhoWakeTogetherShareOne(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer one = guest(party);
            ServerPlayer other = guest(party);
            SaveGameTest.timeUp(party, one);
            SaveGameTest.timeUp(party, other);
            Sorrow sorrow = came(party, one);
            helper.assertTrue(came(party, other) == sorrow, "Two of them");
            ticks(sorrow, 226);
            for (ServerPlayer player : List.of(one, other)) {
                player.setPos(sorrow.position().add(0, 0, 3));
                player.getInventory().setItem(9, new ItemStack(Items.EMERALD, 64));
                helper.assertFalse(sorrow.isLeaving(), "It left before the second one");
                Deals.buy(player, party.grave(player).id(), 24);
                seconds(party, 1);
            }
            helper.assertTrue(sorrow.isLeaving(), "It stays with nothing left to sell");
            helper.assertFalse(Visits.isExpected(one), "It would come again");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = ALONE)
    public void itWaitsForAWhileAndKeepsTheGrave(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            Party.with(
                    new GravesConfig(true, 30, false, 1, new MerchantRules(0.5, 0, 24, 2, 192)),
                    () -> {
                        ServerPlayer player = guest(party);
                        SaveGameTest.timeUp(party, player);
                        Sorrow gone = came(party, player);
                        seconds(party, 15);
                        // Its area was unloaded: the time doesn't run without it.
                        gone.discard();
                        Vec3 home = player.position();
                        player.setPos(home.add(500, 0, 0));
                        seconds(party, 100);
                        player.setPos(home);
                        Sorrow sorrow = came(party, player);
                        ticks(sorrow, 226);
                        player.setPos(sorrow.position().add(0, 0, 3));
                        Deals.use(sorrow, player);
                        seconds(party, 20);
                        helper.assertFalse(sorrow.isLeaving(), "It left a customer");
                        Deals.end(player);
                        seconds(party, 20);
                        helper.assertTrue(sorrow.isLeaving(), "It waits forever");
                        stays(party, player, "again without a reason");
                        helper.assertTrue(
                                party.grave(player).state() == GraveRecord.State.SAVED,
                                "The grave is gone");
                    });
        }
        helper.succeed();
    }
}
