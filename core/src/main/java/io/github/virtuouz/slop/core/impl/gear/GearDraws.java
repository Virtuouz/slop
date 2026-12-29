package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import io.github.virtuouz.slop.core.api.unique.Unique.Kind;
import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.unique.UniqueDrops;
import io.github.virtuouz.slop.core.mixin.LootContextAccessor;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where items are made and found: asks every mod with a {@link GearDraw}. */
public final class GearDraws {
    private GearDraws() {}

    private static List<GearDraw> all() {
        return GearMods.all().stream().map(GearMod::draw).flatMap(Optional::stream).toList();
    }

    public static void draw(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        if (PlainUnique.id(stack).isPresent()) return;
        all().forEach(draw -> draw.draw(stack, source, registries, random));
    }

    public static void roll(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        if (PlainUnique.id(stack).isPresent()) return;
        all().forEach(draw -> draw.roll(stack, source, registries, random));
    }

    /** Whether a table of this kind fills chests and their like. */
    private static boolean fillsChests(LootContextParamSet kind) {
        return kind == LootContextParamSets.CHEST
                || kind == LootContextParamSets.VAULT
                || kind == LootContextParamSets.ARCHAEOLOGY;
    }

    /**
     * What takes a loot table's items, drawing for each on the way. Only chests and their like,
     * fishing and entities count: block drops and equipment are items that exist or aren't found.
     *
     * @param param what the table is asked with
     */
    public static Consumer<ItemStack> found(
            Consumer<ItemStack> consumer,
            LootTable table,
            ServerLevel level,
            Function<LootContextParam<?>, @Nullable Object> param) {
        LootContextParamSet kind = table.getParamSet();
        GearSource from;
        if (fillsChests(kind)) {
            var site = site(table, level, param);
            if (kind == LootContextParamSets.CHEST) {
                var id = site.table();
                if (id != null)
                    UniqueDrops.draw(level, Kind.CHEST, id, level.getRandom()).forEach(consumer);
            }
            if (Fortune.isProvided()) {
                return fortunate(consumer, site);
            }
            from = GearSource.CHEST;
        } else if (kind == LootContextParamSets.FISHING) {
            from = GearSource.FISHING;
        } else if (kind == LootContextParamSets.ENTITY
                && param.apply(LootContextParams.THIS_ENTITY) instanceof LivingEntity mob) {
            from = GearSource.of(mob);
        } else {
            return consumer;
        }
        return stack -> {
            // Not the table's own random numbers, so what else it gives stays the same.
            draw(stack, from, level.registryAccess(), level.getRandom());
            consumer.accept(stack);
        };
    }

    private static Consumer<ItemStack> fortunate(Consumer<ItemStack> consumer, Fortune.Site site) {
        ServerLevel level = site.level();
        Optional<Fortune.Finds> finds = Fortune.finds(site);
        return stack -> {
            ItemStack given = stack;
            if (finds.isEmpty()) {
                draw(stack, GearSource.CHEST, level.registryAccess(), level.getRandom());
            } else if (!hasRoll(stack)) {
                Fortune.Finds asked = finds.get();
                given = Guard.get(asked, () -> asked.find(stack, level.getRandom()), stack);
            }
            consumer.accept(given);
        };
    }

    private static Fortune.Site site(
            LootTable table,
            ServerLevel level,
            Function<LootContextParam<?>, @Nullable Object> param) {
        return new Fortune.Site(
                level,
                param.apply(LootContextParams.ORIGIN) instanceof Vec3 origin ? origin : null,
                param.apply(LootContextParams.THIS_ENTITY) instanceof Entity opener ? opener : null,
                level.getServer()
                        .reloadableRegistries()
                        .get()
                        .registryOrThrow(Registries.LOOT_TABLE)
                        .getKey(table));
    }

    /**
     * What a loot function asks for from a gear mod. In a chest, a mod may let that follow the
     * players, within what the file allows.
     */
    static Optional<ScoreRange> asked(
            LootContext context, GearSource source, Optional<ScoreRange> score) {
        if (source != GearSource.CHEST || !Fortune.isProvided()) {
            return score;
        }
        // The table that was opened, not one inside it.
        for (LootContext.VisitedEntry<?> visited :
                ((LootContextAccessor) context).slopCore$visited()) {
            if (visited.value() instanceof LootTable table) {
                if (!fillsChests(table.getParamSet())) {
                    return score;
                }
                Optional<Fortune.Finds> finds =
                        Fortune.finds(site(table, context.getLevel(), context::getParamOrNull));
                return finds.isEmpty()
                        ? score
                        : Guard.get(
                                finds.get(),
                                () ->
                                        Optional.of(
                                                finds.get()
                                                        .score(
                                                                score,
                                                                context.getLevel().getRandom())),
                                score);
            }
        }
        return score;
    }

    /** What a mob carried since it came, falling from it. */
    public static void dropped(Mob mob, ItemStack stack) {
        if (Occupations.of(mob).isPresent()) {
            // Drawn when it got the occupation, and it drops what everybody has seen on it.
            return;
        }
        draw(stack, GearSource.of(mob), mob.registryAccess(), mob.getRandom());
    }

    /** A crafting result on its way out of the grid or the crafter. */
    public static void crafted(
            ItemStack stack,
            Iterable<ItemStack> inputs,
            HolderLookup.Provider registries,
            RandomSource random) {
        for (GearDraw draw : all()) {
            boolean fromGear = false;
            for (ItemStack input : inputs) {
                fromGear |= !input.isEmpty() && draw.isGear(input);
            }
            if (!fromGear) {
                draw.draw(stack, GearSource.CRAFTED, registries, random);
            }
        }
    }

    /** A player is taking what lies in a result slot. */
    public static void taken(
            Player player, Slot slot, ItemStack stack, Iterable<ItemStack> inputs) {
        if (player.level().isClientSide()) {
            return;
        }
        if (slot instanceof ResultSlot) {
            crafted(stack, inputs, player.registryAccess(), player.getRandom());
        } else if (slot instanceof MerchantResultSlot) {
            draw(stack, GearSource.TRADE, player.registryAccess(), player.getRandom());
        }
    }

    /** Whether combining this item into another would lose what was rolled on it. */
    public static boolean hasRoll(ItemStack stack) {
        return !stack.isEmpty()
                && (PlainUnique.id(stack).isPresent()
                        || GearMods.all().stream().anyMatch(mod -> mod.hasRoll(stack)));
    }
}
