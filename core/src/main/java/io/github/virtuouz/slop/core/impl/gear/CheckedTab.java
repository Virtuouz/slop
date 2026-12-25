package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * A mod's tab, whose mistakes neither crash the game nor cost a player anything: it refuses then,
 * and the log says so once.
 */
final class CheckedTab implements BenchTab {
    private static final Component FAILED = Component.translatable("workbench.slop_weapons.failed");

    private final ResourceLocation id;
    private final BenchTab tab;
    private final BenchChanges changes;
    // The server and the player's game both ask.
    private volatile boolean logged;

    CheckedTab(ResourceLocation id, BenchTab tab) {
        this.id = id;
        this.tab = tab;
        this.changes = tab.changes();
    }

    // A LinkageError is a mod made for another version of something.
    private <T> T ask(Supplier<T> question, T otherwise) {
        try {
            return Objects.requireNonNull(question.get());
        } catch (RuntimeException | LinkageError e) {
            log("it failed", e);
            return otherwise;
        }
    }

    private void log(String what, Throwable cause) {
        if (!logged) {
            logged = true;
            SlopCore.LOGGER.error("Bench tab {} has a mistake: {}", id, what, cause);
        }
    }

    @Override
    public int order() {
        return ask(tab::order, Integer.MAX_VALUE);
    }

    @Override
    public Component name() {
        return ask(tab::name, Component.literal(id.toString()));
    }

    @Override
    public Component gear() {
        return ask(tab::gear, Component.literal(id.toString()));
    }

    @Override
    public BenchChanges changes() {
        return changes;
    }

    @Override
    public boolean makes(ItemStack item, Item other) {
        return ask(() -> tab.makes(item, other), false);
    }

    @Override
    public boolean isFor(BenchView view) {
        return ask(() -> tab.isFor(view), false);
    }

    @Override
    public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return ask(() -> tab.takesMaterial(registries, stack), false);
    }

    @Override
    public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return ask(() -> tab.takesPart(registries, stack), false);
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        return ask(() -> List.copyOf(tab.rows(view)), List.of());
    }

    @Override
    public Component prompt(BenchView view) {
        return ask(() -> tab.prompt(view), FAILED);
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        return ask(() -> tab.action(view, row), Component.empty());
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        // Compared with these afterwards, even if the tab changes what it was given.
        ItemStack item = view.item().copy();
        int materials = view.material().getCount();
        int parts = view.part().getCount();
        BenchOffer offer = ask(() -> tab.offer(view, row), new BenchOffer.Refused(FAILED));
        if (!(offer instanceof BenchOffer.Change change)) {
            return offer;
        }
        String mistake = ask(() -> mistake(item, materials, parts, change), "it can't be read");
        if (mistake.isEmpty()) {
            return offer;
        }
        log(mistake, null);
        return new BenchOffer.Refused(FAILED);
    }

    /** What a tab must never offer, or nothing. */
    private String mistake(ItemStack item, int materials, int parts, BenchOffer.Change change) {
        ItemStack result = change.result();
        boolean other = !result.is(item.getItem());
        if (result.getCount() != 1 || other && !tab.makes(item.copy(), result.getItem())) {
            return "it makes " + result + " of " + item;
        }
        if (change.materials() < 0
                || change.parts() < 0
                || materials < change.materials()
                || parts < change.parts()) {
            return "it takes more than there is";
        }
        Set<DataComponentType<?>> all = new HashSet<>(item.getComponents().keySet());
        all.addAll(result.getComponents().keySet());
        for (DataComponentType<?> type : all) {
            if (!changes.components().contains(type)
                    && !same(type, item, result)
                    && !(other && isTheItems(type, item, result))) {
                return "it changes " + type + ", which it doesn't say";
            }
        }
        return "";
    }

    /** Whether another item differs in this by itself, and not by what was on the stack. */
    private static boolean isTheItems(DataComponentType<?> type, ItemStack item, ItemStack result) {
        return !Benches.KEPT.contains(type)
                && item.getComponentsPatch().get(type) == null
                && result.getComponentsPatch().get(type) == null;
    }

    private boolean same(DataComponentType<?> type, ItemStack item, ItemStack result) {
        if (type == DataComponents.CUSTOM_DATA) {
            return customData(item).equals(customData(result));
        }
        return Objects.equals(item.get(type), result.get(type));
    }

    /** What the tab has no say in: other mods keep theirs in the same place. */
    private CompoundTag customData(ItemStack stack) {
        CompoundTag tag =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        changes.customData().forEach(tag::remove);
        return tag;
    }
}
