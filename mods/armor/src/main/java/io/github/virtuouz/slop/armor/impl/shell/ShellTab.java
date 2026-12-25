package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** At a bench: the shell of another piece goes onto this one. {@link Refit} has the rules. */
final class ShellTab implements BenchTab {
    @Override
    public int order() {
        return 10;
    }

    @Override
    public Component name() {
        return Refit.text("shell.tab");
    }

    @Override
    public Component gear() {
        return Refit.text("gear");
    }

    @Override
    public BenchChanges changes() {
        return BenchChanges.components(Fit.TYPE);
    }

    @Override
    public boolean isFor(BenchView view) {
        return Refit.isFor(view.item());
    }

    @Override
    public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return Refit.isFor(stack);
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        ResourceLocation now = ShellArmor.fit(view.item()).shell();
        return Shells.ids(view.registries(), Shells.SHELLS).stream()
                .map(id ->
                        new BenchRow(
                                id.toString(),
                                Refit.name(id),
                                Component.empty(),
                                id.equals(now),
                                id.equals(now)
                                        ? Optional.of(Refit.text("shell.same", Refit.name(id)))
                                        : Optional.empty()))
                .toList();
    }

    @Override
    public Component prompt(BenchView view) {
        return Refit.text("shell.prompt");
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        return Refit.text("shell.action");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        return switch (Refit.shell(view.registries(), view.item(), view.part())) {
            case Refit.Refused refused -> new BenchOffer.Refused(refused.why());
            case Refit.Change change -> {
                ResourceLocation next = ShellArmor.fit(view.part()).shell();
                ResourceLocation chosen = ResourceLocation.tryParse(row);
                yield next.equals(chosen)
                        ? new BenchOffer.Change(
                                change.item(),
                                0,
                                change.cost(),
                                change.breaks(),
                                change.says(),
                                change.warning())
                        : new BenchOffer.Refused(
                                chosen == null
                                        ? Refit.text("shell.unknown")
                                        : Refit.text(
                                                "shell.other",
                                                view.part().getHoverName(),
                                                Refit.name(next),
                                                Refit.name(chosen)));
            }
        };
    }
}
