package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** One wand and one book. Their parts come later (issues #366 and #367). */
public final class MagicItems {
    private static final int MOST_PAGES = 16;

    /** The spells of a book, one on each page. */
    public static final DataComponentType<List<ResourceLocation>> PAGES =
            DataComponentType.<List<ResourceLocation>>builder()
                    .persistent(ResourceLocation.CODEC.listOf(0, MOST_PAGES))
                    .networkSynchronized(
                            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PAGES)))
                    .build();

    public static final Item WAND = new Item(new Item.Properties().stacksTo(1));
    public static final Item SPELL_BOOK =
            new Item(
                    new Item.Properties()
                            .stacksTo(1)
                            .component(
                                    PAGES,
                                    List.of(
                                            SlopMagic.id("long_nail"),
                                            SlopMagic.id("shed_skin"),
                                            SlopMagic.id("forked_tongue"),
                                            SlopMagic.id("bone_fence"),
                                            SlopMagic.id("many_hands"))));

    private MagicItems() {}

    public static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopMagic.id("pages"), PAGES);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("wand"), WAND);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("spell_book"), SPELL_BOOK);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(WAND);
                    entries.accept(SPELL_BOOK);
                });
    }

    public static boolean holdsWand(Player player) {
        return player.getMainHandItem().is(WAND);
    }

    /**
     * What a traced spell is cast with. The one wand and book count as crafted ones of the material
     * that the settings say, until they are made of parts.
     *
     * @param trace what the trace was worth
     */
    public static Source source(Player player, double trace) {
        return Source.book(trace, 1, MagicConfig.get().blow());
    }

    /**
     * The spells the player can cast with what is in their hands: none without wand and book. A
     * page whose spell no data pack has any more stays in the book, but doesn't count.
     */
    public static List<ResourceLocation> pages(Player player) {
        if (!holdsWand(player) || !player.getOffhandItem().is(SPELL_BOOK)) {
            return List.of();
        }
        List<ResourceLocation> pages = player.getOffhandItem().getOrDefault(PAGES, List.of());
        return pages.stream()
                .filter(spell -> MagicData.spell(player.registryAccess(), spell).isPresent())
                .toList();
    }
}
