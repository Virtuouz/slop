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

/** At a bench: a lining is sewn into a piece. {@link Refit} has the rules. */
final class LiningTab implements BenchTab {
    @Override
    public int order() {
        return 20;
    }

    @Override
    public Component name() {
        return Refit.text("lining.tab");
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
    public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return Refit.isMaterial(registries, stack);
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        Optional<ResourceLocation> now = ShellArmor.fit(view.item()).lining();
        return Refit.linings(view.registries()).stream()
                .map(id ->
                        new BenchRow(
                                id.toString(),
                                Refit.lining(id),
                                Refit.about(view.registries(), id),
                                now.equals(Optional.of(id)),
                                Refit.refusal(view.registries(), view.item(), id)))
                .toList();
    }

    @Override
    public Component prompt(BenchView view) {
        return Refit.text("lining.prompt");
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        return Refit.text("lining.action");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        ResourceLocation id = ResourceLocation.tryParse(row);
        if (id == null) {
            return new BenchOffer.Refused(Refit.text("lining.unknown"));
        }
        return switch (Refit.lining(view.registries(), view.item(), view.material(), id)) {
            case Refit.Refused refused -> new BenchOffer.Refused(refused.why());
            case Refit.Change change ->
                    new BenchOffer.Change(
                            change.item(),
                            change.cost(),
                            0,
                            change.breaks(),
                            change.says(),
                            Optional.empty());
        };
    }
}
