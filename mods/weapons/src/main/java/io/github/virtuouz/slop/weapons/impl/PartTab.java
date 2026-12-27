package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The blades or the handles of our own weapons, at a bench. */
record PartTab(Part.Slot slot) implements BenchTab {
    static final Component GEAR = Rework.line("gear");

    @Override
    public int order() {
        return slot == Part.Slot.BLADE ? 10 : 20;
    }

    @Override
    public Component name() {
        return Rework.line(slot == Part.Slot.BLADE ? "blade" : "handle");
    }

    @Override
    public Component gear() {
        return GEAR;
    }

    /** The part, and what is worked out from it. */
    @Override
    public BenchChanges changes() {
        return BenchChanges.components(
                WeaponComponent.TYPE,
                DataComponents.ATTRIBUTE_MODIFIERS,
                DataComponents.MAX_DAMAGE,
                DataComponents.ITEM_NAME);
    }

    @Override
    public boolean makes(ItemStack item, Item other) {
        return item.getItem() instanceof MeleeWeapon && other instanceof MeleeWeapon;
    }

    @Override
    public boolean isFor(BenchView view) {
        return Rework.kind(view.registries(), view.item()).isPresent();
    }

    @Override
    public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return registries.lookup(WeaponRegistries.MATERIALS).stream()
                .flatMap(lookup -> lookup.listElements())
                .flatMap(holder -> holder.value().value().stream())
                .anyMatch(material -> material.repairs(stack));
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        Optional<ResourceLocation> fitted = Rework.fitted(view.item(), slot);
        Optional<ResourceLocation> of =
                Rework.material(view.registries(), view.item(), slot, view.material());
        return Rework.offered(view.registries(), view.item(), slot).stream()
                .map(part -> {
                    Optional<Component> refusal =
                            Rework.partRefusal(
                                    view.registries(),
                                    view.item(),
                                    part.id(),
                                    of,
                                    Rework.settings(view).maxShare());
                    return new BenchRow(
                            part.id().toString(),
                            Rework.name(part.id()),
                            // What can't be done changes no numbers.
                            refusal.isEmpty() ? about(view, part, of) : Component.empty(),
                            fitted.equals(Optional.of(part.id())),
                            refusal);
                })
                .toList();
    }

    @Override
    public Component prompt(BenchView view) {
        return Rework.line("pick");
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        return Rework.line("swap");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        return Rework.offer(view, slot, row);
    }

    private Component about(
            BenchView view, WeaponRegistries.Fitting fitting, Optional<ResourceLocation> of) {
        List<Component> lines = new ArrayList<>();
        Rework.becomes(view.registries(), view.item(), slot, fitting.id())
                .map(Kinds.Kind::item)
                .filter(item -> !view.item().is(item))
                .ifPresent(item -> lines.add(Rework.line("becomes", item.getDescription())));
        lines.addAll(Rework.changes(view, slot, fitting.id(), of));
        if (lines.isEmpty() && of.isPresent()) {
            lines.add(Rework.line("unchanged"));
        }
        MutableComponent about = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            about.append(i == 0 ? "" : "\n").append(lines.get(i));
        }
        return about;
    }
}
