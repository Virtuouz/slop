package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorSettings;
import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * At a bench: a piece that belongs to no set gets another cut, made of what pays for it. {@link
 * Refit} has the rules. The tab is there only with the setting {@code free_pieces}.
 */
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
        return new BenchChanges(
                Set.of(
                        Fit.TYPE,
                        Shells.LEVEL,
                        DataComponents.MAX_DAMAGE,
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        DataComponents.FIRE_RESISTANT),
                Set.of(ArmorRoll.KEY));
    }

    @Override
    public boolean isFor(BenchView view) {
        ArmorConfig config =
                view.client() ? ArmorSettings.shown().config() : ArmorConfig.file().get();
        return config.freePieces()
                && Refit.isFor(view.item())
                && ShellArmor.fit(view.item()).parts().isPresent();
    }

    @Override
    public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return ArmorSettings.shown().config().freePieces()
                && Refit.materialOf(registries, stack, Optional.empty()).isPresent();
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        Optional<ResourceLocation> now = ShellArmor.fit(view.item()).parts().map(Fit.Parts::cut);
        return Refit.cuts(view.registries()).stream()
                .map(id ->
                        new BenchRow(
                                id.toString(),
                                Refit.cut(id),
                                Refit.aboutCut(
                                        view.registries(),
                                        view.item(),
                                        view.material(),
                                        id,
                                        ArmorSettings.shown().engine()),
                                now.equals(Optional.of(id)),
                                Refit.shellRefusal(
                                        view.registries(), view.item(), view.material(), id)))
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
        ResourceLocation id = ResourceLocation.tryParse(row);
        return id == null
                ? new BenchOffer.Refused(Refit.text("cut.unknown"))
                : Refit.shell(view.registries(), view.item(), view.material(), id).offer();
    }
}
