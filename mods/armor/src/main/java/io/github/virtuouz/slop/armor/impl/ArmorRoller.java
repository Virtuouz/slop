package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearRolls.EffectChoice;
import io.github.virtuouz.slop.core.api.gear.GearRolls.Entry;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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

    private static final int TRIES = 20;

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
        return rolledAs(
                stack,
                registries,
                random,
                GearRolls.pick(
                        GearRolls.rarities(
                                registries, ArmorRegistries.RARITIES, best.map(SlopArmor::id)),
                        e -> e.value().weight(),
                        random));
    }

    private static Optional<ArmorRoll> rolledAs(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            Optional<Entry<Rarity>> rarity) {
        ArmorRoll before = Armor.roll(stack);
        Optional<EquipmentSlot> slot = Armor.slot(stack);
        if (slot.isEmpty() || rarity.isEmpty()) {
            return Optional.empty();
        }
        Rarity found = rarity.get().value();
        List<ResourceLocation> gems = before.gems();
        return Optional.of(
                new ArmorRoll(
                        before.tier(),
                        Optional.of(rarity.get().id()),
                        effects(registries, slot.get(), found.effects(), random),
                        List.copyOf(gems.subList(0, Math.min(gems.size(), found.gems())))));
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

    /** The same with this rarity. False if there is none with this ID. */
    static boolean roll(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            ResourceLocation rarity) {
        Optional<ArmorRoll> roll =
                rolledAs(
                        stack,
                        registries,
                        random,
                        Loaded.get(registries, ArmorRegistries.RARITIES, rarity)
                                .map(found -> new Entry<>(rarity, found)));
        roll.ifPresent(made -> made.write(stack));
        return roll.isPresent();
    }

    /** The fewest gem slots a re-roll can end with, or empty if no rarity can be rolled. */
    static OptionalInt fewestGemSlots(HolderLookup.Provider registries) {
        return GearRolls.fewestGemSlots(registries, ArmorRegistries.RARITIES);
    }

    /**
     * A rolled piece, or empty if the request isn't for armor. The item comes from the tag {@code
     * slop_armor:found/1} to {@code found/3}; the best two steps are pieces of the last one,
     * raised. Which step it is goes by the score that is asked for.
     */
    public static Optional<ItemStack> create(
            LootRequest request, HolderLookup.Provider registries, RandomSource random) {
        Optional<EquipmentSlot> slot =
                request.type().flatMap(type -> TYPES.getOrDefault(type, Optional.empty()));
        if (request.type().map(type -> !TYPES.containsKey(type)).orElse(false)
                || request.pool().isPresent()
                || request.named().isPresent()) {
            return Optional.empty();
        }
        ScoreRange wanted = request.range();
        ItemStack closest = ItemStack.EMPTY;
        double away = Double.POSITIVE_INFINITY;
        // What effects add is only known once it is rolled, so a piece that misses is made again.
        for (int i = 0; i < TRIES && away > 0; i++) {
            ItemStack stack = create(wanted, slot, registries, random);
            if (stack.isEmpty()) {
                break;
            }
            double misses = wanted.away(Armor.score(stack).orElse(0));
            if (misses < away) {
                closest = stack;
                away = misses;
            }
        }
        return closest.isEmpty() ? Optional.empty() : Optional.of(closest);
    }

    /** One of the steps, and an item of it. */
    private record Choice(ItemStack stack, int step, double score) {}

    private static ItemStack create(
            ScoreRange wanted,
            Optional<EquipmentSlot> slot,
            HolderLookup.Provider registries,
            RandomSource random) {
        List<Integer> weights = ArmorConfig.file().get().found().weights();
        List<Choice> choices =
                IntStream.rangeClosed(1, weights.size())
                        .filter(step -> weights.get(step - 1) > 0)
                        .boxed()
                        .flatMap(step -> choices(step, slot))
                        .toList();
        double nearest =
                choices.stream().mapToDouble(choice -> wanted.away(choice.score())).min().orElse(0);
        List<Choice> fitting =
                choices.stream().filter(choice -> wanted.away(choice.score()) <= nearest).toList();
        // First the step, or one with many items would come up more often.
        Optional<Integer> step =
                GearRolls.pick(
                        fitting.stream().map(Choice::step).distinct().toList(),
                        found -> weights.get(found - 1),
                        random);
        if (step.isEmpty()) {
            return ItemStack.EMPTY;
        }
        List<Choice> items =
                fitting.stream().filter(choice -> choice.step() == step.get()).toList();
        ItemStack stack = items.get(random.nextInt(items.size())).stack();
        Shells.find(stack, step.get(), registries, random);
        roll(stack, registries, random, Optional.empty());
        return stack;
    }

    private static Stream<Choice> choices(int step, Optional<EquipmentSlot> slot) {
        TagKey<Item> tag =
                TagKey.create(Registries.ITEM, SlopArmor.id("found/" + Math.min(3, step)));
        return BuiltInRegistries.ITEM.getTag(tag).stream()
                .flatMap(holders -> holders.stream())
                .map(ItemStack::new)
                .filter(stack -> Armor.slot(stack).isPresent())
                .filter(stack -> slot.isEmpty() || Armor.slot(stack).equals(slot))
                .map(stack -> {
                    Shells.make(stack, step);
                    if (step > 3) {
                        new ArmorRoll(Optional.of(step), Optional.empty(), List.of(), List.of())
                                .write(stack);
                    }
                    return new Choice(stack, step, Armor.score(stack).orElseThrow());
                });
    }
}
