package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.unique.Uniques;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Makes named weapons from their recipes. */
public final class NamedWeapons {
    // So that shares may fill the limit exactly.
    private static final double ROUNDING = 1e-9;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private NamedWeapons() {}

    /** The named weapon, or empty if there is none of this ID or its recipe can't be made. */
    public static Optional<ItemStack> create(
            ResourceLocation id, HolderLookup.Provider registries, RandomSource random) {
        Optional<Named> found = WeaponRegistries.get(registries, WeaponRegistries.NAMED, id);
        if (found.isEmpty()) {
            warn("No weapon was made: there is no named weapon " + id);
            return Optional.empty();
        }
        Named named = found.get();
        Optional<String> problem = problem(registries, id, named, false);
        if (problem.isPresent()) {
            warn(problem.get());
            return Optional.empty();
        }
        WeaponType type =
                WeaponRegistries.get(registries, WeaponRegistries.TYPES, named.type())
                        .orElseThrow();
        double score =
                named.score().min()
                        + random.nextDouble() * (named.score().max() - named.score().min());
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(type.item()));
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                score,
                                Optional.of(named.rarity()),
                                Optional.of(named.material()),
                                named.handleMaterial(),
                                Optional.of(named.blade()),
                                Optional.of(named.handle()),
                                named.effects(),
                                List.of(),
                                Optional.of(id),
                                WeaponData.VERSION)));
        named.size().ifPresent(size -> stack.set(WeaponComponent.SIZE, size));
        Weapons.refresh(stack, registries);
        Uniques.look(stack, named.unique(), 0);
        return Optional.of(stack);
    }

    /** A line for each recipe that names something that isn't there or doesn't fit. */
    static List<String> problems(HolderLookup.Provider registries) {
        return registries
                .lookupOrThrow(WeaponRegistries.NAMED)
                .listElements()
                .flatMap(holder ->
                        holder.value().value().stream()
                                .flatMap(named ->
                                        problem(registries, holder.key().location(), named, true)
                                                .stream()))
                .collect(Collectors.toList());
    }

    private static Optional<String> problem(
            HolderLookup.Provider registries,
            ResourceLocation id,
            Named named,
            boolean checkEffects) {
        String file =
                "data/" + id.getNamespace() + "/slop_weapons/named/" + id.getPath() + ".json: ";
        Optional<Kinds.Kind> type =
                Kinds.of(registries)
                        .of(named.type())
                        // As for rolled ones: an item there is, and one that doesn't stack.
                        .filter(t -> BuiltInRegistries.ITEM.containsKey(t.type().item()))
                        .filter(t -> new ItemStack(t.item()).getMaxStackSize() == 1);
        if (type.isEmpty()) {
            return Optional.of(file + "type: no weapon type " + named.type());
        }
        if (WeaponRegistries.get(registries, WeaponRegistries.RARITIES, named.rarity()).isEmpty()) {
            return Optional.of(file + "rarity: there is no " + named.rarity());
        }
        for (ResourceLocation material :
                List.of(named.material(), named.handleMaterial().orElse(named.material()))) {
            if (WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, material).isEmpty()) {
                return Optional.of(file + "material: there is no " + material);
            }
        }
        double shares = 0;
        var shape = type.get().type();
        for (Part.Slot slot : List.of(shape.core(), shape.mount())) {
            ResourceLocation wanted = slot == shape.core() ? named.blade() : named.handle();
            Optional<WeaponRegistries.Fitting> part =
                    type.get().parts(slot).stream()
                            .filter(fitting -> fitting.id().equals(wanted))
                            .findFirst();
            if (part.isEmpty()) {
                return Optional.of(
                        file
                                + slot.getSerializedName()
                                + ": "
                                + wanted
                                + " is no "
                                + slot.getSerializedName()
                                + " of "
                                + named.type());
            }
            shares += part.get().part().share();
        }
        for (RolledEffect effect : named.effects()) {
            if (checkEffects
                    && WeaponRegistries.get(registries, WeaponRegistries.EFFECTS, effect.id())
                            .isEmpty()) {
                return Optional.of(file + "effects: there is no " + effect.id());
            }
            shares += effect.share();
        }
        if (named.effects().stream().map(RolledEffect::id).distinct().count()
                < named.effects().size()) {
            return Optional.of(file + "effects: one is named twice");
        }
        double most = WeaponConfig.file().get().maxShare();
        if (shares > most + ROUNDING) {
            return Optional.of(
                    file
                            + "effects: with the parts they take "
                            + shares
                            + ", the limit is "
                            + most);
        }
        return Optional.empty();
    }

    private static void warn(String message) {
        // Loot is rolled for every death.
        if (LOGGED.add(message)) {
            SlopWeapons.LOGGER.warn(message);
        }
    }
}
