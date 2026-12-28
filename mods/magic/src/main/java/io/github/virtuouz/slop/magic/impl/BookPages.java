package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The pages of the book in the hand, to choose from. All of them are awake. */
public final class BookPages implements Choices.Provider {
    public static final ResourceLocation ID = SlopMagic.id("pages");

    // On the player and not on the book, which would bob in the hand with each change.
    private static final AttachmentType<ResourceLocation> CHOSEN =
            AttachmentRegistry.create(
                    SlopMagic.id("chosen"),
                    builder -> builder.persistent(ResourceLocation.CODEC).copyOnDeath());

    private BookPages() {}

    public static void register() {
        Choices.register(ID, new BookPages());
    }

    @Override
    public Optional<ChoiceRow> row(ServerPlayer player) {
        List<ResourceLocation> pages = MagicItems.pages(player);
        if (pages.isEmpty()) {
            return Optional.empty();
        }
        List<ChoiceEntry> entries = pages.stream().map(spell -> entry(player, spell)).toList();
        return Optional.of(
                new ChoiceRow(
                        entries, entries.size(), Optional.ofNullable(player.getAttached(CHOSEN))));
    }

    private static ChoiceEntry entry(ServerPlayer player, ResourceLocation spell) {
        ItemStack icon = new ItemStack(MagicItems.SPELL_BOOK);
        // The picture needs no pages of its own.
        icon.remove(MagicItems.PAGES);
        icon.set(DataComponents.ITEM_NAME, Spell.name(spell));
        return Cooldowns.running(player, spell)
                .map(rest -> new ChoiceEntry(spell, icon, -1, rest.until(), rest.ticks()))
                .orElseGet(() -> new ChoiceEntry(spell, icon, -1, 0, 0));
    }

    @Override
    public void save(ServerPlayer player, ChoiceRow row) {
        row.selected().ifPresent(spell -> player.setAttached(CHOSEN, spell));
        List<ResourceLocation> order = row.entries().stream().map(ChoiceEntry::id).toList();
        if (!order.equals(MagicItems.pages(player))) {
            ItemStack book = player.getOffhandItem();
            book.set(
                    MagicItems.PAGES,
                    ordered(book.getOrDefault(MagicItems.PAGES, List.of()), order));
        }
    }

    /** Pages that aren't in the order, as no data pack has their spells, keep their places. */
    static List<ResourceLocation> ordered(
            List<ResourceLocation> pages, List<ResourceLocation> order) {
        List<ResourceLocation> result = new ArrayList<>();
        Iterator<ResourceLocation> next = order.iterator();
        for (ResourceLocation page : pages) {
            if (!order.contains(page)) {
                result.add(page);
            } else if (next.hasNext()) {
                // A second copy of a page would only take the place of the first.
                result.add(next.next());
            }
        }
        return List.copyOf(result);
    }
}
