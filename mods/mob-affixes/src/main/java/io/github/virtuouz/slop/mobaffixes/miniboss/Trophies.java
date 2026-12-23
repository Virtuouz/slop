package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** One named vanilla item for each title, so players don't need the mod to see it. */
final class Trophies {
    private record Trophy(Item item, String name) {}

    private static final Map<Keyword, Trophy> BY_TITLE =
            Map.of(
                    Keywords.GRAVELORD, new Trophy(Items.ZOMBIE_HEAD, "Crown of the Gravelord"),
                    Keywords.BONE_SOVEREIGN,
                            new Trophy(Items.SKELETON_SKULL, "Skull of the Bone Sovereign"),
                    Keywords.WALKING_CATACLYSM,
                            new Trophy(Items.CREEPER_HEAD, "Face of the Walking Cataclysm"),
                    Keywords.SILK_TYRANT, new Trophy(Items.COBWEB, "Web of the Silk Tyrant"),
                    Keywords.VOID_HERALD, new Trophy(Items.ECHO_SHARD, "Shard of the Void Herald"),
                    Keywords.HEXMOTHER, new Trophy(Items.CAULDRON, "Cauldron of the Hexmother"),
                    Keywords.ARCHSUMMONER, new Trophy(Items.BOOK, "Grimoire of the Archsummoner"));

    private Trophies() {}

    static Optional<ItemStack> create(List<Keyword> keywords, Component killer) {
        return keywords.stream()
                .filter(BY_TITLE::containsKey)
                .findFirst()
                .map(title -> create(title, killer));
    }

    private static ItemStack create(Keyword title, Component killer) {
        Trophy trophy = BY_TITLE.get(title);
        ItemStack stack = new ItemStack(trophy.item());
        stack.set(
                DataComponents.ITEM_NAME,
                Component.translatableWithFallback(
                                "trophy.slop_mob_affixes." + title.id(), trophy.name())
                        .withStyle(ChatFormatting.GOLD));
        stack.set(
                DataComponents.LORE,
                new ItemLore(
                        List.of(
                                Component.translatableWithFallback(
                                        "trophy.slop_mob_affixes.slain_by",
                                        "Slain by %s",
                                        killer.getString()))));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }
}
