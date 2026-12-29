package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Lets the game and other mods drop everything at a death as they always do, but catches it on its
 * way into the world. So whatever they add, change or keep back is right by itself.
 */
public final class Deaths {
    private static final class Catch {
        final ServerPlayer player;
        final List<ItemEntity> items = new ArrayList<>();
        int xp;

        Catch(ServerPlayer player) {
            this.player = player;
        }
    }

    @Nullable private static Catch now;

    private Deaths() {}

    /** Around everything a player drops at death. */
    public static void drop(ServerPlayer player, ServerLevel level, Runnable drops) {
        LostItems.death(player, null);
        if (!SlopGraves.CONFIG.get().enabled()
                || level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)
                || player instanceof FakePlayer) {
            drops.run();
            return;
        }
        Catch outer = now;
        Catch own = new Catch(player);
        List<Kept> before = new ArrayList<>();
        now = own;
        try {
            // The game drops what is on the cursor and in the crafting grid only once the screen
            // closes, which would be too late.
            player.closeContainer();
            Compasses.keepOut(player);
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.isEmpty()) {
                    before.add(new Kept(i, stack));
                }
            }
            before.addAll(WornPlaces.of(player));
            drops.run();
        } finally {
            now = outer;
            bury(player, level, own, before);
        }
    }

    /** Whether this item is caught instead of appearing in the world. */
    public static boolean caught(ServerLevel level, Entity entity) {
        if (now == null
                || !(entity instanceof ItemEntity item)
                || !level.getServer().isSameThread()) {
            return false;
        }
        now.items.add(item);
        return true;
    }

    /** Whether this experience is. */
    public static boolean caught(Entity from, int xp) {
        if (now == null || now.player != from) {
            return false;
        }
        now.xp += xp;
        return true;
    }

    private static void bury(
            ServerPlayer player, ServerLevel level, Catch caught, List<Kept> before) {
        GraveStore store = GraveStore.of(level.getServer());
        List<Kept> kept = new ArrayList<>();
        List<ItemEntity> buried = new ArrayList<>();
        for (ItemEntity item : caught.items) {
            // A mod may have taken it back after it dropped.
            ItemStack stack = item.isRemoved() ? ItemStack.EMPTY : item.getItem();
            if (stack.isEmpty()) {
                continue;
            }
            if (Kept.canBeSaved(stack, store.ops())) {
                kept.add(origin(stack, before).with(stack.copy()));
                buried.add(item);
            } else {
                SlopGraves.LOGGER.warn("{} can't be saved and drops as usual", stack);
                level.addFreshEntity(item);
            }
        }
        if (kept.isEmpty() && caught.xp <= 0) {
            return;
        }
        if (!begin(store, player, level, kept, caught.xp)) {
            buried.forEach(level::addFreshEntity);
            ExperienceOrb.award(level, player.position(), caught.xp);
        }
    }

    /** Where a stack was before, each place only once. */
    private static Kept origin(ItemStack stack, List<Kept> before) {
        Kept found = null;
        for (Kept one : before) {
            if (one.stack() == stack) {
                found = one;
                break;
            }
            if (found == null && ItemStack.matches(one.stack(), stack)) {
                found = one;
            }
        }
        if (found == null) {
            return new Kept(Kept.NO_SLOT, stack);
        }
        before.remove(found);
        return found;
    }

    private static boolean begin(
            GraveStore store, ServerPlayer player, ServerLevel level, List<Kept> kept, int xp) {
        long move = Moves.next(player);
        GraveRecord grave;
        try {
            grave = dig(store, player, level, kept, xp, move);
        } catch (RuntimeException e) {
            // Nothing has happened yet, and the items must not go down with a mistake.
            SlopGraves.LOGGER.error("No grave for {}", player.getScoreboardName(), e);
            return false;
        }
        if (!store.put(grave)) {
            return false;
        }
        Step.DEATH_WRITTEN.reached();
        Moves.set(player, move);
        LostItems.death(player, grave.id());
        Step.DEATH_ON_PLAYER.reached();
        Moves.save(player);
        if (Moves.ownFileCounts(player)) {
            store.confirm(player.getUUID(), move);
        }
        Step.DEATH_DONE.reached();
        GraveRecord begun = grave;
        Words.guarded(
                () -> GraveEvents.BEGUN.invoker().begun(level.getServer(), store.view(begun)));
        return true;
    }

    private static GraveRecord dig(
            GraveStore store,
            ServerPlayer player,
            ServerLevel level,
            List<Kept> kept,
            int xp,
            long move) {
        List<Vec3> others =
                store.all().stream()
                        .filter(one -> one.inWorld() && one.level() == level.dimension())
                        .map(GraveRecord::pos)
                        .toList();
        return new GraveRecord(
                UUID.randomUUID(),
                player.getUUID(),
                player.getScoreboardName(),
                move,
                level.dimension(),
                Places.find(level, player.position(), Ground.last(player, level), others),
                player.getCombatTracker().getDeathMessage(),
                System.currentTimeMillis(),
                SlopGraves.CONFIG.get().ticks(),
                State.STANDING,
                List.copyOf(kept),
                Math.max(0, xp),
                List.of(),
                0,
                false,
                false);
    }
}
