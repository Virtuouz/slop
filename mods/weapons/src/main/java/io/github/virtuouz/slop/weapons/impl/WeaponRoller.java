package io.github.virtuouz.slop.weapons.impl;

import static io.github.virtuouz.slop.core.api.gear.GearRolls.all;
import static io.github.virtuouz.slop.core.api.gear.GearRolls.effects;
import static io.github.virtuouz.slop.core.api.gear.GearRolls.pick;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearRolls.EffectChoice;
import io.github.virtuouz.slop.core.api.gear.GearRolls.Entry;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.FoundBase;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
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
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Makes a weapon from a request: type, rarity, parts and effects, then materials that can reach the
 * score asked for, and last what it rolls on top of their level. The same random source and data
 * give the same weapon.
 */
public final class WeaponRoller {
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private WeaponRoller() {}

    /**
     * The effects a weapon may get: those whose types its type is in and that can act here. One
     * that makes a weapon one-handed is only for a weapon that takes both hands, and rolls less
     * often on vanilla's and other mods', where it can't work at half its strength.
     */
    private static List<EffectChoice> effectsFor(
            HolderLookup.Provider registries, ResourceLocation type, ItemStack stack) {
        Optional<Kinds.Kind> kind = Kinds.of(registries).of(type);
        boolean both =
                registries instanceof RegistryAccess access && DualWield.twoHanded(access, stack);
        double other =
                stack.getItem() instanceof WeaponItem
                        ? 1
                        : Math.min(1, WeaponConfig.file().get().otherWeapons().effectPower());
        return all(registries, WeaponRegistries.EFFECTS).stream()
                .filter(e ->
                        !e.value().oneHanded()
                                || both && !(stack.getItem() instanceof CastingWeapon))
                .filter(e ->
                        GearEffect.unable(e.value(), GearSlot.WEAPON, CombatSignals.isActive())
                                .isEmpty())
                .filter(e ->
                        kind.map(found -> found.takes(e.value()))
                                .orElse(e.value().typeTag().isEmpty()))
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
        // A named weapon is as strong as its file says, so the asked score doesn't count.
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
        Optional<Entry<WeaponType>> type = type(request.type(), registries, random);
        if (type.isEmpty()) {
            return Optional.empty();
        }
        WeaponType weapon = type.get().value();

        List<Entry<Material>> materials =
                all(registries, WeaponRegistries.MATERIALS).stream()
                        .filter(entry -> entry.value().weight() > 0 && entry.value().hasItems())
                        .filter(entry ->
                                !request.source().equals(Optional.of(GearSource.MOB))
                                        || !entry.value().isSpecial())
                        .toList();
        if (materials.isEmpty()) {
            // Without one the weapon could never be repaired.
            warn("No weapon was made: no material with a weight has items to repair with");
            return Optional.empty();
        }

        Optional<Entry<Rarity>> rarity =
                pick(all(registries, WeaponRegistries.RARITIES), e -> e.value().weight(), random);
        if (rarity.isEmpty()) {
            warn("Weapons have no rarity or effects: there is no rarity with a weight");
        }

        double maxShare = WeaponConfig.file().get().maxShare();
        boolean crafted = request.source().equals(Optional.of(GearSource.CRAFTED));
        Optional<Entry<Part>> blade =
                part(registries, type.get(), weapon.core(), maxShare, crafted, random);
        Optional<Entry<Part>> handle =
                part(
                        registries,
                        type.get(),
                        weapon.mount(),
                        maxShare - share(blade),
                        crafted,
                        random);
        double room = maxShare - share(blade) - share(handle);

        WeaponData bare =
                new WeaponData(
                        0,
                        rarity.map(Entry::id),
                        Optional.empty(),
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
        WeaponData data = made(bare, materials, request, registries, random, !weapon.ranged());
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(weapon.item()));
        if (!crafted) {
            data = LesserSpells.roll(registries, data, stack.getItem(), random);
        }
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        Weapons.refresh(stack, registries);
        return Optional.of(stack);
    }

    /**
     * The weapon with its materials and what it rolled. A material comes up as often as its weight
     * says, and less often if only a part of what the source rolls on it is asked for. If none
     * fits, the one that comes closest is taken: what a source can roll is never left for a
     * request.
     */
    private static WeaponData made(
            WeaponData bare,
            List<Entry<Material>> materials,
            LootRequest request,
            HolderLookup.Provider registries,
            RandomSource random,
            boolean mix) {
        List<WeaponData> pure =
                materials.stream().map(material -> of(bare, material.id(), material.id())).toList();
        GearSource source =
                request.source()
                        .orElseGet(() ->
                                request.score().isEmpty()
                                        ? GearSource.CHEST
                                        : source(registries, pure, request.range()));
        FoundBase found = WeaponRegistries.found(registries, source);
        ScoreRange score = request.range();
        // Everything but the damage, which then makes up what is missing for the score.
        Base rest = found.roll(Range.ONE, random);

        int[] weights = materials.stream().mapToInt(e -> e.value().weight()).toArray();
        WeaponData made =
                fitting(registries, with(pure, rest), weights, score, found, random)
                        .orElseGet(() -> closest(registries, with(pure, rest), score, found));
        // Now and then the handle is of another material than the blade.
        if (mix
                && made.handle().isPresent()
                && random.nextDouble() < WeaponConfig.file().get().mixedMaterials()) {
            ResourceLocation blade = made.material().orElseThrow();
            List<Entry<Material>> others =
                    materials.stream().filter(entry -> !entry.id().equals(blade)).toList();
            made =
                    fitting(
                                    registries,
                                    with(
                                            others.stream()
                                                    .map(o -> of(bare, blade, o.id()))
                                                    .toList(),
                                            rest),
                                    others.stream().mapToInt(e -> e.value().weight()).toArray(),
                                    score,
                                    found,
                                    random)
                            .orElse(made);
        }
        if (source == GearSource.CRAFTED) {
            return made.withBase(Base.CRAFTED);
        }
        Range asked = Strength.asked(registries, made, score);
        Range damage =
                new Range(
                        found.damage().clamp(asked.min() * ROUNDED_IN),
                        found.damage().clamp(asked.max()));
        return made.withBase(
                new Base(
                        damage.at(random.nextDouble()),
                        rest.speed(),
                        rest.reach(),
                        rest.durability(),
                        rest.block()));
    }

    private static List<WeaponData> with(List<WeaponData> choices, Base base) {
        return choices.stream().map(choice -> choice.withBase(base)).toList();
    }

    // So that the least that is asked for isn't a rounding error too little.
    private static final double ROUNDED_IN = 1 + 1e-9;

    private static WeaponData of(WeaponData bare, ResourceLocation blade, ResourceLocation handle) {
        return new WeaponData(
                0,
                bare.rarity(),
                Optional.of(blade),
                Optional.of(handle),
                bare.blade(),
                bare.handle(),
                bare.effects(),
                bare.gems(),
                bare.named(),
                bare.version());
    }

    /** One of these that can have the asked score, or empty if none can. */
    private static Optional<WeaponData> fitting(
            HolderLookup.Provider registries,
            List<WeaponData> choices,
            int[] weights,
            ScoreRange score,
            FoundBase found,
            RandomSource random) {
        double[] chances = new double[weights.length];
        double sum = 0;
        for (int i = 0; i < weights.length; i++) {
            chances[i] =
                    weights[i]
                            * found.damage()
                                    .sharedWith(Strength.asked(registries, choices.get(i), score));
            sum += chances[i];
        }
        if (sum <= 0) {
            return Optional.empty();
        }
        double roll = random.nextDouble() * sum;
        int last = 0;
        for (int i = 0; i < chances.length; i++) {
            if (chances[i] > 0) {
                last = i;
                roll -= chances[i];
                if (roll < 0) {
                    break;
                }
            }
        }
        return Optional.of(choices.get(last));
    }

    /** The one whose best or worst find is the least away from what is asked for. */
    private static WeaponData closest(
            HolderLookup.Provider registries,
            List<WeaponData> choices,
            ScoreRange score,
            FoundBase found) {
        return choices.stream()
                .min(
                        Comparator.comparingDouble(choice -> {
                            Range asked = Strength.asked(registries, choice, score);
                            return Math.max(
                                    asked.min() - found.damage().max(),
                                    found.damage().min() - asked.max());
                        }))
                .orElseThrow();
    }

    /**
     * For a request that doesn't say where the weapon is from, such as a command: the lowest of the
     * three kinds of sources whose finds fit best.
     */
    private static GearSource source(
            HolderLookup.Provider registries, List<WeaponData> choices, ScoreRange score) {
        GearSource best = GearSource.CHEST;
        double fits = -1;
        for (GearSource source :
                List.of(GearSource.CHEST, GearSource.STRONG_MOB, GearSource.BOSS)) {
            FoundBase found = WeaponRegistries.found(registries, source);
            Range damage = found.damage();
            double most =
                    with(choices, found.middle()).stream()
                            .mapToDouble(choice ->
                                    damage.sharedWith(Strength.asked(registries, choice, score)))
                            .max()
                            .orElse(0);
            if (most > fits + 1e-9) {
                best = source;
                fits = most;
            }
        }
        return best;
    }

    /**
     * The same weapon with a new rarity and new effects, or empty if the data gives none for it.
     * Gems beyond the new rarity's slots break, the last ones first.
     */
    static Optional<WeaponData> reroll(
            ItemStack stack, HolderLookup.Provider registries, RandomSource random) {
        return rerollAs(
                        stack,
                        registries,
                        random,
                        pick(
                                all(registries, WeaponRegistries.RARITIES),
                                e -> e.value().weight(),
                                random))
                .map(data -> LesserSpells.roll(registries, data, stack.getItem(), random));
    }

    /** The same with this rarity, or empty if there is none with this ID. */
    static Optional<WeaponData> reroll(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            ResourceLocation rarity) {
        return rerollAs(
                stack,
                registries,
                random,
                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, rarity)
                        .map(found -> new Entry<>(rarity, found)));
    }

    private static Optional<WeaponData> rerollAs(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<Entry<Rarity>> rarity) {
        WeaponData data = Weapons.data(stack);
        Optional<ResourceLocation> type =
                stack.getItem() instanceof WeaponItem
                        ? Kinds.of(registries).of(stack.getItem()).map(Kinds.Kind::id)
                        : Optional.of(OtherKinds.kind(registries, stack));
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
                data.rolled(
                        Optional.of(rarity.get().id()),
                        effects(
                                effectsFor(registries, type.get(), stack),
                                rarity.get().value().effects(),
                                room,
                                random),
                        List.copyOf(
                                gems.subList(
                                        0, Math.min(gems.size(), rarity.get().value().gems())))));
    }

    /**
     * Gives another weapon its first roll, and what it is found with.
     *
     * @param source where it is from
     * @param best the name of the best rarity it may get, of this mod's; with it no rarity rolls
     *     that has more effects or gem slots
     */
    static void first(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            GearSource source,
            Optional<String> best) {
        List<Entry<Rarity>> rarities =
                GearRolls.rarities(
                        registries,
                        WeaponRegistries.RARITIES,
                        best.map(name ->
                                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name)));
        Optional<Entry<Rarity>> rarity = pick(rarities, e -> e.value().weight(), random);
        if (rarity.isEmpty()) {
            return;
        }
        List<RolledEffect> effects =
                effects(
                        effectsFor(registries, OtherKinds.kind(registries, stack), stack),
                        rarity.get().value().effects(),
                        WeaponConfig.file().get().maxShare(),
                        random);
        Base base =
                source == GearSource.CRAFTED
                        ? Base.CRAFTED
                        : WeaponRegistries.found(registries, source).roll(random);
        new OtherRoll(rarity.map(Entry::id), effects, List.of(), Optional.of(base)).write(stack);
        // A worn one from a chest mustn't be used up by lasting less.
        if (stack.isDamaged()) {
            stack.setDamageValue(Math.min(stack.getDamageValue(), stack.getMaxDamage() - 1));
        }
    }

    /**
     * The same weapon of ours with the rarity and effects of a crafted one, or empty if the data
     * has no rarity to roll. Its base stays that of its materials.
     *
     * @param best the name of the best rarity it may get, of this mod's
     */
    static Optional<WeaponData> crafted(
            ItemStack stack, HolderLookup.Provider registries, RandomSource random, String best) {
        List<Entry<Rarity>> rarities =
                GearRolls.rarities(
                        registries,
                        WeaponRegistries.RARITIES,
                        Optional.of(
                                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, best)));
        return rerollAs(stack, registries, random, pick(rarities, e -> e.value().weight(), random))
                .map(data -> LesserSpells.roll(registries, data, stack.getItem(), random));
    }

    /** The fewest gem slots a re-roll can end with, or empty if no rarity can be rolled. */
    static OptionalInt fewestGemSlots(HolderLookup.Provider registries) {
        return GearRolls.fewestGemSlots(registries, WeaponRegistries.RARITIES);
    }

    /** Which effects fit a weapon type. */
    @FunctionalInterface
    public interface Effects {
        List<EffectChoice> of(ResourceLocation type);
    }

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
        if (found.isEmpty() && !wanted.map(WeaponRoller::isAnothers).orElse(false)) {
            warn(
                    wanted.map(id -> "No weapon was made: there is no weapon type " + id)
                            .orElse("No weapon was made: there is no weapon type with a weight"));
        }
        return found;
    }

    /** Whether another mod makes items of this type, which then answers itself. */
    private static boolean isAnothers(ResourceLocation type) {
        return !type.getNamespace().equals(SlopWeapons.MOD_ID)
                && FabricLoader.getInstance().isModLoaded(type.getNamespace());
    }

    /** A part of the type's tag that fits the slot and what is left of the share limit. */
    private static Optional<Entry<Part>> part(
            HolderLookup.Provider registries,
            Entry<WeaponType> type,
            Part.Slot slot,
            double room,
            boolean crafted,
            RandomSource random) {
        List<Entry<Part>> parts =
                Kinds.of(registries).of(type.id()).stream()
                        .flatMap(kind -> kind.parts(slot).stream())
                        .filter(fitting -> !crafted || !fitting.part().foundOnly())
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
                            + ": there is no part that can be used");
        }
        return part;
    }

    private static double share(Optional<Entry<Part>> part) {
        return part.map(e -> e.value().share()).orElse(0.0);
    }

    private static void warn(String message) {
        // Loot is rolled for every death.
        if (LOGGED.add(message)) {
            SlopWeapons.LOGGER.warn(message);
        }
    }
}
