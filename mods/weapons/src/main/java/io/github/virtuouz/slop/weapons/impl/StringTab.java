package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchRow;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Loose limbs at a bench: a grip, a string and what wraps the grip make them a bow. What the two cost
 * is said by the kind of bow. A strung bow keeps its limbs, and no tab offers it others.
 */
record StringTab() implements BenchTab {
    @Override
    public int order() {
        return 20;
    }

    @Override
    public Component name() {
        return Rework.line("string_tab");
    }

    @Override
    public Component gear() {
        return HandleTab.GEAR;
    }

    @Override
    public BenchChanges changes() {
        return new HandleTab().changes();
    }

    @Override
    public boolean makes(ItemStack item, Item other) {
        return item.getItem() instanceof LooseBlade && other instanceof DrawnBow;
    }

    @Override
    public boolean isFor(BenchView view) {
        return kind(view).isPresent();
    }

    @Override
    public boolean takesMaterial(HolderLookup.Provider registries, ItemStack stack) {
        return anyTakes(registries, stack, WeaponType.Stringing::cord);
    }

    @Override
    public boolean takesPart(HolderLookup.Provider registries, ItemStack stack) {
        return anyTakes(registries, stack, WeaponType.Stringing::wrap);
    }

    @Override
    public List<BenchRow> rows(BenchView view) {
        Optional<Kinds.Kind> kind = kind(view);
        return kind.stream()
                .flatMap(of -> of.parts(of.type().mount()).stream())
                .map(grip ->
                        new BenchRow(
                                grip.id().toString(),
                                Rework.name(grip.id()),
                                Component.empty(),
                                false,
                                offer(view, grip.id().toString()) instanceof BenchOffer.Refused no
                                        ? Optional.of(no.why())
                                        : Optional.empty()))
                .toList();
    }

    @Override
    public Component prompt(BenchView view) {
        return Rework.line("pick_grip");
    }

    @Override
    public Component action(BenchView view, Optional<String> row) {
        return Rework.line("string");
    }

    @Override
    public BenchOffer offer(BenchView view, String row) {
        HolderLookup.Provider registries = view.registries();
        Network.Settings settings = Rework.settings(view);
        ItemStack limbs = view.item();
        ResourceLocation grip = ResourceLocation.tryParse(row);
        Optional<Kinds.Kind> kind = kind(view);
        if (grip == null || kind.isEmpty() || !kind.get().takes(kind.get().type().mount(), grip)) {
            return new BenchOffer.Refused(Rework.line("unknown_part"));
        }
        Optional<Component> damaged = Rework.damaged(limbs);
        if (damaged.isPresent()) {
            return new BenchOffer.Refused(damaged.get());
        }
        // Without a material a bow has no durability to work out.
        if (Weapons.material(registries, limbs).isEmpty()) {
            return new BenchOffer.Refused(Rework.line("no_material"));
        }
        WeaponType.Stringing cost = kind.get().type().stringing().orElseThrow();
        Optional<Component> missed =
                missing(cost.cord(), view.material(), "needs_cord")
                        .or(() -> missing(cost.wrap(), view.part(), "needs_wrap"));
        if (missed.isPresent()) {
            return new BenchOffer.Refused(missed.get());
        }

        Item item = kind.get().item();
        ItemStack bow = limbs.transmuteCopy(item);
        // The grip is of no material of its own, as on a bow that was made whole.
        bow.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(Weapons.data(limbs).withHandle(grip, Optional.empty())));
        Joined.mark(bow);
        Weapons.refresh(bow, registries, settings);
        Component says =
                Component.empty()
                        .append(taken(cost.cord(), view.material()))
                        .append("\n")
                        .append(taken(cost.wrap(), view.part()));
        if (settings.joinedRolls() && bow.has(Joined.UNDRAWN)) {
            says = Component.empty().append(says).append("\n").append(Rework.line("may_roll"));
        }
        return new BenchOffer.Change(
                bow,
                cost.cord().count(),
                cost.wrap().count(),
                Optional.empty(),
                says,
                Optional.empty());
    }

    private static Component taken(WeaponType.Cost cost, ItemStack from) {
        return Rework.line("takes", cost.count(), from.getHoverName());
    }

    private static Optional<Component> missing(WeaponType.Cost cost, ItemStack slot, String why) {
        if (cost.ingredient().test(slot) && slot.getCount() >= cost.count()) {
            return Optional.empty();
        }
        ItemStack[] examples = cost.ingredient().getItems();
        Component what = examples.length == 0 ? Component.empty() : examples[0].getHoverName();
        return Optional.of(Rework.line(why, cost.count(), what));
    }

    /** The kind that loose limbs make here; strung bows and blades make none. */
    private static Optional<Kinds.Kind> kind(BenchView view) {
        return LooseBlade.kind(view.registries(), view.item())
                .filter(kind -> kind.type().stringing().isPresent());
    }

    private static boolean anyTakes(
            HolderLookup.Provider registries,
            ItemStack stack,
            Function<WeaponType.Stringing, WeaponType.Cost> which) {
        return registries.lookup(WeaponRegistries.TYPES).stream()
                .flatMap(lookup -> lookup.listElements())
                .flatMap(holder -> holder.value().value().stream())
                .flatMap(type -> type.stringing().stream())
                .anyMatch(stringing -> which.apply(stringing).ingredient().test(stack));
    }
}
