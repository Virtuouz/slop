package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Swapping a weapon's blade or handle and setting its gems: what can be done, why not, and doing
 * it. The server and the screen ask the same questions, and only the server acts on the answers.
 *
 * <p>Only the part changes. The old one breaks, the weapon's material pays, and {@link
 * Weapons#refresh} works out the new numbers. A gem costs nothing but itself.
 */
public final class Rework {
    // So that shares may fill the limit exactly.
    private static final double ROUNDING = 1e-9;

    private Rework() {}

    /**
     * Every part there is, in the same order for the server and the player. A part's place in this
     * list is what the screen sends.
     */
    public static List<ResourceLocation> parts(HolderLookup.Provider registries) {
        return registries.lookup(WeaponRegistries.PARTS).stream()
                .flatMap(lookup -> lookup.listElementIds())
                .map(key -> key.location())
                .sorted()
                .toList();
    }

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

    /** How many items of its material a swap takes, if the weapon has a known material. */
    public static Optional<Integer> cost(HolderLookup.Provider registries, ItemStack weapon) {
        return Weapons.material(registries, weapon).map(Material::swapCost);
    }

    /** Why this weapon can't get this part, whatever is paid, with the server's settings. */
    public static Optional<Component> shownPartRefusal(
            HolderLookup.Provider registries, ItemStack weapon, ResourceLocation part) {
        return partRefusal(registries, weapon, part, Network.shown().maxShare());
    }

    private static Optional<Component> partRefusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ResourceLocation id,
            double maxShare) {
        WeaponComponent component = weapon.get(WeaponComponent.TYPE);
        // Its data is kept as it was, to be repaired by whoever broke it, so it isn't replaced.
        if (component != null && component.data().isEmpty()) {
            return refuse("damaged");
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
        Optional<Component> refusal =
                partRefusal(registries, weapon, id, WeaponConfig.file().get().maxShare())
                        .or(() -> payRefusal(registries, weapon, payment));
        if (refusal.isPresent()) {
            return refusal;
        }
        Part.Slot slot =
                WeaponRegistries.get(registries, WeaponRegistries.PARTS, id).orElseThrow().slot();
        int cost = cost(registries, weapon).orElseThrow();
        weapon.set(
                WeaponComponent.TYPE, WeaponComponent.of(Weapons.data(weapon).withPart(slot, id)));
        Weapons.refresh(weapon, registries);
        payment.shrink(cost);
        return Optional.empty();
    }

    /** How many gem rows the workbench shows: the slots, and any gem beyond them. */
    public static int gemRows(HolderLookup.Provider registries, ItemStack weapon, int perWeapon) {
        if (WeaponRegistries.typeOf(registries, weapon.getItem()).isEmpty()
                && !Weapons.isRolled(weapon)) {
            return 0;
        }
        return Math.max(
                Gems.slots(registries, weapon, perWeapon), Weapons.data(weapon).gems().size());
    }

    /** Why this gem can't go into this slot, with the server's settings. */
    public static Optional<Component> shownGemRefusal(
            HolderLookup.Provider registries, ItemStack weapon, ItemStack gem, int slot) {
        return gemRefusal(registries, weapon, gem, slot, Network.shown().gemsPerWeapon());
    }

    private static Optional<Component> gemRefusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ItemStack gem,
            int slot,
            int perWeapon) {
        WeaponComponent component = weapon.get(WeaponComponent.TYPE);
        if (component != null && component.data().isEmpty()) {
            return refuse("damaged");
        }
        if (WeaponRegistries.typeOf(registries, weapon.getItem()).isEmpty()
                && !Weapons.isRolled(weapon)) {
            return refuse("no_weapon");
        }
        int slots = Gems.slots(registries, weapon, perWeapon);
        if (slots == 0) {
            return refuse("gem.no_gem_slot");
        }
        if (slot < 0 || slot >= slots) {
            return refuse("gem.no_slot");
        }
        // Another mod's gem item goes in as well, if its gem is for weapons.
        Optional<ResourceLocation> id = Gear.gemOf(gem);
        if (id.isEmpty()) {
            return refuse("gem.missing");
        }
        Optional<GemData> data = Gear.gem(registries, id.get());
        if (data.isEmpty()) {
            return refuse("gem.unknown");
        }
        if (!data.get().slots().contains(GearSlot.WEAPON)) {
            return refuse("gem.wrong_slot");
        }
        if (Weapons.data(weapon).gems().contains(id.get())) {
            return refuse("gem.twice");
        }
        return Optional.empty();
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
        Optional<Component> refusal =
                gemRefusal(
                        registries, weapon, gem, slot, WeaponConfig.file().get().gemsPerWeapon());
        if (refusal.isPresent()) {
            return refusal;
        }
        WeaponData data = Weapons.data(weapon);
        List<ResourceLocation> gems = new ArrayList<>(data.gems());
        ResourceLocation id = Gear.gemOf(gem).orElseThrow();
        if (slot < gems.size()) {
            gems.set(slot, id);
        } else {
            gems.add(id);
        }
        Weapons.write(weapon, data.withGems(gems));
        gem.shrink(1);
        return Optional.empty();
    }

    /** A part's name. */
    public static Component name(ResourceLocation part) {
        return WeaponItem.name("part", part, true);
    }

    private static Optional<Component> refuse(String why, Object... values) {
        return Optional.of(Component.translatable("workbench.slop_weapons." + why, values));
    }
}
