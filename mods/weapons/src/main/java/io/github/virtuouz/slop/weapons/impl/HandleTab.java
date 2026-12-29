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

/**
 * The handles of our own weapons, at a bench: another one for a weapon, or the first one for a
 * loose blade, which makes it a weapon. The blade itself always stays what it is.
 */
record HandleTab() implements BenchTab {
    static final Component GEAR = Rework.line("gear");

    @Override
    public int order() {
        return 20;
    }

    @Override
    public Component name() {
        return Rework.line("handle");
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
                Joined.UNDRAWN,
                DataComponents.ATTRIBUTE_MODIFIERS,
                DataComponents.MAX_DAMAGE,
                DataComponents.ITEM_NAME);
    }

    @Override
    public boolean makes(ItemStack item, Item other) {
        return (other instanceof CastingWeapon
                        && (item.getItem() instanceof CastingWeapon
                                || item.getItem() instanceof LooseBlade))
                || other instanceof MeleeWeapon
                        && (item.getItem() instanceof MeleeWeapon
                                || item.getItem() instanceof LooseBlade);
    }

    @Override
    public boolean isFor(BenchView view) {
        // Loose limbs are strung, not given a handle: see StringTab.
        return Rework.kind(view.registries(), view.item())
                .filter(kind -> !kind.type().ranged())
                .isPresent();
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
        Optional<ResourceLocation> fitted = Rework.fitted(view.item(), Part.Slot.HANDLE);
        Optional<ResourceLocation> of =
                Rework.material(view.registries(), view.item(), view.material());
        return Rework.offered(view.registries(), view.item()).stream()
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
        return Rework.line(view.item().getItem() instanceof LooseBlade ? "join" : "swap");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        return Rework.offer(view, row);
    }

    private Component about(
            BenchView view, WeaponRegistries.Fitting fitting, Optional<ResourceLocation> of) {
        List<Component> lines = new ArrayList<>();
        Rework.becomes(view.registries(), view.item(), fitting.id())
                .map(Kinds.Kind::item)
                .filter(item -> !view.item().is(item))
                .ifPresent(item -> lines.add(Rework.becomesText(item)));
        lines.addAll(Rework.changes(view, fitting.id(), of));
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
