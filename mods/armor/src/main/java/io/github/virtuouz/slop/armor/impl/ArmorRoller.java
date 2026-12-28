package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearRolls.EffectChoice;
import io.github.virtuouz.slop.core.api.gear.GearRolls.Entry;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Rolls rarity and effects, and makes whole pieces for loot. */
public final class ArmorRoller {
    /** The types a request can name: any armor, or that of one slot. */
    static final Map<ResourceLocation, Optional<EquipmentSlot>> TYPES =
            Map.of(
                    SlopArmor.id("armor"), Optional.empty(),
                    SlopArmor.id("head"), Optional.of(EquipmentSlot.HEAD),
                    SlopArmor.id("chest"), Optional.of(EquipmentSlot.CHEST),
                    SlopArmor.id("legs"), Optional.of(EquipmentSlot.LEGS),
                    SlopArmor.id("feet"), Optional.of(EquipmentSlot.FEET));

    private ArmorRoller() {}

    private static List<RolledEffect> effects(
            HolderLookup.Provider registries, EquipmentSlot slot, int count, RandomSource random) {
        GearSlot worn = Armor.gearSlot(slot);
        List<EffectChoice> fitting =
                GearRolls.all(registries, ArmorRegistries.EFFECTS).stream()
                        .filter(e ->
                                GearEffect.unable(e.value(), worn, CombatSignals.isActive())
                                        .isEmpty())
                        .map(e ->
                                new EffectChoice(
                                        e.id(),
                                        e.value().share().min(),
                                        e.value().share().max(),
                                        e.value().weight()))
                        .filter(choice -> choice.weight() > 0)
                        .toList();
        return GearRolls.effects(
                fitting, count, ArmorConfig.file().get().effects().maxShare(), random);
    }

    private static Optional<ArmorRoll> rolled(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<String> best) {
        Optional<Entry<Rarity>> rarity =
                GearRolls.pick(
                        GearRolls.rarities(
                                registries, ArmorRegistries.RARITIES, best.map(SlopArmor::id)),
                        e -> e.value().weight(),
                        random);
        return rarity.flatMap(found ->
                Armor.slot(stack)
                        .map(slot -> rolledAs(Armor.roll(stack), slot, registries, random, found)));
    }

    private static ArmorRoll rolledAs(
            ArmorRoll before,
            EquipmentSlot slot,
            HolderLookup.Provider registries,
            RandomSource random,
            Entry<Rarity> rarity) {
        Rarity found = rarity.value();
        List<ResourceLocation> gems = before.gems();
        return new ArmorRoll(
                before.tier(),
                Optional.of(rarity.id()),
                effects(registries, slot, found.effects(), random),
                List.copyOf(gems.subList(0, Math.min(gems.size(), found.gems()))),
                before.base());
    }

    /**
     * Gives armor its first roll, or a new one. Everything else about it stays, and gems beyond the
     * new rarity's slots break, the last ones first. Does nothing if the data has no rarity to
     * roll.
     *
     * @param best the name of the best rarity it may get, of this mod's, if there is a limit
     */
    static void roll(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<String> best) {
        rolled(stack, registries, random, best).ifPresent(roll -> roll.write(stack));
    }

    /** The first draw on an existing item. An anvil never gets another draw of the base. */
    static void draw(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            GearSource source) {
        Optional<String> best =
                source == GearSource.CRAFTED
                        ? Optional.of(ArmorConfig.file().get().chances().craftedMaxRarity())
                        : Optional.empty();
        rolled(stack, registries, random, best)
                .ifPresent(roll -> {
                    double factor = FoundBase.of(registries, source).at(random.nextDouble());
                    roll.withBase(ArmorBase.of(Armor.materialLevel(stack), factor)).write(stack);
                    // A worn find must have at least one use left.
                    if (stack.isDamaged() && stack.getDamageValue() >= stack.getMaxDamage()) {
                        stack.setDamageValue(stack.getMaxDamage() - 1);
                    }
                });
    }

    /** The fewest gem slots a re-roll can end with, or empty if no rarity can be rolled. */
    static OptionalInt fewestGemSlots(HolderLookup.Provider registries) {
        return GearRolls.fewestGemSlots(registries, ArmorRegistries.RARITIES);
    }

    public static Optional<ItemStack> create(
            LootRequest request, HolderLookup.Provider registries, RandomSource random) {
        return create(request, registries, random, Optional.empty());
    }

    /** Pick the rarity before fitting the score, including when an operator asks for one. */
    static Optional<ItemStack> create(
            LootRequest request,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<ResourceLocation> requested) {
        Optional<EquipmentSlot> slot =
                request.type().flatMap(type -> TYPES.getOrDefault(type, Optional.empty()));
        // A piece of a named set may be asked for by its item.
        Optional<ShellArmor> shell =
                request.type()
                        .flatMap(type ->
                                Shells.PIECES.stream()
                                        .filter(piece ->
                                                BuiltInRegistries.ITEM.getKey(piece).equals(type))
                                        .findFirst());
        if (request.type().map(type -> !TYPES.containsKey(type)).orElse(false) && shell.isEmpty()
                || request.pool().isPresent()
                || request.named().isPresent()) {
            return Optional.empty();
        }
        Optional<ResourceLocation> limit =
                request.source()
                        .filter(source -> source == GearSource.CRAFTED)
                        .map(source ->
                                SlopArmor.id(
                                        ArmorConfig.file().get().chances().craftedMaxRarity()));
        Optional<Entry<Rarity>> rarity =
                requested.isPresent()
                        ? Loaded.get(registries, ArmorRegistries.RARITIES, requested.get())
                                .map(value -> new Entry<>(requested.get(), value))
                        : GearRolls.pick(
                                GearRolls.rarities(registries, ArmorRegistries.RARITIES, limit),
                                e -> e.value().weight(),
                                random);
        if (rarity.isEmpty()) {
            return Optional.empty();
        }
        List<Integer> weights = ArmorConfig.file().get().found().weights();
        List<Choice> choices = choices(registries, slot, rarity.get(), weights, random);
        shell.ifPresent(piece -> choices.removeIf(choice -> !choice.stack().is(piece)));
        if (choices.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(fit(request, registries, random, weights, choices));
    }

    private static List<Choice> choices(
            HolderLookup.Provider registries,
            Optional<EquipmentSlot> slot,
            Entry<Rarity> rarity,
            List<Integer> weights,
            RandomSource random) {
        List<Choice> choices = new ArrayList<>();
        Map<EquipmentSlot, ArmorRoll> rolls = new EnumMap<>(EquipmentSlot.class);
        for (int material = 1; material <= 3; material++) {
            if (weight(weights, material) == 0) {
                continue;
            }
            TagKey<Item> tag = TagKey.create(Registries.ITEM, SlopArmor.id("found/" + material));
            for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                ItemStack stack = new ItemStack(item);
                Optional<EquipmentSlot> worn = Armor.slot(stack);
                if (worn.isEmpty() || slot.isPresent() && !worn.equals(slot)) {
                    continue;
                }
                Shells.make(stack, material);
                Shells.find(stack, registries, random);
                ArmorRoll roll =
                        rolls.computeIfAbsent(
                                worn.get(),
                                place ->
                                        rolledAs(
                                                ArmorRoll.NONE, place, registries, random, rarity));
                choices.add(
                        new Choice(
                                stack,
                                material,
                                Armor.level(stack, worn.get()),
                                Shells.trade(stack),
                                roll));
            }
        }
        return choices;
    }

    private static ItemStack fit(
            LootRequest request,
            HolderLookup.Provider registries,
            RandomSource random,
            List<Integer> weights,
            List<Choice> choices) {
        // A score alone can ask for any find. A named source never goes outside its own range.
        List<GearSource> sources =
                request.source()
                        .map(List::of)
                        .orElseGet(() ->
                                request.score().isEmpty()
                                        ? List.of(GearSource.CHEST)
                                        : List.of(
                                                GearSource.CHEST,
                                                GearSource.STRONG_MOB,
                                                GearSource.BOSS));
        ScoreRange wanted = request.range();
        List<Choice> fitting = new ArrayList<>();
        double nearest = Double.POSITIVE_INFINITY;
        Range range = Range.ONE;
        for (GearSource source : sources) {
            Range found = FoundBase.of(registries, source);
            for (Choice choice : choices) {
                double away = choice.away(wanted, found);
                if (away < nearest) {
                    nearest = away;
                    fitting.clear();
                    range = found;
                }
                if (away == nearest && range.equals(found)) {
                    fitting.add(choice);
                }
            }
            if (nearest == 0) {
                break;
            }
        }
        // Pick the material first, so tags with many items don't come up more often.
        int material =
                GearRolls.pick(
                                fitting.stream().map(Choice::material).distinct().toList(),
                                value -> weight(weights, value),
                                random)
                        .orElseThrow();
        List<Choice> items =
                fitting.stream().filter(choice -> choice.material() == material).toList();
        Choice chosen = items.get(random.nextInt(items.size()));
        return chosen.make(wanted, range, random);
    }

    /** The last two weights used to be upgraded pieces of the third material. */
    private static int weight(List<Integer> weights, int material) {
        return material == 3
                ? weights.get(2) + weights.get(3) + weights.get(4)
                : weights.get(material - 1);
    }

    private record Choice(
            ItemStack stack,
            int material,
            double level,
            ShellMaterial.Trade trade,
            ArmorRoll roll) {
        double score(double factor) {
            return ArmorBase.of(level, factor).worth(trade, roll);
        }

        double away(ScoreRange wanted, Range found) {
            return Math.max(
                    0,
                    Math.max(wanted.min() - score(found.max()), score(found.min()) - wanted.max()));
        }

        /** Score rises with the base. Find the two ends once, then roll evenly between them. */
        double factor(double wanted, Range found) {
            double low = found.min();
            double high = found.max();
            if (wanted <= score(low)) {
                return low;
            }
            if (wanted >= score(high)) {
                return high;
            }
            for (int i = 0; i < 40; i++) {
                double middle = (low + high) / 2;
                if (score(middle) < wanted) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            return high;
        }

        ItemStack make(ScoreRange wanted, Range found, RandomSource random) {
            Range fits = new Range(factor(wanted.min(), found), factor(wanted.max(), found));
            roll.withBase(ArmorBase.of(level, fits.at(random.nextDouble()))).write(stack);
            return stack;
        }
    }
}
