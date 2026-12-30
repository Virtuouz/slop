package io.github.virtuouz.slop.graves.impl;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The menu of deaths and {@code /graves}: what is listed, and what is refused. */
public final class MenuGameTest implements FabricGameTest {
    /** Back at once, with one more grave that holds a diamond. */
    private static ServerPlayer die(Party party, ServerPlayer player) {
        // The last slot, so that it takes the place of no compass.
        player.getInventory().setItem(35, new ItemStack(Items.DIAMOND));
        player.setPos(party.at(4, 2, 4));
        Party.die(player);
        ServerPlayer fresh = party.respawn(player);
        // As the game does when the player asks to respawn; the party doesn't.
        fresh.connection.player = fresh;
        fresh.setGameMode(GameType.SURVIVAL);
        fresh.setPos(party.at(4, 2, 4));
        return fresh;
    }

    /** A player whose game has the menu. */
    private static ServerPlayer withMenu(Party party) {
        ServerPlayer player = party.join(2, 2);
        register(party, player);
        return player;
    }

    private static void register(Party party, ServerPlayer player) {
        send(
                player,
                new RegistrationPayload(
                        RegistrationPayload.REGISTER, List.of(MenuMessages.Listing.TYPE.id())));
        party.told(player);
    }

    private static void send(ServerPlayer player, CustomPacketPayload message) {
        player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(message));
    }

    private static List<MenuMessages.Listing> lists(Party party, ServerPlayer player) {
        return party.told(player).stream()
                .filter(MenuMessages.Listing.class::isInstance)
                .map(MenuMessages.Listing.class::cast)
                .toList();
    }

    /** The serial of each compass to this grave that the player has. */
    private static List<Integer> compasses(ServerPlayer player, UUID grave) {
        List<Integer> serials = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            CompassItem.Tagged tagged = CompassItem.read(player.getInventory().getItem(i));
            if (tagged != null && tagged.grave().equals(grave)) {
                serials.add(tagged.serial());
            }
        }
        return serials;
    }

    private static GraveRecord newest(Party party, ServerPlayer player) {
        UUID id = Graves.of(party.level.getServer(), player.getUUID()).getFirst().id();
        return party.store().find(id);
    }

    /** As the server does each tick. */
    private static void hand(ServerPlayer player) {
        Compasses.hand(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyOnesOwnAreListedTheNewestFirst(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = withMenu(party);
            UUID id = player.getUUID();
            helper.assertTrue(
                    Menu.list(player, MenuMessages.Note.NONE).entries().isEmpty(),
                    "Graves before any death");
            player = die(party, player);
            UUID first = newest(party, player).id();
            player = die(party, player);
            UUID second = newest(party, player).id();
            die(party, party.join(6, 6));

            register(party, player);
            send(player, new MenuMessages.Ask());
            List<MenuMessages.Listing> told = lists(party, player);
            party.is(told.size(), 1, "Lists for one question");
            List<MenuMessages.Entry> entries = told.getFirst().entries();
            helper.assertTrue(
                    entries.stream()
                            .map(MenuMessages.Entry::grave)
                            .toList()
                            .equals(List.of(second, first)),
                    "Not the two own graves, the newest first: " + entries);
            MenuMessages.Entry entry = entries.getFirst();
            GraveRecord grave = party.store().find(second);
            helper.assertTrue(
                    entry.cause().equals(grave.cause())
                            && entry.level() == grave.level()
                            && entry.state() == Grave.State.STANDING
                            && entry.seconds() > 0
                            && player.getUUID().equals(id),
                    "Wrong entry: " + entry);
        }
        helper.succeed();
    }

    /** Each respawn hands out a newer one, and the player keeps knowing which counts. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCountOfCompassesOutlivesDeath(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = die(party, party.join(4, 4));
            UUID first = newest(party, player).id();
            player = die(party, die(party, player));
            List<Integer> serials = compasses(player, first);
            helper.assertTrue(
                    serials.equals(List.of(3)), "After three deaths, the first: " + serials);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theMenuGivesTheCompassAgain(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = die(party, withMenu(party));
            register(party, player);
            hand(player);
            GraveRecord grave = party.grave(player);
            List<Integer> before = compasses(player, grave.id());
            party.is(before.size(), 1, "Compasses after the death");

            send(player, new MenuMessages.Again(grave.id()));
            List<Integer> after = compasses(player, grave.id());
            helper.assertTrue(
                    after.size() == 1 && after.getFirst() > before.getFirst(),
                    "Not one new compass: " + before + " then " + after);
            List<MenuMessages.Listing> told = lists(party, player);
            helper.assertTrue(
                    told.size() == 1 && told.getFirst().note() == MenuMessages.Note.GIVEN,
                    "Told: " + told);

            // Without room it waits.
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                player.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
            }
            helper.assertTrue(
                    Menu.compass(player, grave.id()) == MenuMessages.Note.WAITS,
                    "A full inventory");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void foreignUnknownSavedAndEndedGravesAreRefused(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer owner = die(party, party.join(4, 4));
            hand(owner);
            GraveRecord grave = party.grave(owner);
            List<Integer> owned = compasses(owner, grave.id());
            ServerPlayer other = withMenu(party);

            send(other, new MenuMessages.Again(grave.id()));
            List<MenuMessages.Listing> told = lists(party, other);
            helper.assertTrue(
                    told.size() == 1
                            && told.getFirst().note() == MenuMessages.Note.REFUSED
                            && told.getFirst().entries().isEmpty(),
                    "A foreign grave: " + told);
            helper.assertTrue(
                    compasses(other, grave.id()).isEmpty()
                            && compasses(owner, grave.id()).equals(owned),
                    "A stranger moved a compass");
            helper.assertTrue(
                    Menu.compass(other, UUID.randomUUID()) == MenuMessages.Note.REFUSED,
                    "An unknown grave");

            party.store().put(grave.saved(2));
            helper.assertTrue(
                    Menu.compass(owner, grave.id()) == MenuMessages.Note.REFUSED, "A saved grave");
            helper.assertTrue(
                    Menu.list(owner, MenuMessages.Note.NONE).entries().getFirst().state()
                            == Grave.State.SAVED,
                    "A saved grave is still listed");

            party.store().put(party.store().find(grave.id()).with(State.STANDING));
            Graves.give(owner, grave.id());
            helper.assertTrue(
                    Menu.compass(owner, grave.id()) == MenuMessages.Note.REFUSED,
                    "An emptied grave");
            helper.assertTrue(
                    Menu.list(owner, MenuMessages.Note.NONE).entries().isEmpty(),
                    "An emptied grave is listed");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFloodIsAnsweredOnce(GameTestHelper helper) {
        Party party = new Party(helper);
        ServerPlayer player = die(party, party.join(4, 4));
        register(party, player);
        hand(player);
        UUID grave = party.grave(player).id();
        int before = compasses(player, grave).getFirst();
        for (int i = 0; i < 100; i++) {
            send(player, new MenuMessages.Ask());
        }
        party.is(lists(party, player).size(), 1, "Lists for a hundred questions");
        for (int i = 0; i < 100; i++) {
            send(player, new MenuMessages.Again(grave));
        }
        party.is(lists(party, player).size(), 1, "Lists for a hundred wishes");
        int after = compasses(player, grave).getFirst();
        // One new compass is at most two steps in its serial: the old one goes, one is handed.
        helper.assertTrue(after > before && after <= before + 2, "Compasses after them: " + after);
        helper.runAfterDelay(
                Menu.GAP + 1,
                () -> {
                    try (party) {
                        party.told(player);
                        send(player, new MenuMessages.Ask());
                        party.is(lists(party, player).size(), 1, "Lists a little later");
                    }
                    helper.succeed();
                });
    }

    /** What a command says to whoever ran it. */
    private static final class Heard implements CommandSource {
        final List<Component> said = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            said.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        String text() {
            return String.join("\n", said.stream().map(Component::getString).toList());
        }
    }

    /** Whether the command could be run at all. */
    private static boolean run(CommandSourceStack source, String command) {
        try {
            source.getServer().getCommands().getDispatcher().execute(command, source);
            return true;
        } catch (CommandSyntaxException e) {
            return false;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandListsAndGivesTheCompass(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            Heard heard = new Heard();
            helper.assertTrue(
                    run(player.createCommandSourceStack().withSource(heard), "graves"), "/graves");
            helper.assertTrue(heard.text().contains("no graves"), heard.text());
            for (int i = 0; i < 2 * GravesCommand.PAGE; i++) {
                player = die(party, player);
            }
            heard.said.clear();
            run(player.createCommandSourceStack().withSource(heard), "graves");
            String text = heard.text();
            // One more than two pages would be, so the first page ends at its own size.
            String last = GravesCommand.PAGE + ". ";
            String next = GravesCommand.PAGE + 1 + ". ";
            helper.assertTrue(
                    text.contains("1. ")
                            && text.contains(last)
                            && !text.contains(next)
                            && text.contains("[Compass]")
                            && text.contains("[Older graves]"),
                    text);
            heard.said.clear();
            run(player.createCommandSourceStack().withSource(heard), "graves page 2");
            helper.assertTrue(heard.text().contains(next), heard.text());

            UUID ninth = Graves.of(party.level.getServer(), player.getUUID()).get(8).id();
            int before = compasses(player, ninth).stream().findFirst().orElse(0);
            run(player.createCommandSourceStack().withSource(heard), "graves compass 9");
            party.is(compasses(player, ninth).size(), 1, "Compasses by number");
            helper.assertTrue(
                    compasses(player, ninth).getFirst() > before,
                    "Not a new one: "
                            + before
                            + " "
                            + compasses(player, ninth)
                            + " "
                            + heard.text());

            ServerPlayer other = party.join(6, 6);
            heard.said.clear();
            run(other.createCommandSourceStack().withSource(heard), "graves compass " + ninth);
            helper.assertTrue(
                    compasses(other, ninth).isEmpty()
                            && heard.text()
                                    .contains("You don’t have a matching grave for this compass."),
                    "A foreign grave: " + heard.text());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyOperatorsSeeAndGiveTheGravesOfOthers(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            // A name of its own: the tests beside this one have their g0 and g1 too.
            ServerPlayer named = party.join(new GameProfile(UUID.randomUUID(), "menu_owner"));
            named.setGameMode(GameType.SURVIVAL);
            ServerPlayer player = die(party, named);
            ServerPlayer other = party.join(new GameProfile(UUID.randomUUID(), "menu_other"));
            UUID grave = party.grave(player).id();
            String name = player.getScoreboardName();
            Heard heard = new Heard();
            CommandSourceStack nobody = other.createCommandSourceStack().withSource(heard);
            CommandSourceStack operator = nobody.withPermission(2);

            helper.assertTrue(!run(nobody, "graves list " + name), "Anybody can list");
            helper.assertTrue(!run(nobody, "graves give " + name + " 1"), "Anybody can give");
            party.is(Party.on(player, Items.DIAMOND), 0, "Given to nobody");

            run(operator, "graves list " + name);
            helper.assertTrue(run(operator, "graves list nobody_of_that_name"), "A stranger");
            helper.assertTrue(
                    heard.text().contains("Graves of " + name)
                            && heard.text().contains("[Give back]"),
                    heard.text());
            // Another's grave can't be handed to somebody.
            run(operator, "graves give " + other.getScoreboardName() + " " + grave);
            party.is(Party.on(other, Items.DIAMOND), 0, "Somebody else's grave");

            party.store().put(party.store().find(grave).saved(2));
            // Also for somebody who is away, by the name their graves carry.
            party.leave(player);
            heard.said.clear();
            run(operator, "graves list " + name);
            helper.assertTrue(heard.text().contains("[Give back]"), heard.text());
            player = party.join(player.getGameProfile());
            run(operator, "graves give " + name + " 1");
            party.is(Party.on(player, Items.DIAMOND), 1, "Given back");
            helper.assertTrue(
                    Graves.of(party.level.getServer(), player.getUUID()).isEmpty(),
                    "The grave stayed");
        }
        helper.succeed();
    }
}
