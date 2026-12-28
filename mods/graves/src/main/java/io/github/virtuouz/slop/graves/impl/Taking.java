package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.api.Graves.Given;
import io.github.virtuouz.slop.graves.impl.GraveRecord.Handover;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** From a grave into a player's inventory. */
public final class Taking {
    private Taking() {}

    static boolean mayOpen(UUID player, UUID owner) {
        return player.equals(owner) || SlopGraves.CONFIG.get().openToAll();
    }

    /** A player used the grave in the world. */
    static void use(ServerPlayer player, UUID id) {
        GraveStore store = GraveStore.of(player.server);
        GraveRecord grave = store.find(id);
        if (grave == null || !grave.inWorld() || !player.isAlive() || Held.is(player)) {
            return;
        }
        if (!mayOpen(player.getUUID(), grave.owner())) {
            Words.bar(
                    player,
                    Words.text(
                                    "message.slop_graves.not_yours",
                                    "This grave belongs to %s.",
                                    grave.ownerName())
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        Given given = give(player, id);
        if (given == Given.ALL || given == Given.PART) {
            player.serverLevel()
                    .playSound(
                            null,
                            grave.pos().x,
                            grave.pos().y,
                            grave.pos().z,
                            SoundEvents.SOUL_ESCAPE.value(),
                            SoundSource.PLAYERS,
                            1,
                            0.8F);
        }
        if (given == Given.PART || given == Given.NOTHING) {
            Words.bar(
                    player,
                    Words.text(
                                    "message.slop_graves.full",
                                    "Your inventory is full. The rest stays in the grave.")
                            .withStyle(ChatFormatting.GRAY));
        }
    }

    public static Given give(ServerPlayer player, UUID id) {
        return give(player, id, null);
    }

    public static Given redeem(ServerPlayer player, UUID id, Runnable pay) {
        GraveRecord grave = GraveStore.of(player.server).find(id);
        return grave == null
                        || grave.state() != State.SAVED
                        || !grave.owner().equals(player.getUUID())
                ? Given.NOT_POSSIBLE
                : give(player, id, grave.paid() ? null : pay);
    }

    private static Given give(ServerPlayer player, UUID id, @Nullable Runnable pay) {
        GraveStore store = GraveStore.of(player.server);
        GraveRecord grave = store.find(id);
        if (grave == null
                || !grave.holds()
                || grave.state() == State.POPPING
                || !player.isAlive()
                || player.isSpectator()) {
            return Given.NOT_POSSIBLE;
        }
        // The payment first, as it may make room, and what is given must not fill its slots back.
        List<ItemStack> unpaid = pay == null ? null : pay(player, pay);
        if (pay != null && unpaid == null) {
            return Given.NOT_POSSIBLE;
        }
        Packing packed = Packing.into(player, grave.kept());
        if (packed.given().isEmpty() && grave.xp() == 0) {
            refund(player, unpaid);
            return Given.NOTHING;
        }
        long move = Moves.next(player);
        List<Handover> handovers = new ArrayList<>(grave.handovers());
        handovers.add(
                new Handover(player.getUUID(), move, packed.given(), grave.xp(), pay != null));
        Grave before = store.view(grave);
        GraveRecord now =
                grave.with(grave.state(), packed.left(), 0, handovers)
                        .paid(grave.paid() || pay != null);
        if (!store.put(now)) {
            refund(player, unpaid);
            return Given.NOT_POSSIBLE;
        }
        Step.TAKE_WRITTEN.reached();
        Compasses.makeWay(player, packed.slots());
        packed.apply(player);
        player.giveExperiencePoints(grave.xp());
        Moves.set(player, move);
        Step.TAKE_ON_PLAYER.reached();
        Moves.save(player);
        Step.TAKE_PLAYER_SAVED.reached();
        if (Moves.ownFileCounts(player)) {
            store.confirm(player.getUUID(), move);
        }
        Step.TAKE_DONE.reached();
        GraveRecord after = store.find(id);
        if (after != null && after.holds()) {
            return Given.PART;
        }
        store.bodies().remove(id);
        if (!packed.left().isEmpty()) {
            // Only what this game can't read is left.
            player.sendSystemMessage(
                    Words.text(
                            "message.slop_graves.unknown",
                            "Something in this grave can't be read. It stays there."));
        }
        Words.guarded(() ->
                GraveEvents.ENDED
                        .invoker()
                        .ended(player.server, before, GraveEvents.Ending.EMPTIED));
        return Given.ALL;
    }

    /** Takes the price. The inventory as it was before, or null if that failed. */
    @Nullable
    private static List<ItemStack> pay(ServerPlayer player, Runnable pay) {
        Inventory inventory = player.getInventory();
        List<ItemStack> before = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            before.add(inventory.getItem(i).copy());
        }
        try {
            pay.run();
        } catch (RuntimeException e) {
            SlopGraves.LOGGER.error("Another mod failed to take a payment", e);
            refund(player, before);
            return null;
        }
        return before;
    }

    private static void refund(ServerPlayer player, @Nullable List<ItemStack> before) {
        if (before != null) {
            for (int i = 0; i < before.size(); i++) {
                player.getInventory().setItem(i, before.get(i));
            }
        }
    }

    /**
     * What fits where, worked out before anything moves.
     *
     * @param worn what goes back into places of other mods
     * @param slots the whole inventory as it will be, null where nothing changes
     */
    record Packing(List<Kept> worn, ItemStack[] slots, List<Kept> given, List<Kept> left) {
        static Packing into(ServerPlayer player, List<Kept> kept) {
            List<Kept> worn = new ArrayList<>();
            List<Kept> others = new ArrayList<>();
            Set<ResourceLocation> taken = new HashSet<>();
            for (Kept one : kept) {
                boolean fits = !taken.contains(one.place()) && WornPlaces.takes(player, one);
                if (fits) {
                    taken.add(one.place());
                }
                (fits ? worn : others).add(one);
            }
            Inventory inventory = player.getInventory();
            ItemStack[] now = new ItemStack[inventory.getContainerSize()];
            for (int i = 0; i < now.length; i++) {
                // A compass to a grave gives its place back to what was there.
                ItemStack there = inventory.getItem(i);
                now[i] = CompassItem.is(there) ? ItemStack.EMPTY : there;
            }
            Packing rest = into(now, inventory.items.size(), others);
            List<Kept> given = new ArrayList<>(worn);
            given.addAll(rest.given);
            return new Packing(List.copyOf(worn), rest.slots, List.copyOf(given), rest.left);
        }

        /**
         * First everything goes back where it was, then the rest where there is room. The game's
         * own way to add items isn't used, as it destroys what doesn't fit in creative mode.
         *
         * @param ordinary how many slots take any item, the first ones
         */
        static Packing into(ItemStack[] now, int ordinary, List<Kept> kept) {
            ItemStack[] slots = new ItemStack[now.length];
            List<Kept> given = new ArrayList<>();
            List<Kept> homeless = new ArrayList<>();
            List<Kept> left = new ArrayList<>();
            for (Kept one : kept) {
                if (!one.known()) {
                    left.add(one);
                } else if (one.slot() >= 0
                        && one.slot() < now.length
                        && at(now, slots, one.slot()).isEmpty()) {
                    slots[one.slot()] = one.stack().copy();
                    given.add(one);
                } else {
                    homeless.add(one);
                }
            }
            for (Kept one : homeless) {
                ItemStack rest = one.stack().copy();
                for (int i = 0; i < ordinary && !rest.isEmpty(); i++) {
                    ItemStack there = at(now, slots, i);
                    int room = there.getMaxStackSize() - there.getCount();
                    if (room > 0 && ItemStack.isSameItemSameComponents(there, rest)) {
                        ItemStack more = there.copy();
                        int moved = Math.min(room, rest.getCount());
                        more.grow(moved);
                        rest.shrink(moved);
                        slots[i] = more;
                    }
                }
                for (int i = 0; i < ordinary && !rest.isEmpty(); i++) {
                    if (at(now, slots, i).isEmpty()) {
                        slots[i] = rest;
                        rest = ItemStack.EMPTY;
                    }
                }
                int moved = one.stack().getCount() - rest.getCount();
                if (moved > 0) {
                    given.add(one.with(one.stack().copyWithCount(moved)));
                }
                if (!rest.isEmpty()) {
                    left.add(one.with(rest));
                }
            }
            return new Packing(List.of(), slots, List.copyOf(given), List.copyOf(left));
        }

        private static ItemStack at(ItemStack[] now, @Nullable ItemStack[] slots, int i) {
            return slots[i] == null ? now[i] : slots[i];
        }

        void apply(ServerPlayer player) {
            worn.forEach(one -> WornPlaces.put(player, one));
            Inventory inventory = player.getInventory();
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] != null) {
                    inventory.setItem(i, slots[i]);
                }
            }
        }
    }
}
