package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.weapons.impl.MagicWeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

/** The original wand keeps its ID and default components. */
public final class MagicItems {
    private static final int MOST_PAGES = 16;

    /** The spells of a book, one on each page. */
    public static final DataComponentType<List<ResourceLocation>> PAGES =
            DataComponentType.<List<ResourceLocation>>builder()
                    .persistent(ResourceLocation.CODEC.listOf(0, MOST_PAGES))
                    .networkSynchronized(
                            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PAGES)))
                    .build();

    private static final ResourceLocation EPIC = ResourceLocation.parse("slop_weapons:epic");
    public static final Item WAND = new MagicWeaponItem(new Item.Properties().stacksTo(1), EPIC);
    public static final Item SPELL_BOOK =
            new MagicWeaponItem(
                    new Item.Properties()
                            .stacksTo(1)
                            .component(
                                    PAGES,
                                    List.of(
                                            SlopMagic.id("long_nail"),
                                            SlopMagic.id("shed_skin"),
                                            SlopMagic.id("forked_tongue"),
                                            SlopMagic.id("bone_fence"),
                                            SlopMagic.id("many_hands"))),
                    EPIC);

    public static final Focus PART_WAND = new Focus(false);
    public static final Focus STAFF = new Focus(true);

    public static final Focus FORCE_STAFF = new Focus(true);

    private MagicItems() {}

    public static void register() {
        Benches.register(FocusTab.ID, new FocusTab());
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopMagic.id("pages"), PAGES);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("part_wand"), PART_WAND);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("staff"), STAFF);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("force_staff"), FORCE_STAFF);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("wand"), WAND);
        Registry.register(BuiltInRegistries.ITEM, SlopMagic.id("spell_book"), SPELL_BOOK);
        ResourceKey<LootTable> found =
                ResourceKey.create(Registries.LOOT_TABLE, SlopMagic.id("found"));
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (source.isBuiltin()
                    && (key.equals(BuiltInLootTables.SIMPLE_DUNGEON)
                            || key.equals(BuiltInLootTables.STRONGHOLD_LIBRARY))) {
                table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(found)));
            }
        });
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(WAND);
                    entries.accept(PART_WAND);
                    entries.accept(STAFF);
                    entries.accept(FORCE_STAFF);
                    entries.accept(SPELL_BOOK);
                });
    }

    public static boolean holdsWand(Player player) {
        var stack = player.getMainHandItem();
        return stack.is(WAND) || (stack.getItem() instanceof Focus && !Weapons.isBroken(stack));
    }

    /**
     * What a traced spell is cast with. The book counts as crafted.
     *
     * @param trace what the trace was worth
     */
    public static Source source(Player player, double trace) {
        return Source.book(trace, (1 + Focus.base(player)) / 2, Focus.blow(player));
    }

    /**
     * The spells the player can cast with what is in their hands: none without wand and book. A
     * page whose spell no data pack has any more stays in the book, but doesn't count.
     */
    public static List<ResourceLocation> pages(Player player) {
        if (!holdsWand(player)
                || player.getMainHandItem().is(STAFF)
                || player.getMainHandItem().is(FORCE_STAFF)
                || !player.getOffhandItem().is(SPELL_BOOK)) {
            return List.of();
        }
        List<ResourceLocation> pages = player.getOffhandItem().getOrDefault(PAGES, List.of());
        return pages.stream()
                .filter(spell -> MagicData.spell(player.registryAccess(), spell).isPresent())
                .distinct()
                .toList();
    }
}
