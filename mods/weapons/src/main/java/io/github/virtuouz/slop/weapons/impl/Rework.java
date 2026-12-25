package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.GemRules;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Swapping a weapon's blade or handle and setting its gems: what can be done, why not, and doing
 * it. Benches ask through {@link PartTab} and {@link WeaponGemTab}.
 *
 * <p>Only the part changes. The old one breaks, the weapon's material pays, and {@link
 * Weapons#refresh} works out the new numbers. A gem costs nothing but itself.
 */
public final class Rework {
    // So that shares may fill the limit exactly.
    private static final double ROUNDING = 1e-9;

    private Rework() {}

    /** The parts to offer for one end of this weapon, with the one it has. */
    public static List<WeaponRegistries.Fitting> offered(
            HolderLookup.Provider registries, ItemStack weapon, Part.Slot slot) {
        return WeaponRegistries.typeOf(registries, weapon.getItem())
                .map(type -> WeaponRegistries.fitting(registries, type, slot))
                .orElse(List.of());
    }

    /** The part the weapon has at this end. */
    public static Optional<ResourceLocation> fitted(ItemStack weapon, Part.Slot slot) {
        WeaponData data = Weapons.data(weapon);
        return slot == Part.Slot.BLADE ? data.blade() : data.handle();
    }

    /** The settings that count: the server's own, and in a player's game those it sent. */
    static Network.Settings settings(BenchView view) {
        return view.client() ? Network.shown() : Network.Settings.own();
    }

    /** Why nothing can be done to a weapon whose data can't be read. */
    static Optional<Component> damaged(ItemStack weapon) {
        WeaponComponent component = weapon.get(WeaponComponent.TYPE);
        // Its data is kept as it was, to be repaired by whoever broke it, so it isn't replaced.
        return component != null && component.data().isEmpty()
                ? refuse("damaged")
                : Optional.empty();
    }

    /** Why this weapon can't get this part, whatever is paid. */
    static Optional<Component> partRefusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ResourceLocation id,
            double maxShare) {
        Optional<Component> damaged = damaged(weapon);
        if (damaged.isPresent()) {
            return damaged;
        }
        Optional<WeaponType> type = WeaponRegistries.typeOf(registries, weapon.getItem());
        if (type.isEmpty()) {
            return refuse("no_weapon");
        }
        // A named weapon is its recipe. Gems are the player's own, so those can be set.
        if (Weapons.data(weapon).named().isPresent()) {
            return refuse("named");
        }
        Optional<Part> part = WeaponRegistries.get(registries, WeaponRegistries.PARTS, id);
        if (part.isEmpty()) {
            return refuse("unknown_part");
        }
        Part.Slot slot = part.get().slot();
        if (WeaponRegistries.fitting(registries, type.get(), slot).stream()
                .noneMatch(fitting -> fitting.id().equals(id))) {
            return refuse("does_not_fit", name(id), weapon.getItem().getDescription());
        }
        if (fitted(weapon, slot).equals(Optional.of(id))) {
            return refuse("already_fitted");
        }
        Part.Slot other = slot == Part.Slot.BLADE ? Part.Slot.HANDLE : Part.Slot.BLADE;
        double kept =
                fitted(weapon, other)
                        .flatMap(key ->
                                WeaponRegistries.get(registries, WeaponRegistries.PARTS, key))
                        .map(Part::share)
                        .orElse(0.0);
        // Over the limit the weapon would count as broken data.
        if (kept + part.get().share() > maxShare + ROUNDING) {
            return refuse("too_costly", name(id));
        }
        return Optional.empty();
    }

    /** Why what lies in the material slot doesn't pay for a swap. */
    public static Optional<Component> payRefusal(
            HolderLookup.Provider registries, ItemStack weapon, ItemStack payment) {
        Optional<Material> material = Weapons.material(registries, weapon);
        if (material.isEmpty()) {
            return refuse("no_material");
        }
        int cost = material.get().swapCost();
        if (cost == 0) {
            return Optional.empty();
        }
        Component wanted =
                WeaponItem.name("material", Weapons.data(weapon).material().orElseThrow(), true);
        if (!payment.isEmpty() && !material.get().repairs(payment)) {
            return refuse("wrong_material", payment.getHoverName(), wanted);
        }
        if (payment.getCount() < cost) {
            return refuse("needs_material", cost, wanted);
        }
        return Optional.empty();
    }

    private static Optional<Component> refusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ItemStack payment,
            ResourceLocation id,
            Network.Settings settings) {
        return partRefusal(registries, weapon, id, settings.maxShare())
                .or(() -> payRefusal(registries, weapon, payment));
    }

    /** Puts in a part that isn't refused, and says what it costs. */
    private static int fit(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ResourceLocation id,
            Network.Settings settings) {
        Part.Slot slot =
                WeaponRegistries.get(registries, WeaponRegistries.PARTS, id).orElseThrow().slot();
        int cost = Weapons.material(registries, weapon).orElseThrow().swapCost();
        weapon.set(
                WeaponComponent.TYPE, WeaponComponent.of(Weapons.data(weapon).withPart(slot, id)));
        Weapons.refresh(weapon, registries, settings);
        return cost;
    }

    /**
     * What a bench offers for this part.
     *
     * @param row the part's ID, as a player's game sent it
     */
    static BenchOffer offer(BenchView view, Part.Slot slot, String row) {
        HolderLookup.Provider registries = view.registries();
        Network.Settings settings = settings(view);
        ResourceLocation id = ResourceLocation.tryParse(row);
        if (id == null
                || WeaponRegistries.get(registries, WeaponRegistries.PARTS, id)
                        .filter(part -> part.slot() == slot)
                        .isEmpty()) {
            return new BenchOffer.Refused(line("unknown_part"));
        }
        Optional<Component> refusal =
                refusal(registries, view.item(), view.material(), id, settings);
        if (refusal.isPresent()) {
            return new BenchOffer.Refused(refusal.get());
        }
        Optional<ResourceLocation> old = fitted(view.item(), slot);
        ItemStack result = view.item().copy();
        int cost = fit(registries, result, id, settings);
        Component says =
                old.isEmpty()
                        ? line("ready.nothing")
                        : cost == 0
                                ? line("ready.free", name(old.get()))
                                : line(
                                        "ready",
                                        name(old.get()),
                                        cost,
                                        view.material().getHoverName());
        return new BenchOffer.Change(result, cost, 0, old, says, Optional.empty());
    }

    /**
     * Swaps the part and takes the payment, or does nothing and says why. Only for the server.
     *
     * @param weapon changed in place
     * @param payment shrunk by the cost
     */
    public static Optional<Component> swap(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ItemStack payment,
            ResourceLocation id) {
        Network.Settings settings = Network.Settings.own();
        Optional<Component> refusal = refusal(registries, weapon, payment, id, settings);
        if (refusal.isEmpty()) {
            payment.shrink(fit(registries, weapon, id, settings));
        }
        return refusal;
    }

    /**
     * Sets the gem and takes it from its stack, or does nothing and says why. A gem that was in the
     * slot breaks. Only for the server.
     *
     * @param weapon changed in place
     * @param gem shrunk by one
     * @param slot a slot that holds no gem fills the next free one
     */
    public static Optional<Component> setGem(
            HolderLookup.Provider registries, ItemStack weapon, ItemStack gem, int slot) {
        WeaponData data = Weapons.data(weapon);
        Optional<Component> refusal =
                damaged(weapon)
                        .or(() ->
                                GemRules.refusal(
                                        registries,
                                        data.gems(),
                                        Gems.slots(
                                                registries,
                                                weapon,
                                                WeaponConfig.file().get().gemsPerWeapon()),
                                        GearSlot.WEAPON,
                                        gem,
                                        slot));
        if (refusal.isEmpty()) {
            ResourceLocation id = Gear.gemOf(gem).orElseThrow();
            Weapons.write(weapon, data.withGems(GemRules.set(data.gems(), id, slot)));
            gem.shrink(1);
        }
        return refusal;
    }

    /** A part's name. */
    public static Component name(ResourceLocation part) {
        return WeaponItem.name("part", part, true);
    }

    private static Optional<Component> refuse(String why, Object... values) {
        return Optional.of(line(why, values));
    }

    static Component line(String key, Object... values) {
        return Component.translatable("workbench.slop_weapons." + key, values);
    }
}
