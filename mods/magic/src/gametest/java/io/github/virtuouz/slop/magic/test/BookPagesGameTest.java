package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.test.Casters.*;

import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.core.impl.choice.ChoiceRequest;
import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.BookPages;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The book's spells as a row of choices of the core. */
public final class BookPagesGameTest implements FabricGameTest {
    private static final ResourceLocation NAIL = SlopMagic.id("long_nail");
    private static final ResourceLocation SKIN = SlopMagic.id("shed_skin");
    private static final ResourceLocation TONGUE = SlopMagic.id("forked_tongue");
    private static final ResourceLocation GONE = SlopMagic.id("ember_lance");

    private static ServerPlayer reader(GameTestHelper helper, ResourceLocation... pages) {
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        player.getOffhandItem().set(MagicItems.PAGES, List.of(pages));
        return player;
    }

    private static Optional<ChoiceRow> row(ServerPlayer player) {
        return ChoiceServer.current(player)
                .filter(view -> view.provider().equals(BookPages.ID))
                .map(view -> view.row());
    }

    private static void choose(ServerPlayer player, ResourceLocation spell) {
        ChoiceServer.receive(player, new ChoiceRequest(1, BookPages.ID, spell, Optional.empty()));
    }

    private static void swap(ServerPlayer player, ResourceLocation left, ResourceLocation right) {
        ChoiceServer.receive(player, new ChoiceRequest(1, BookPages.ID, left, Optional.of(right)));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theChosenPageStaysWithThePlayer(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = reader(helper, NAIL, SKIN, TONGUE);
        ItemStack before = player.getOffhandItem().copy();
        helper.assertTrue(
                row(player).orElseThrow().selected().equals(Optional.of(NAIL)), "Not the first");
        choose(player, TONGUE);
        choose(player, SlopMagic.id("many_hands"));
        helper.assertTrue(
                row(player).orElseThrow().selected().equals(Optional.of(TONGUE)),
                "Chose what isn't in the book");
        helper.assertTrue(
                ItemStack.matches(before, player.getOffhandItem()), "The book bobs in the hand");
        // Another book has no such page.
        player.getOffhandItem().set(MagicItems.PAGES, List.of(SKIN, NAIL));
        helper.assertTrue(
                row(player).orElseThrow().selected().equals(Optional.of(SKIN)), "Not the first");
        player.getOffhandItem().set(MagicItems.PAGES, List.of(NAIL, TONGUE));
        ServerPlayer again =
                player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        arm(again);
        helper.assertTrue(
                row(again).orElseThrow().selected().equals(Optional.of(TONGUE)), "Lost by death");
        again.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(row(again).isEmpty(), "A row without a wand");
        end(helper, again);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOrderIsTheBooksAndLockedInAFight(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = reader(helper, NAIL, GONE, SKIN, NAIL, TONGUE);
        swap(player, NAIL, SKIN);
        List<ResourceLocation> pages = player.getOffhandItem().get(MagicItems.PAGES);
        helper.assertTrue(
                pages.equals(List.of(SKIN, GONE, NAIL, TONGUE)),
                "A page was lost or moved: " + pages);
        helper.assertTrue(
                MagicItems.pages(player).equals(List.of(SKIN, NAIL, TONGUE)), "Another order");
        helper.assertTrue(
                row(player).orElseThrow().selected().equals(Optional.of(NAIL)),
                "Moving a page chose another one");
        Mob mob = enemy(helper, EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        mob.hurt(player.damageSources().playerAttack(player), 1);
        helper.assertTrue(Choices.locked(player), "No fight");
        swap(player, NAIL, TONGUE);
        helper.assertTrue(
                player.getOffhandItem().get(MagicItems.PAGES).equals(pages), "Moved in a fight");
        choose(player, TONGUE);
        helper.assertTrue(
                row(player).orElseThrow().selected().equals(Optional.of(TONGUE)),
                "Can't choose in a fight");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRestingPageSaysHowLong(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = reader(helper, TONGUE, NAIL);
        Spells.cast(player, TONGUE, new Source(Source.BOOK, 1, 6, true));
        var entries = row(player).orElseThrow().entries();
        long left = entries.getFirst().readyAt() - helper.getLevel().getGameTime();
        helper.assertTrue(
                left == Spells.rest(player, TONGUE) && left > 0, "Rests " + left + " ticks");
        helper.assertTrue(entries.get(1).readyAt() == 0, "The other one rests too");
        end(helper, player);
    }
}
