package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The time of a grave and its end. */
public final class TimeGameTest implements FabricGameTest {
    private static final Set<UUID> SAVED = new HashSet<>();
    private static final Set<UUID> FAILING = new HashSet<>();
    private static final Map<UUID, List<GraveEvents.Ending>> ENDINGS = new HashMap<>();

    static {
        GraveEvents.TIME_UP.register((server, grave) -> {
            if (FAILING.contains(grave.owner())) {
                throw new IllegalStateException("A mod with a mistake, for a test");
            }
            return SAVED.contains(grave.owner());
        });
        GraveEvents.ENDED.register((server, grave, how) ->
                ENDINGS.computeIfAbsent(grave.id(), id -> new ArrayList<>()).add(how));
    }

    private static ServerPlayer dead(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
        player.getInventory().setItem(4, new ItemStack(Items.EMERALD, 10));
        Party.die(player);
        return party.respawn(player);
    }

    /** Time for this grave alone, without the look at it that comes once a second. */
    private static void ticks(Party party, GraveRecord grave, int count) {
        for (int i = 0; i < count; i++) {
            GraveRecord now = party.store().find(grave.id());
            if (now.state() == State.STANDING) {
                GraveKeeper.run(party.store(), now);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theClockStandsStillWhileTheOwnerIsAway(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            Clocks clocks = party.store().clocks();
            int before = clocks.left(grave);
            ticks(party, grave, 10);
            party.is(clocks.left(grave), before - 10, "Ticks left after ten");
            party.leave(player);
            ticks(party, grave, 10);
            party.is(clocks.left(grave), before - 10, "Ticks left after ten without them");
            var registries = party.level.registryAccess();
            Clocks again = Clocks.load(clocks.save(new CompoundTag(), registries), registries);
            party.is(again.left(grave), before - 10, "Ticks left after a restart");
        }
        helper.succeed();
    }

    // Alone, as the players of other tests would be near too.
    @GameTest(template = EMPTY_STRUCTURE, batch = "graves_near")
    public void itPopsOnceSomebodyIsNear(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            player.setPos(party.at(4, 2, 4).add(0, 200, 0));
            party.store().clocks().set(grave.id(), 1);
            ticks(party, grave, 1);
            helper.assertTrue(party.grave(player).state() == State.DUE, "Its time isn't up");
            helper.assertTrue(
                    party.level.isPositionEntityTicking(BlockPos.containing(grave.pos())),
                    "The area doesn't tick");
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds with nobody near");
            player.setPos(party.at(4, 2, 4));
            boolean before = party.level.noSave;
            party.level.noSave = true;
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.level.noSave = before;
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds after save-off");
            GraveKeeper.look(party.store(), party.level, grave.id());
            helper.assertFalse(party.store().bodies().isShown(grave.id()), "It can still be used");
            int now = party.level.getServer().getTickCount();
            GraveRecord due = party.grave(player);
            Popping.falls(party.store(), party.level, due, now + Popping.FALLS - 1);
            // The look that comes once a second may fall into this time.
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(party.lying(Items.DIAMOND), 0, "Diamonds before the flame has fallen");
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds still in it");
            Popping.falls(party.store(), party.level, due, now + Popping.FALLS);
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds on the ground");
            party.is(party.lying(Items.EMERALD), 10, "Emeralds on the ground");
            party.is(party.graves(player).size(), 0, "Graves");
            helper.assertTrue(
                    ENDINGS.get(grave.id()).equals(List.of(GraveEvents.Ending.POPPED)),
                    "Told " + ENDINGS.get(grave.id()));
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds after another look");
        }
        helper.succeed();
    }

    /** The Nether of the test server has no players and nothing loaded far out. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void inAnUnloadedAreaTheTimeRunsOnAndNothingDrops(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ServerLevel nether = party.level.getServer().getLevel(Level.NETHER);
            GraveRecord grave = party.grave(player);
            GraveRecord far =
                    new GraveRecord(
                            grave.id(),
                            grave.owner(),
                            grave.ownerName(),
                            grave.born(),
                            Level.NETHER,
                            new Vec3(50_000.5, 70, 50_000.5),
                            grave.cause(),
                            grave.diedAt(),
                            grave.whole(),
                            grave.state(),
                            grave.kept(),
                            grave.xp(),
                            grave.handovers(),
                            0,
                            false,
                            false);
            party.store().put(far);
            party.store().clocks().set(grave.id(), 5);
            ticks(party, grave, 60);
            GraveKeeper.look(party.store(), nether, grave.id());
            GraveRecord now = party.grave(player);
            helper.assertTrue(now.state() == State.DUE, "The time stood still");
            party.is(Party.in(now, Items.DIAMOND), 40, "Diamonds in the grave");
            helper.assertFalse(nether.hasChunk(3125, 3125), "It loaded the area");
            party.is(Party.on(player, Items.DIAMOND), 0, "Diamonds before");
            Graves.give(player, grave.id());
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds taken from there");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModCanSaveIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            SAVED.add(player.getUUID());
            party.store().clocks().set(grave.id(), 1);
            ticks(party, grave, 1);
            GraveKeeper.look(party.store(), party.level, grave.id());
            GraveStore.forget();
            Grave saved = Graves.get(party.level.getServer(), grave.id()).orElseThrow();
            helper.assertTrue(saved.state() == Grave.State.SAVED, "It is " + saved.state());
            party.is(saved.items().size(), 2, "Stacks in it");
            party.is(party.items().size(), 0, "Items in the world");
            helper.assertFalse(party.store().bodies().isShown(grave.id()), "It still stands");
            Graves.give(player, grave.id());
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds given back");
            helper.assertTrue(
                    ENDINGS.get(grave.id())
                            .equals(List.of(GraveEvents.Ending.SAVED, GraveEvents.Ending.EMPTIED)),
                    "Told " + ENDINGS.get(grave.id()));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFailingModDoesntStopIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            FAILING.add(player.getUUID());
            party.store().clocks().set(grave.id(), 1);
            ticks(party, grave, 1);
            helper.assertTrue(party.grave(player).state() == State.DUE, "Its time isn't up");
        }
        helper.succeed();
    }

    /** Until the host's own file is saved, a crash could still undo the death. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void anUnconfirmedDeathDoesntPop(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            GraveStore.forget();
            party.store().clocks().set(grave.id(), 1);
            ticks(party, grave, 2);
            helper.assertTrue(party.grave(player).state() == State.STANDING, "Its time is up");
            party.store().confirm(player.getUUID(), Moves.done(player));
            ticks(party, grave, 1);
            helper.assertTrue(party.grave(player).state() == State.DUE, "Its time isn't up");
        }
        helper.succeed();
    }

    /** For an encounter that gives back a part of what was lost for good. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatNobodyPickedUpIsRemembered(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            var server = party.level.getServer();
            Popping.pop(party.store(), party.level, party.grave(player));
            for (ItemEntity item : party.items()) {
                if (item.getItem().is(Items.DIAMOND)) {
                    item.setNoPickUpDelay();
                    item.playerTouch(player);
                } else {
                    // As it does when its time is over.
                    item.discard();
                }
            }
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds picked up");
            List<ItemStack> lost = Graves.lost(server, player.getUUID());
            helper.assertTrue(
                    lost.size() == 1
                            && lost.getFirst().is(Items.EMERALD)
                            && lost.getFirst().getCount() == 10,
                    "Lost: " + lost);
            party.is(Graves.takeLost(server, player.getUUID(), 0).getCount(), 10, "Emeralds back");
            party.is(Graves.lost(server, player.getUUID()).size(), 0, "Lost after that");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theLastDeathCanOnlyPayOnce(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            var original = party.join(4, 4);
            original.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            original.getInventory().setItem(4, new ItemStack(Items.EMERALD, 64));
            Party.die(original);
            var owner = party.respawn(original);
            var guest = party.join(1, 1);
            helper.assertTrue(LastCamp.lost(owner).isEmpty(), "Offered a standing grave");
            Popping.pop(party.store(), party.level, party.grave(owner));
            helper.assertTrue(LastCamp.lost(owner).isEmpty(), "Offered something on the ground");
            var chunkItem = new CompoundTag();
            for (var item : party.items()) {
                if (item.getItem().is(Items.DIAMOND)) {
                    item.setNoPickUpDelay();
                    item.playerTouch(guest);
                } else {
                    helper.assertTrue(item.saveAsPassenger(chunkItem), "Drop not saved");
                    item.makeFakeItem();
                    item.tick();
                }
            }
            party.is(Party.on(guest, Items.DIAMOND), 40, "Picked up");
            var offer = LastCamp.lost(owner).orElseThrow();
            helper.assertTrue(
                    offer.picture().is(Items.EMERALD) && offer.picture().getCount() == 64,
                    "Wrong share");
            helper.assertFalse(LastCamp.claim(guest, offer), "Guest could claim");
            var registries = party.level.registryAccess();
            var old = party.store().clocks().save(new CompoundTag(), registries);
            var storage = party.level.getServer().overworld().getDataStorage();
            storage.set("slop_graves", Clocks.load(old, registries));
            helper.assertTrue(
                    LastCamp.lost(owner).orElseThrow().drop().equals(offer.drop()),
                    "Lost the offer on reload");
            var bag = owner.getInventory();
            for (int i = 0; i < 36; i++) bag.setItem(i, new ItemStack(Items.STONE, 64));
            helper.assertFalse(LastCamp.claim(owner, offer), "Full inventory");
            bag.setItem(0, new ItemStack(Items.EMERALD, 1));
            helper.assertFalse(LastCamp.claim(owner, offer), "Only room for 63");
            bag.setItem(0, ItemStack.EMPTY);
            helper.assertTrue(LastCamp.claim(owner, offer), "Owner could not claim");
            helper.assertFalse(LastCamp.claim(owner, offer), "Two clicks paid twice");
            party.is(Party.on(owner, Items.EMERALD), 64, "In hand");
            party.leave(owner);
            GraveStore.forget();
            // Simulate a crash with the pre-claim world file and the saved player.
            party.level
                    .getServer()
                    .overworld()
                    .getDataStorage()
                    .set("slop_graves", Clocks.load(old, registries));
            var back = party.join(owner.getGameProfile());
            party.is(Party.on(back, Items.EMERALD), 64, "On disk");
            helper.assertTrue(
                    LastCamp.lost(back).isEmpty() && !LastCamp.claim(back, offer),
                    "Paid again after restart");
            var rolledBack =
                    new ItemEntity(net.minecraft.world.entity.EntityType.ITEM, party.level);
            rolledBack.load(chunkItem);
            helper.assertTrue(party.level.addFreshEntity(rolledBack), "Unable to load old drop");
            party.is(rolledBack.getItem().getCount(), 0, "Old chunk plus hand");
            party.is(party.count(back, Items.EMERALD), 64, "Total after old chunk loads");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sorrowAndEarlierDeathsNeverSupplyTheCamp(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            var player = dead(party);
            Popping.pop(party.store(), party.level, party.grave(player));
            for (var item : party.items()) item.hurt(party.level.damageSources().lava(), 10);
            var offer = LastCamp.lost(player).orElseThrow();
            player.setPos(party.at(4, 2, 4));
            player.getInventory().setItem(3, new ItemStack(Items.GOLD_INGOT));
            Party.die(player);
            var next = party.respawn(player);
            helper.assertTrue(LastCamp.lost(next).isEmpty(), "Offered the previous death");
            SAVED.add(next.getUUID());
            var grave = party.grave(next);
            Popping.timeUp(party.store(), grave);
            helper.assertTrue(
                    party.grave(next).state() == State.SAVED && LastCamp.lost(next).isEmpty(),
                    "Offered Sorrow's stock");
            Graves.redeem(next, grave.id(), () -> {});
            party.is(Party.on(next, Items.GOLD_INGOT), 1, "Bought back");
            helper.assertTrue(
                    LastCamp.lost(next).isEmpty() && !LastCamp.claim(next, offer),
                    "Offered a sale or a stale claim");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingToClaimWhenEveryDropWasPickedUp(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            var player = dead(party);
            Popping.pop(party.store(), party.level, party.grave(player));
            for (var item : party.items()) {
                item.setNoPickUpDelay();
                item.playerTouch(player);
            }
            party.is(Party.on(player, Items.DIAMOND), 40, "Collected diamonds");
            party.is(Party.on(player, Items.EMERALD), 10, "Collected emeralds");
            helper.assertTrue(LastCamp.lost(player).isEmpty(), "Offered a pickup");
        }
        helper.succeed();
    }

    private static ServerPlayer pop(Party party, ItemStack... stacks) {
        var player = party.join(4, 4);
        for (int i = 0; i < stacks.length; i++) player.getInventory().setItem(i, stacks[i]);
        Party.die(player);
        var back = party.respawn(player);
        Popping.pop(party.store(), party.level, party.grave(back));
        return back;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyThePartLeftBehind(GameTestHelper h) {
        try (var party = new Party(h)) {
            var owner = pop(party, new ItemStack(Items.EMERALD, 64));
            var guest = party.join(1, 1);
            for (int i = 1; i < 36; i++)
                guest.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            guest.getInventory().setItem(0, new ItemStack(Items.EMERALD, 20));
            var item = party.items().getFirst();
            item.setNoPickUpDelay();
            item.playerTouch(guest);
            party.is(item.getItem().getCount(), 20, "Left behind");
            item.makeFakeItem();
            item.tick();
            var offer = LastCamp.lost(owner).orElseThrow();
            party.is(offer.picture().getCount(), 20, "Offered");
            h.assertTrue(LastCamp.claim(owner, offer), "Could not claim remainder");
            party.is(Party.on(owner, Items.EMERALD), 20, "Remainder");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void joinedDropsAndTheirSeparateOldCopies(GameTestHelper h) {
        try (var party = new Party(h)) {
            var owner =
                    pop(party, new ItemStack(Items.EMERALD, 17), new ItemStack(Items.EMERALD, 29));
            var copies = new ArrayList<CompoundTag>();
            var items = party.items();
            party.is(items.size(), 2, "Separate");
            for (var item : items) {
                var tag = new CompoundTag();
                h.assertTrue(item.saveAsPassenger(tag), "Could not save drop");
                copies.add(tag);
                item.setDeltaMovement(Vec3.ZERO);
                item.setNoGravity(true);
            }
            for (int i = 0; i < 41; i++) for (var item : items) if (item.isAlive()) item.tick();
            party.is(party.items().size(), 1, "Merged");
            var merged = party.items().getFirst();
            merged.makeFakeItem();
            merged.tick();
            var offer = LastCamp.lost(owner).orElseThrow();
            party.is(offer.picture().getCount(), 46, "Together");
            h.assertTrue(LastCamp.claim(owner, offer), "Could not claim merged stack");
            for (var tag : copies) {
                var old = new ItemEntity(net.minecraft.world.entity.EntityType.ITEM, party.level);
                old.load(tag);
                h.assertTrue(party.level.addFreshEntity(old), "Could not reload old entity");
            }
            party.is(party.count(owner, Items.EMERALD), 46, "After rollback");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSwordBeforeDirt(GameTestHelper h) {
        try (var party = new Party(h)) {
            var owner =
                    pop(
                            party,
                            new ItemStack(Items.DIRT, 64),
                            new ItemStack(Items.GOLDEN_APPLE),
                            new ItemStack(Items.STONE_SWORD),
                            new ItemStack(Items.DIAMOND_SWORD));
            for (var item : party.items()) item.hurt(party.level.damageSources().lava(), 10);
            var offer = LastCamp.lost(owner).orElseThrow();
            h.assertTrue(offer.picture().is(Items.DIAMOND_SWORD), "Wrong gear");
            h.assertTrue(
                    LastCamp.lost(owner).orElseThrow().drop().equals(offer.drop()),
                    "Changed on opening");
        }
        h.succeed();
    }
}
