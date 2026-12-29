package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.GemRules;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Swapping a weapon's blade or handle and setting its gems: what can be done, why not, and doing
 * it. Benches ask through {@link PartTab} and {@link WeaponGemTab}.
 *
 * <p>The new part is made of what pays for it, and the old one breaks. Blade and handle may make
 * another kind of weapon now, which is another item with everything that was on the old one. {@link
 * Weapons#refresh} works out the new numbers. A gem costs nothing but itself.
 */
public final class Rework {
    // So that shares may fill the limit exactly.
    private static final double ROUNDING = 1e-9;

    private Rework() {}

    /** The kind of one of our own weapons. No other item ever gets a part. */
    static Optional<Kinds.Kind> kind(HolderLookup.Provider registries, ItemStack weapon) {
        return weapon.getItem() instanceof WeaponItem
                ? Kinds.of(registries).of(weapon.getItem())
                : Optional.empty();
    }

    /** What the weapon becomes with this part, or empty if that makes no kind of weapon. */
    static Optional<Kinds.Kind> becomes(
            HolderLookup.Provider registries,
            ItemStack weapon,
            Part.Slot slot,
            ResourceLocation part) {
        WeaponData data = Weapons.data(weapon);
        Optional<ResourceLocation> chosen = Optional.of(part);
        return kind(registries, weapon)
                .flatMap(now ->
                        Kinds.of(registries)
                                .with(
                                        now,
                                        slot == Part.Slot.BLADE ? chosen : data.blade(),
                                        slot == Part.Slot.HANDLE ? chosen : data.handle()));
    }

    /**
     * The parts to offer for one end of this weapon, with the one it has. Those that keep its kind
     * come first.
     */
    public static List<WeaponRegistries.Fitting> offered(
            HolderLookup.Provider registries, ItemStack weapon, Part.Slot slot) {
        Optional<Kinds.Kind> now = kind(registries, weapon);
        if (now.isEmpty()) {
            return List.of();
        }
        Optional<ResourceLocation> current = fitted(weapon, slot);
        List<WeaponRegistries.Fitting> keep = new ArrayList<>();
        List<WeaponRegistries.Fitting> change = new ArrayList<>();
        for (WeaponRegistries.Fitting part : Kinds.of(registries).parts(slot)) {
            if (part.part().foundOnly() && !current.equals(Optional.of(part.id()))) {
                continue;
            }
            becomes(registries, weapon, slot, part.id())
                    .ifPresent(kind -> (kind == now.get() ? keep : change).add(part));
        }
        keep.addAll(change);
        return keep;
    }

    /**
     * What a new part would be made of: of what lies in the material slot, or with nothing there of
     * what the old one is. Empty if nothing can be made of it.
     */
    static Optional<ResourceLocation> material(
            HolderLookup.Provider registries, ItemStack weapon, Part.Slot slot, ItemStack payment) {
        WeaponData data = Weapons.data(weapon);
        Optional<ResourceLocation> old = data.material(slot);
        if (payment.isEmpty()) {
            return old;
        }
        // An item may stand for several materials. Those the weapon has go first.
        List<ResourceLocation> found =
                GearRolls.all(registries, WeaponRegistries.MATERIALS).stream()
                        .filter(entry -> entry.value().repairs(payment))
                        .map(GearRolls.Entry::id)
                        .toList();
        return Stream.of(old, data.material(Part.Slot.BLADE), data.material(Part.Slot.HANDLE))
                .flatMap(Optional::stream)
                .filter(found::contains)
                .findFirst()
                .or(() -> found.stream().findFirst());
    }

    /** The part the weapon has at this end. */
    public static Optional<ResourceLocation> fitted(ItemStack weapon, Part.Slot slot) {
        return Weapons.data(weapon).part(slot);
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

    /**
     * Why this weapon can't get this part, however much is paid.
     *
     * @param of what the part would be made of
     */
    static Optional<Component> partRefusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ResourceLocation id,
            Optional<ResourceLocation> of,
            double maxShare) {
        Optional<Component> damaged = damaged(weapon);
        if (damaged.isPresent()) {
            return damaged;
        }
        if (kind(registries, weapon).isEmpty()) {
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
        if (part.get().foundOnly() && !fitted(weapon, slot).equals(Optional.of(id))) {
            return refuse("unknown_part");
        }
        Part.Slot other = slot == Part.Slot.BLADE ? Part.Slot.HANDLE : Part.Slot.BLADE;
        if (becomes(registries, weapon, slot, id).isEmpty()) {
            return refuse(
                    "does_not_fit",
                    name(id),
                    fitted(weapon, other)
                            .map(Rework::name)
                            .orElseGet(() -> weapon.getItem().getDescription()));
        }
        if (fitted(weapon, slot).equals(Optional.of(id))
                && (of.isEmpty() || of.equals(Weapons.data(weapon).material(slot)))) {
            return refuse("already_fitted");
        }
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

    /**
     * Each number of the weapon that this part changes, with what it was. Nothing if it can't be
     * made.
     *
     * @param of what the part would be made of
     */
    static List<Component> changes(
            BenchView view, Part.Slot slot, ResourceLocation part, Optional<ResourceLocation> of) {
        HolderLookup.Provider registries = view.registries();
        Optional<Kinds.Kind> kind = becomes(registries, view.item(), slot, part);
        if (of.isEmpty() || kind.isEmpty()) {
            return List.of();
        }
        // As if they were new, so that wear doesn't count.
        ItemStack before = view.item().copy();
        before.setDamageValue(0);
        ItemStack after = with(before, kind.get().item(), slot, part, of);
        Weapons.refresh(before, registries, settings(view));
        Weapons.refresh(after, registries, settings(view));
        List<Component> lines =
                new ArrayList<>(
                        Numbers.of(after, registries).since(Numbers.of(before, registries)));
        Optional<ResourceLocation> old = Weapons.data(before).material(slot);
        if (!lines.isEmpty() && old.isPresent() && !of.equals(old)) {
            lines.addFirst(
                    line(
                            "instead",
                            WeaponItem.name("material", of.get(), true),
                            WeaponItem.name("material", old.get(), true)));
        }
        return lines;
    }

    /** A copy with this part, whose numbers aren't worked out yet. */
    private static ItemStack with(
            ItemStack weapon,
            Item item,
            Part.Slot slot,
            ResourceLocation part,
            Optional<ResourceLocation> of) {
        // Everything on the item comes along, also what other mods put there.
        ItemStack result = weapon.is(item) ? weapon.copy() : weapon.transmuteCopy(item);
        result.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(Weapons.data(weapon).withPart(slot, part, of)));
        return result;
    }

    /**
     * Why what lies in the material slot doesn't pay for a part.
     *
     * @param of what the part would be made of
     */
    private static Optional<Component> payRefusal(
            HolderLookup.Provider registries,
            ItemStack weapon,
            ItemStack payment,
            int cost,
            Optional<ResourceLocation> of) {
        // Without a material a weapon has no durability to work out.
        if (Weapons.material(registries, weapon).isEmpty()) {
            return refuse("no_material");
        }
        if (cost < 0) {
            return payment.isEmpty()
                    ? refuse("no_material")
                    : refuse("wrong_material", payment.getHoverName());
        }
        return payment.getCount() < cost
                ? refuse("needs_material", cost, WeaponItem.name("material", of.get(), true))
                : Optional.empty();
    }

    /**
     * What a bench offers for this part.
     *
     * @param row the part's ID, as a player's game sent it
     */
    public static BenchOffer offer(BenchView view, Part.Slot slot, String row) {
        HolderLookup.Provider registries = view.registries();
        Network.Settings settings = settings(view);
        ItemStack weapon = view.item();
        ResourceLocation id = ResourceLocation.tryParse(row);
        Optional<Part> part =
                Optional.ofNullable(id)
                        .flatMap(key ->
                                WeaponRegistries.get(registries, WeaponRegistries.PARTS, key))
                        .filter(candidate -> candidate.slot() == slot);
        if (part.isEmpty()) {
            return new BenchOffer.Refused(line("unknown_part"));
        }
        int factor = part.get().materialCostFactor();
        Optional<ResourceLocation> of = material(registries, weapon, slot, view.material());
        int cost =
                of.flatMap(key -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, key))
                        .map(material -> material.swapCost() * factor)
                        .orElse(-1);
        Optional<Component> refusal =
                partRefusal(registries, weapon, id, of, settings.maxShare())
                        .or(() -> payRefusal(registries, weapon, view.material(), cost, of));
        if (refusal.isPresent()) {
            return new BenchOffer.Refused(refusal.get());
        }

        Item item = becomes(registries, weapon, slot, id).orElseThrow().item();
        ItemStack result = with(weapon, item, slot, id, of);
        int durability = Weapons.durability(registries, result).orElseThrow();
        // Wear is kept. A swap never breaks a weapon, nor does it repair one a little.
        if (durability < weapon.getMaxDamage() && weapon.getDamageValue() >= durability) {
            return new BenchOffer.Refused(line("too_worn"));
        }
        Weapons.refresh(result, registries, settings);

        Optional<ResourceLocation> old = fitted(weapon, slot);
        List<Component> says = new ArrayList<>();
        // The screen shows the first two of these lines, so what is lost goes first and is short.
        if (old.isPresent()) {
            says.add(line(slot == Part.Slot.BLADE ? "breaks.blade" : "breaks.handle"));
        }
        if (!weapon.is(item)) {
            says.add(line("becomes", item.getDescription()));
        }
        if (cost > 0) {
            says.add(line("takes", cost, view.material().getHoverName()));
        }
        if (says.isEmpty()) {
            says.add(line("ready.nothing"));
        }
        says.addAll(changes(view, slot, id, of));
        List<Component> warnings = unfit(registries, weapon, result, settings);
        says.addAll(warnings);
        return new BenchOffer.Change(
                result,
                cost,
                0,
                old,
                joined(says, "\n"),
                warnings.isEmpty() ? Optional.empty() : Optional.of(joined(warnings, "\n")));
    }

    /** What stays on the weapon although it isn't for the new kind. */
    private static List<Component> unfit(
            HolderLookup.Provider registries,
            ItemStack before,
            ItemStack after,
            Network.Settings settings) {
        if (before.is(after.getItem())) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        Set<ResourceLocation> awake =
                Weapons.effects(before, registries, settings).stream()
                        .filter(effect -> effect.asleep().isEmpty())
                        .map(GearEffect::id)
                        .collect(Collectors.toSet());
        List<Component> asleep = new ArrayList<>();
        Weapons.effects(after, registries, settings).stream()
                .filter(effect -> effect.asleep().isPresent() && awake.contains(effect.id()))
                .<Component>map(effect -> WeaponItem.name("effect", effect.id(), true))
                .forEach(asleep::add);
        // For one hand to hold what now needs only one.
        if (Weapons.twoHanded(registries, before) && !Weapons.twoHanded(registries, after)) {
            Weapons.data(after).gems().stream()
                    .filter(id ->
                            Gear.gem(registries, id)
                                    .filter(gem -> gem.behavior().oneHanded())
                                    .isPresent())
                    .forEach(id -> asleep.add(WeaponItem.name("gem", id, true)));
        }
        if (!asleep.isEmpty()) {
            lines.add(line("falls_asleep", joined(asleep, ", ")));
        }
        List<Component> enchantments =
                after.getEnchantments().keySet().stream()
                        .filter(enchantment ->
                                fits(before, enchantment) && !fits(after, enchantment))
                        .map(enchantment -> enchantment.value().description())
                        .toList();
        if (!enchantments.isEmpty()) {
            lines.add(
                    line(
                            "keeps_enchantment",
                            joined(enchantments, ", "),
                            after.getItem().getDescription()));
        }
        return lines;
    }

    private static boolean fits(ItemStack weapon, Holder<Enchantment> enchantment) {
        return weapon.canBeEnchantedWith(enchantment, EnchantingContext.ACCEPTABLE);
    }

    private static Component joined(List<Component> parts, String between) {
        MutableComponent all = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            all.append(i == 0 ? "" : between).append(parts.get(i));
        }
        return all;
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

    static MutableComponent line(String key, Object... values) {
        return Component.translatable("workbench.slop_weapons." + key, values);
    }
}
