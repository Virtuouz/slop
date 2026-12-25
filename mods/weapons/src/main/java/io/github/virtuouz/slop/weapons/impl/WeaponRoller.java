package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.score.TierRange;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Makes a weapon from a request: the score first, then type, rarity, parts, material and effects.
 * The same random source and data give the same weapon.
 */
public final class WeaponRoller {
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private WeaponRoller() {}

    /**
     * An effect a weapon may get.
     *
     * @param minShare least part of the budget it takes
     * @param maxShare most part of the budget it takes
     */
    public record EffectChoice(ResourceLocation id, double minShare, double maxShare, int weight) {}

    /**
     * The effects a weapon may get: those whose types its type is in and that can act here. One
     * that makes a weapon one-handed is only for a weapon that takes both hands, and rolls less
     * often on vanilla's and other mods', where it can't work at half its strength.
     */
    private static List<EffectChoice> effectsFor(
            HolderLookup.Provider registries, ResourceLocation type, ItemStack stack) {
        boolean both =
                registries instanceof RegistryAccess access && DualWield.twoHanded(access, stack);
        double other =
                stack.getItem() instanceof WeaponItem
                        ? 1
                        : Math.min(1, WeaponConfig.file().get().otherWeapons().effectPower());
        return all(registries, WeaponRegistries.EFFECTS).stream()
                .filter(e -> !e.value().oneHanded() || both)
                .filter(e -> GearEffect.unable(e.value(), CombatSignals.isActive()).isEmpty())
                .filter(e ->
                        e.value().typeTag().map(tag -> isIn(registries, type, tag)).orElse(true))
                .map(e ->
                        new EffectChoice(
                                e.id(),
                                e.value().share().min(),
                                e.value().share().max(),
                                weight(e.value(), stack, other)))
                .filter(choice -> choice.weight() > 0)
                .toList();
    }

    private static int weight(EffectData effect, ItemStack stack, double other) {
        if (!effect.oneHanded() || stack.getItem() instanceof WeaponItem) {
            return effect.weight();
        }
        double part = other * Math.min(1, effect.otherWeapons());
        return (int) Math.round(effect.weight() * part);
    }

    private static boolean isIn(
            HolderLookup.Provider registries, ResourceLocation type, ResourceLocation tag) {
        return registries
                .lookup(WeaponRegistries.TYPES)
                .flatMap(lookup -> lookup.get(TagKey.create(WeaponRegistries.TYPES, tag)))
                .map(holders ->
                        holders.stream()
                                .anyMatch(holder ->
                                        holder.unwrapKey()
                                                .map(key -> key.location().equals(type))
                                                .orElse(false)))
                .orElse(false);
    }

    /**
     * A finished weapon, or empty if the request is for something this mod doesn't make or the data
     * gives no weapon.
     */
    public static Optional<ItemStack> roll(
            LootRequest request, HolderLookup.Provider registries, RandomSource random) {
        // No loot pool exists.
        if (request.pool().isPresent()) {
            return Optional.empty();
        }
        // A named weapon has its own score, so the asked tiers don't count.
        if (request.named().isPresent()) {
            ResourceLocation id = request.named().get();
            boolean ofType =
                    request.type()
                            .map(type ->
                                    WeaponRegistries.get(registries, WeaponRegistries.NAMED, id)
                                            .map(named -> named.type().equals(type))
                                            .orElse(false))
                            .orElse(true);
            return ofType ? NamedWeapons.create(id, registries, random) : Optional.empty();
        }
        return roll(
                request,
                registries,
                random,
                type -> effectsFor(registries, type, weaponOf(registries, type)));
    }

    private static ItemStack weaponOf(HolderLookup.Provider registries, ResourceLocation type) {
        return WeaponRegistries.get(registries, WeaponRegistries.TYPES, type)
                .map(found -> new ItemStack(BuiltInRegistries.ITEM.get(found.item())))
                .orElse(ItemStack.EMPTY);
    }

    /** Like {@link #roll}, from these effects. */
    public static Optional<ItemStack> roll(
            LootRequest request,
            HolderLookup.Provider registries,
            RandomSource random,
            Effects effects) {
        if (!TierRange.isValid(request.minTier(), request.maxTier())) {
            warn("No weapon of tiers " + request.minTier() + " to " + request.maxTier());
            return Optional.empty();
        }
        double score = Tiers.score(request.minTier(), request.maxTier(), random.nextDouble());

        Optional<Entry<WeaponType>> type = type(request.type(), registries, random);
        if (type.isEmpty()) {
            return Optional.empty();
        }
        WeaponType weapon = type.get().value();

        List<Entry<Material>> materials =
                all(registries, WeaponRegistries.MATERIALS).stream()
                        .filter(entry -> entry.value().hasItems())
                        .toList();
        if (materials.isEmpty()) {
            // Without one the weapon could never be repaired.
            warn("No weapon was made: no material has items to repair with");
            return Optional.empty();
        }

        Optional<Entry<Rarity>> rarity =
                pick(all(registries, WeaponRegistries.RARITIES), e -> e.value().weight(), random);
        if (rarity.isEmpty()) {
            warn("Weapons have no rarity or effects: there is no rarity with a weight");
        }

        double maxShare = WeaponConfig.file().get().maxShare();
        Optional<Entry<Part>> blade =
                part(registries, type.get(), Part.Slot.BLADE, maxShare, random);
        Optional<Entry<Part>> handle =
                part(registries, type.get(), Part.Slot.HANDLE, maxShare - share(blade), random);
        double room = maxShare - share(blade) - share(handle);

        Entry<Material> material = materials.get(random.nextInt(materials.size()));

        WeaponData data =
                new WeaponData(
                        score,
                        rarity.map(Entry::id),
                        Optional.of(material.id()),
                        blade.map(Entry::id),
                        handle.map(Entry::id),
                        rarity.map(found ->
                                        effects(
                                                effects.of(type.get().id()),
                                                found.value().effects(),
                                                room,
                                                random))
                                .orElse(List.of()),
                        List.of(),
                        Optional.empty(),
                        WeaponData.VERSION);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(weapon.item()));
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        Weapons.refresh(stack, registries);
        return Optional.of(stack);
    }

    /**
     * The same weapon with a new rarity and new effects, or empty if the data gives none for it.
     * Gems beyond the new rarity's slots break, the last ones first.
     */
    static Optional<WeaponData> reroll(
            ItemStack stack, HolderLookup.Provider registries, RandomSource random) {
        WeaponData data = Weapons.data(stack);
        Optional<ResourceLocation> type =
                stack.getItem() instanceof WeaponItem
                        ? all(registries, WeaponRegistries.TYPES).stream()
                                .filter(e ->
                                        e.value()
                                                .item()
                                                .equals(
                                                        BuiltInRegistries.ITEM.getKey(
                                                                stack.getItem())))
                                .map(Entry::id)
                                .findFirst()
                        : Optional.of(OtherKinds.kind(registries, stack));
        Optional<Entry<Rarity>> rarity =
                pick(all(registries, WeaponRegistries.RARITIES), e -> e.value().weight(), random);
        if (type.isEmpty() || rarity.isEmpty()) {
            return Optional.empty();
        }
        double room = WeaponConfig.file().get().maxShare();
        for (Optional<ResourceLocation> id : List.of(data.blade(), data.handle())) {
            room -=
                    id.flatMap(part ->
                                    WeaponRegistries.get(registries, WeaponRegistries.PARTS, part))
                            .map(Part::share)
                            .orElse(0.0);
        }
        List<ResourceLocation> gems = data.gems();
        return Optional.of(
                new WeaponData(
                        data.score(),
                        Optional.of(rarity.get().id()),
                        data.material(),
                        data.blade(),
                        data.handle(),
                        effects(
                                effectsFor(registries, type.get(), stack),
                                rarity.get().value().effects(),
                                room,
                                random),
                        List.copyOf(
                                gems.subList(
                                        0, Math.min(gems.size(), rarity.get().value().gems()))),
                        data.named(),
                        data.version()));
    }

    /**
     * Gives another weapon its first roll.
     *
     * @param best the name of the best rarity it may get, of this mod's; with it no rarity rolls
     *     that has more effects or gem slots
     */
    static void first(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<String> best) {
        List<Entry<Rarity>> rarities = all(registries, WeaponRegistries.RARITIES);
        if (best.isPresent()) {
            ResourceLocation id =
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, best.get());
            Optional<Rarity> limit =
                    WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id);
            rarities =
                    rarities.stream()
                            .filter(e ->
                                    limit.map(most ->
                                                    e.value().effects() <= most.effects()
                                                            && e.value().gems() <= most.gems())
                                            .orElse(false))
                            .toList();
        }
        Optional<Entry<Rarity>> rarity = pick(rarities, e -> e.value().weight(), random);
        if (rarity.isEmpty()) {
            return;
        }
        List<WeaponData.Effect> effects =
                effects(
                        effectsFor(registries, OtherKinds.kind(registries, stack), stack),
                        rarity.get().value().effects(),
                        WeaponConfig.file().get().maxShare(),
                        random);
        new OtherRoll(rarity.map(Entry::id), effects, List.of()).write(stack);
    }

    /** The fewest gem slots a re-roll can end with, or empty if no rarity can be rolled. */
    static OptionalInt fewestGemSlots(HolderLookup.Provider registries) {
        return all(registries, WeaponRegistries.RARITIES).stream()
                .filter(e -> e.value().weight() > 0)
                .mapToInt(e -> e.value().gems())
                .min();
    }

    /** Which effects fit a weapon type. */
    @FunctionalInterface
    public interface Effects {
        List<EffectChoice> of(ResourceLocation type);
    }

    private record Entry<T>(ResourceLocation id, T value) {}

    private static Optional<Entry<WeaponType>> type(
            Optional<ResourceLocation> wanted,
            HolderLookup.Provider registries,
            RandomSource random) {
        List<Entry<WeaponType>> types = new ArrayList<>();
        for (Entry<WeaponType> entry : all(registries, WeaponRegistries.TYPES)) {
            ResourceLocation item = entry.value().item();
            // A weapon has durability, which a stack of several can't.
            if (BuiltInRegistries.ITEM.containsKey(item)
                    && new ItemStack(BuiltInRegistries.ITEM.get(item)).getMaxStackSize() == 1) {
                types.add(entry);
            } else {
                warn("Weapon type " + entry.id() + " is skipped: no unstackable item " + item);
            }
        }
        Optional<Entry<WeaponType>> found =
                wanted.isPresent()
                        ? types.stream().filter(e -> e.id().equals(wanted.get())).findFirst()
                        : pick(types, e -> e.value().weight(), random);
        if (found.isEmpty()) {
            warn(
                    wanted.map(id -> "No weapon was made: there is no weapon type " + id)
                            .orElse("No weapon was made: there is no weapon type with a weight"));
        }
        return found;
    }

    /** A part of the type's tag that fits the slot and what is left of the share limit. */
    private static Optional<Entry<Part>> part(
            HolderLookup.Provider registries,
            Entry<WeaponType> type,
            Part.Slot slot,
            double room,
            RandomSource random) {
        List<Entry<Part>> parts =
                WeaponRegistries.fitting(registries, type.value(), slot).stream()
                        .filter(fitting -> fitting.part().share() <= room + 1e-9)
                        .map(fitting -> new Entry<>(fitting.id(), fitting.part()))
                        .toList();
        Optional<Entry<Part>> part = pick(parts, e -> e.value().weight(), random);
        if (part.isEmpty()) {
            warn(
                    "Weapons of type "
                            + type.id()
                            + " have no "
                            + slot.getSerializedName()
                            + ": #"
                            + (slot == Part.Slot.BLADE
                                            ? type.value().blades()
                                            : type.value().handles())
                                    .location()
                            + " has no part that can be used");
        }
        return part;
    }

    private static double share(Optional<Entry<Part>> part) {
        return part.map(e -> e.value().share()).orElse(0.0);
    }

    /** Different effects, their shares shrunk by one factor if they are over the room left. */
    private static List<WeaponData.Effect> effects(
            List<EffectChoice> choices, int count, double room, RandomSource random) {
        List<EffectChoice> left = new ArrayList<>(choices);
        left.sort(Comparator.comparing(EffectChoice::id));
        List<WeaponData.Effect> rolled = new ArrayList<>();
        double sum = 0;
        while (rolled.size() < count) {
            Optional<EffectChoice> choice = pick(left, EffectChoice::weight, random);
            if (choice.isEmpty()) {
                break;
            }
            EffectChoice effect = choice.get();
            left.remove(effect);
            double share =
                    effect.minShare()
                            + random.nextDouble() * (effect.maxShare() - effect.minShare());
            sum += share;
            rolled.add(new WeaponData.Effect(effect.id(), share));
        }
        if (sum <= room) {
            return rolled;
        }
        double factor = Math.max(0, room) / sum;
        return rolled.stream().map(e -> new WeaponData.Effect(e.id(), e.share() * factor)).toList();
    }

    /** Every entry that could be read, sorted so that a roll doesn't depend on loading order. */
    private static <T> List<Entry<T>> all(
            HolderLookup.Provider registries, ResourceKey<Registry<Loaded<T>>> registry) {
        return registries.lookup(registry).stream()
                .flatMap(lookup -> lookup.listElements())
                .flatMap(holder ->
                        holder.value().value().stream()
                                .map(value -> new Entry<>(holder.key().location(), value)))
                .sorted(Comparator.comparing(Entry::id))
                .toList();
    }

    /** One by weight, or none if no weight is above 0. */
    private static <T> Optional<T> pick(
            List<T> choices, ToIntFunction<T> weight, RandomSource random) {
        // Within int for any pack that isn't absurd; weights are at most a million each.
        int total = choices.stream().mapToInt(weight).sum();
        if (total <= 0) {
            return Optional.empty();
        }
        int roll = random.nextInt(total);
        for (T choice : choices) {
            roll -= weight.applyAsInt(choice);
            if (roll < 0) {
                return Optional.of(choice);
            }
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
