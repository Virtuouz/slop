package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.ItemsInside;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The compass to one grave: the game's own compass with a place to point at, so that players
 * without the mod have it too. A tag in its custom data says which grave it is for, and which of
 * the compasses that grave has had.
 */
public final class CompassItem {
    private static final String TAG = "slop_graves_compass";

    /** A shulker box has 27 slots, and no item holds more than this. */
    private static final int MOST_SLOTS = 256;

    // Containers of other mods, such as backpacks.
    private static final List<ItemsInside> MODDED = new ArrayList<>();

    record Tagged(UUID grave, UUID owner, int serial) {}

    private CompassItem() {}

    public static void add(ItemsInside container) {
        MODDED.add(container);
    }

    public static boolean is(ItemStack stack) {
        return read(stack) != null;
    }

    @Nullable
    static Tagged read(ItemStack stack) {
        if (!stack.is(Items.COMPASS)) {
            return null;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TAG)) {
            return null;
        }
        CompoundTag tag = data.copyTag().getCompound(TAG);
        return tag.hasUUID("grave") && tag.hasUUID("owner")
                ? new Tagged(tag.getUUID("grave"), tag.getUUID("owner"), tag.getInt("serial"))
                : null;
    }

    static ItemStack create(GraveRecord grave, int serial) {
        ItemStack stack = new ItemStack(Items.COMPASS);
        CompoundTag tag = new CompoundTag();
        tag.putUUID("grave", grave.id());
        tag.putUUID("owner", grave.owner());
        tag.putInt("serial", serial);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(TAG, tag));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        aim(stack, grave);
        return stack;
    }

    /** Points it at where the grave is now, and says so. A grave can move. */
    static void aim(ItemStack stack, GraveRecord grave) {
        BlockPos at = BlockPos.containing(grave.pos());
        LodestoneTracker target =
                new LodestoneTracker(Optional.of(GlobalPos.of(grave.level(), at)), false);
        if (target.equals(stack.get(DataComponents.LODESTONE_TRACKER))) {
            return;
        }
        stack.set(DataComponents.LODESTONE_TRACKER, target);
        stack.set(
                DataComponents.ITEM_NAME,
                Words.text(
                        "item.slop_graves.compass",
                        "Compass to your grave in %s",
                        dimension(grave.level())));
        stack.set(
                DataComponents.LORE,
                new ItemLore(
                        List.of(
                                line(
                                        Words.text(
                                                "item.slop_graves.compass.place",
                                                "At %s %s %s",
                                                at.getX(),
                                                at.getY(),
                                                at.getZ())),
                                line(grave.cause().copy()))));
    }

    private static Component line(MutableComponent text) {
        return text.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
    }

    public static Component dimension(ResourceKey<Level> level) {
        String path = level.location().getPath();
        String english =
                level == Level.OVERWORLD
                        ? "the Overworld"
                        : level == Level.NETHER
                                ? "the Nether"
                                : level == Level.END ? "the End" : path.replace('_', ' ');
        return Words.text(
                "dimension." + SlopGraves.MOD_ID + "." + level.location().toLanguageKey(), english);
    }

    /** Shows the stack and all that is inside it, however deep, to {@code each}. */
    static void everything(ItemStack stack, Consumer<ItemStack> each) {
        if (stack.isEmpty()) {
            return;
        }
        each.accept(stack);
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        if (box != null) {
            box.nonEmptyItems().forEach(one -> everything(one, each));
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            bundle.items().forEach(one -> everything(one, each));
        }
        for (ItemsInside container : MODDED) {
            try {
                container.remove(
                        stack.copy(),
                        one -> {
                            everything(one, each);
                            return false;
                        });
            } catch (RuntimeException e) {
                SlopGraves.LOGGER.error("Can't look into {}", stack, e);
            }
        }
    }

    /**
     * Takes the compasses that {@code gone} picks out of a stack that holds other items, such as a
     * shulker box or a bundle, however deep. Whether the stack itself is one to go.
     *
     * @param gone asked once for each compass that is found
     */
    static boolean clean(ItemStack stack, Predicate<Tagged> gone) {
        return clean(stack, gone, true);
    }

    /**
     * @param modded whether to look into the containers of other mods too
     */
    static boolean clean(ItemStack stack, Predicate<Tagged> gone, boolean modded) {
        if (stack.isEmpty()) {
            return false;
        }
        Tagged tagged = read(stack);
        if (tagged != null) {
            return gone.test(tagged);
        }
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        if (box != null) {
            NonNullList<ItemStack> inside = NonNullList.withSize(MOST_SLOTS, ItemStack.EMPTY);
            box.copyInto(inside);
            boolean changed = false;
            for (int i = 0; i < inside.size(); i++) {
                ItemStack one = inside.get(i);
                int before = ItemStack.hashItemAndComponents(one);
                if (clean(one, gone, modded)) {
                    inside.set(i, ItemStack.EMPTY);
                    changed = true;
                } else {
                    changed |= before != ItemStack.hashItemAndComponents(one);
                }
            }
            if (changed) {
                stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
            }
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            List<ItemStack> inside = new ArrayList<>();
            boolean changed = false;
            for (ItemStack one : bundle.itemsCopy()) {
                int before = ItemStack.hashItemAndComponents(one);
                if (clean(one, gone, modded)) {
                    changed = true;
                } else {
                    inside.add(one);
                    changed |= before != ItemStack.hashItemAndComponents(one);
                }
            }
            if (changed) {
                stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(inside));
            }
        }
        if (modded) {
            for (ItemsInside container : MODDED) {
                try {
                    container.remove(stack, one -> clean(one, gone, true));
                } catch (RuntimeException e) {
                    SlopGraves.LOGGER.error("Can't look into {}", stack, e);
                }
            }
        }
        return false;
    }
}
