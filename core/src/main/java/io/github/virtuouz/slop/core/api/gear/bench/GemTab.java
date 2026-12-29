package io.github.virtuouz.slop.core.api.gear.bench;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.impl.gear.GearMods;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** The gems of one kind of gear: a mod only says where they are stored. */
public abstract class GemTab implements BenchTab {
    /**
     * @param kind what the item is, for which gems fit
     * @param set the gems in it, in order
     * @param slots how many gem slots it has
     * @param refusal why no gem can be set at all, whatever its slots
     */
    public record Gems(
            GearSlot kind, List<ResourceLocation> set, int slots, Optional<Component> refusal) {}

    /** The item's gems, or empty if this tab isn't for it. */
    protected abstract Optional<Gems> gems(BenchView view);

    /** A copy of the item with these gems, and else as it was. */
    protected abstract ItemStack with(BenchView view, List<ResourceLocation> gems);

    @Override
    public int order() {
        return 30;
    }

    @Override
    public Component name() {
        return GemRules.line("gems");
    }

    @Override
    public boolean isFor(BenchView view) {
        return gems(view).isPresent();
    }

    @Override
    public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return Gear.gemOf(stack).isPresent();
    }

    /** The slots, and any gem beyond them. */
    @Override
    public List<BenchRow> rows(BenchView view) {
        List<BenchRow> rows = new ArrayList<>();
        gems(view)
                .ifPresent(gems -> {
                    for (int i = 0; i < Math.max(gems.slots(), gems.set().size()); i++) {
                        rows.add(row(view.registries(), i, at(gems, i)));
                    }
                });
        return rows;
    }

    private static BenchRow row(
            HolderLookup.Provider registries, int slot, Optional<ResourceLocation> gem) {
        Component name =
                gem.map(id -> GemRules.line("gem.full", slot + 1, GearTooltip.gemName(id)))
                        .orElseGet(() -> GemRules.line("gem.empty", slot + 1));
        Component about = gem.map(id -> about(registries, id)).orElse(Component.empty());
        return new BenchRow(Integer.toString(slot), name, about, false, Optional.empty());
    }

    private static Component about(HolderLookup.Provider registries, ResourceLocation id) {
        MutableComponent about = Component.empty();
        Gear.gem(registries, id)
                .ifPresent(gem -> {
                    List<Component> lines = gem.behavior().describe();
                    for (int i = 0; i < lines.size(); i++) {
                        about.append(i == 0 ? "" : "\n").append(lines.get(i));
                    }
                });
        return about;
    }

    private static Optional<ResourceLocation> at(Gems gems, int slot) {
        return slot >= 0 && slot < gems.set().size()
                ? Optional.of(gems.set().get(slot))
                : Optional.empty();
    }

    @Override
    public Component prompt(BenchView view) {
        return GemRules.line(rows(view).isEmpty() ? "gem.no_gem_slot" : "gem.pick");
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        boolean full =
                row.flatMap(id -> gems(view).flatMap(gems -> at(gems, slot(id)))).isPresent();
        return GemRules.line(full ? "break" : "set");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        Optional<Gems> found = gems(view);
        if (found.isEmpty()) {
            return new BenchOffer.Refused(GemRules.line("gem.no_gem_slot"));
        }
        Gems gems = found.get();
        int slot = slot(row);
        Optional<Component> refusal =
                gems.refusal()
                        .or(() ->
                                GemRules.refusal(
                                        view.registries(),
                                        gems.set(),
                                        gems.slots(),
                                        gems.kind(),
                                        view.part(),
                                        slot));
        if (refusal.isPresent()) {
            return new BenchOffer.Refused(refusal.get());
        }
        ResourceLocation gem = Gear.gemOf(view.part()).orElseThrow();
        Optional<ResourceLocation> old = at(gems, slot);
        Component name = view.part().getHoverName();
        return new BenchOffer.Change(
                with(view, GemRules.set(gems.set(), gem, slot)),
                0,
                1,
                old,
                old.map(id -> GemRules.line("gem.breaks", GearTooltip.gemName(id)))
                        .orElseGet(() -> GemRules.line("gem.ready", name)),
                old.map(id -> GemRules.line("gem.breaks.about", GearTooltip.gemName(id), name)));
    }

    final ItemStack fill(
            BenchView view, Gems gems, RandomSource random, double chance, double ceiling) {
        ItemStack result = view.item();
        if (gems.refusal().isPresent() || gems.set().size() >= gems.slots()) {
            return result;
        }
        List<ResourceLocation> set = new ArrayList<>(gems.set());
        for (int i = set.size(); i < gems.slots(); i++) {
            if (random.nextDouble() >= chance) {
                continue;
            }
            var choices =
                    GearMods.all().stream()
                            .flatMap(mod -> mod.gems().stream())
                            .flatMap(key -> GearRolls.all(view.registries(), key).stream())
                            .filter(entry ->
                                    entry.value().slots().contains(gems.kind())
                                            && !set.contains(entry.id()))
                            .toList();
            var drawn = GearRolls.pick(choices, entry -> entry.value().weight(), random);
            if (drawn.isEmpty()) {
                break;
            }
            set.add(drawn.get().id());
            ItemStack next = with(view, List.copyOf(set));
            if (Gear.score(next, view.registries()).orElse(0) > ceiling) {
                break;
            }
            result = next;
        }
        return result;
    }

    private static int slot(String row) {
        try {
            return Integer.parseInt(row);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
