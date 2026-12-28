package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

/** The server dies between any two writes, and starts again from what is on disk. */
public final class CrashGameTest implements FabricGameTest {
    private static ServerPlayer rich(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
        player.getInventory().setItem(7, new ItemStack(Items.IRON_SWORD));
        Moves.save(player);
        return player;
    }

    private static void whole(Party party, ServerPlayer player, String when) {
        party.is(party.count(player, Items.DIAMOND), 40, "Diamonds " + when);
        party.is(party.count(player, Items.IRON_SWORD), 1, "Swords " + when);
    }

    private static void death(GameTestHelper helper, Step step, boolean happened) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            player = party.crash(step, player, dying(player));
            whole(party, player, "after " + step);
            helper.assertTrue(
                    party.graves(player).size() == (happened ? 1 : 0), "The wrong side has them");
            if (happened) {
                player = party.respawn(player);
            }
            Party.die(player);
            whole(party, player, "after dying again");
        }
        helper.succeed();
    }

    private static Runnable dying(ServerPlayer player) {
        return () -> Party.die(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterAGraveIsWritten(GameTestHelper helper) {
        death(helper, Step.DEATH_WRITTEN, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beforeThePlayerIsSavedWithoutTheirItems(GameTestHelper helper) {
        death(helper, Step.DEATH_ON_PLAYER, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterADeath(GameTestHelper helper) {
        death(helper, Step.DEATH_DONE, true);
    }

    private static void taking(GameTestHelper helper, Step step, boolean happened) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            player = party.respawn(player);
            // Half of it doesn't fit.
            for (int i = 0; i < 36; i++) {
                player.getInventory()
                        .setItem(i, new ItemStack(i == 5 ? Items.DIAMOND : Items.STICK, 64));
            }
            player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 44));
            Moves.save(player);
            GraveRecord grave = party.grave(player);
            player = party.crash(step, player, giving(player, grave));
            party.is(party.count(player, Items.DIAMOND), 84, "Diamonds after " + step);
            party.is(party.count(player, Items.IRON_SWORD), 1, "Swords after " + step);
            party.is(Party.on(player, Items.DIAMOND), happened ? 64 : 44, "Diamonds on them");
            player.getInventory().clearContent();
            Graves.give(player, grave.id());
            party.is(
                    Party.on(player, Items.DIAMOND), happened ? 20 : 40, "Diamonds from the grave");
            party.is(party.graves(player).size(), 0, "Graves in the end");
        }
        helper.succeed();
    }

    private static Runnable giving(ServerPlayer player, GraveRecord grave) {
        return () -> Graves.give(player, grave.id());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterTakingIsWritten(GameTestHelper helper) {
        taking(helper, Step.TAKE_WRITTEN, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beforeThePlayerIsSavedWithTheirItems(GameTestHelper helper) {
        taking(helper, Step.TAKE_ON_PLAYER, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterThePlayerIsSavedWithTheirItems(GameTestHelper helper) {
        taking(helper, Step.TAKE_PLAYER_SAVED, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterTaking(GameTestHelper helper) {
        taking(helper, Step.TAKE_DONE, true);
    }

    private static void popping(GameTestHelper helper, Step step, boolean inWorld) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            player = party.respawn(player);
            GraveRecord grave = party.grave(player);
            GraveStore store = party.store();
            helper.assertTrue(store.put(grave.with(State.DUE)), "Not saved");
            GraveRecord due = party.grave(player);
            player = party.crash(step, player, () -> Popping.pop(store, party.level, due));
            whole(party, player, "after " + step);
            party.is(party.lying(Items.DIAMOND), inWorld ? 40 : 0, "Diamonds in the world");
            if (!inWorld) {
                // Nothing came back with the area, so it stands there again and then pops.
                GraveRecord back = party.grave(player);
                helper.assertTrue(party.store().isDoubtful(back), "Not in doubt");
                Popping.look(party.store(), party.level, back);
                helper.assertTrue(
                        party.grave(player).state() == State.DUE, "Still in doubt after a look");
                Popping.pop(party.store(), party.level, party.grave(player));
            }
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds in the world at the end");
            whole(party, player, "at the end");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterPoppingIsWritten(GameTestHelper helper) {
        popping(helper, Step.POP_WRITTEN, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beforeTheItemsAreSavedWithTheWorld(GameTestHelper helper) {
        popping(helper, Step.POP_IN_WORLD, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterTheItemsAreSavedWithTheWorld(GameTestHelper helper) {
        popping(helper, Step.POP_WORLD_SAVED, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterPopping(GameTestHelper helper) {
        popping(helper, Step.POP_DONE, true);
    }

    /** What the player's file doesn't know of comes back even to a grave that popped meanwhile. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void takingIsUndoneAfterTheRestHasPopped(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            player = party.respawn(player);
            GraveRecord grave = party.grave(player);
            GraveRecord.Handover unknown =
                    new GraveRecord.Handover(
                            player.getUUID(), Moves.next(player), grave.kept(), grave.xp(), false);
            party.store().put(grave.with(State.DUE, List.of(), 0, List.of(unknown)));
            party.is(party.graves(player).size(), 0, "Graves before");
            party.store().joined(player);
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds in the grave");
            whole(party, player, "after the crash");
        }
        helper.succeed();
    }

    /** Such as an item of a mod that is missing after an update. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatCantBeReadIsKeptUntilItCan(GameTestHelper helper) throws IOException {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            player = party.respawn(player);
            GraveRecord grave = party.grave(player);
            Path file =
                    party.level
                            .getServer()
                            .getWorldPath(LevelResource.ROOT)
                            .resolve("data/slop_graves/" + grave.id() + ".dat");
            rename(file, "minecraft:iron_sword", "missing:sword");
            GraveStore.forget();
            party.is(party.grave(player).kept().size(), 2, "Stacks");
            Graves.give(player, grave.id());
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds");
            party.is(party.graves(player).size(), 0, "Graves with something to get");
            rename(file, "missing:sword", "minecraft:iron_sword");
            GraveStore.forget();
            Graves.give(player, grave.id());
            party.is(Party.on(player, Items.IRON_SWORD), 1, "Swords");
            helper.assertFalse(Files.exists(file), "The empty grave's file stays");
        }
        helper.succeed();
    }

    private static void rename(Path file, String from, String to) throws IOException {
        CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        int found = 0;
        for (Tag one : tag.getList("items", Tag.TAG_COMPOUND)) {
            CompoundTag item = ((CompoundTag) one).getCompound("item");
            if (item.getString("id").equals(from)) {
                item.putString("id", to);
                found++;
            }
        }
        if (found != 1) {
            throw new IOException(found + " times " + from + " in " + tag);
        }
        NbtIo.writeCompressed(tag, file);
    }

    /** A grave that can't be saved must not swallow what it should have kept. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void ifNothingCanBeSavedTheItemsDrop(GameTestHelper helper) throws IOException {
        Path folder =
                helper.getLevel()
                        .getServer()
                        .getWorldPath(LevelResource.ROOT)
                        .resolve("data/slop_graves");
        Path aside = folder.resolveSibling("slop_graves_aside");
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Files.createDirectories(folder);
            Files.move(folder, aside);
            Files.writeString(folder, "in the way");
            try {
                Party.die(player);
            } finally {
                Files.delete(folder);
                Files.move(aside, folder);
            }
            party.is(party.graves(player).size(), 0, "Graves");
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds on the ground");
            party.is(party.lying(Items.IRON_SWORD), 1, "Swords on the ground");
        }
        helper.succeed();
    }

    /** Somebody who was saved while the mod was missing, or before it was there. */
    private static void withoutTheMod(GameTestHelper helper, boolean savedAfterDeath)
            throws IOException {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            player = party.respawn(player);
            player.getInventory()
                    .setItem(0, new ItemStack(Items.DIAMOND, savedAfterDeath ? 1 : 40));
            GraveRecord grave = party.grave(player);
            Moves.forget(player);
            party.leave(player);
            Path file =
                    party.level
                            .getServer()
                            .getWorldPath(LevelResource.PLAYER_DATA_DIR)
                            .resolve(player.getStringUUID() + ".dat");
            Files.setLastModifiedTime(
                    file,
                    FileTime.fromMillis(grave.diedAt() + (savedAfterDeath ? 60_000 : -60_000)));
            player = party.join(player.getGameProfile());
            party.is(party.graves(player).size(), savedAfterDeath ? 1 : 0, "Graves");
            party.is(party.count(player, Items.DIAMOND), savedAfterDeath ? 41 : 40, "Diamonds");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedWithoutTheModAfterTheDeath(GameTestHelper helper) throws IOException {
        withoutTheMod(helper, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedWithoutTheModBeforeTheDeath(GameTestHelper helper) throws IOException {
        withoutTheMod(helper, false);
    }

    /** Whoever comes back without a file of their own still finds their graves. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gravesOutliveThePlayersFile(GameTestHelper helper) throws IOException {
        try (Party party = new Party(helper)) {
            ServerPlayer player = rich(party);
            Party.die(player);
            party.leave(player);
            Path folder = party.level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR);
            for (String end : List.of(".dat", ".dat_old")) {
                Files.deleteIfExists(folder.resolve(player.getStringUUID() + end));
            }
            player = party.join(player.getGameProfile());
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds in the grave");
        }
        helper.succeed();
    }
}
