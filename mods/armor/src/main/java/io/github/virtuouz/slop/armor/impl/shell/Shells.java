package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;

/** Our own armor: four items, made of a shell and a lining that data packs describe. */
public final class Shells {
    public static final ResourceKey<Registry<Loaded<Shell>>> SHELLS =
            ResourceKey.createRegistryKey(SlopArmor.id("shell"));
    public static final ResourceKey<Registry<Loaded<Lining>>> LININGS =
            ResourceKey.createRegistryKey(SlopArmor.id("lining"));

    public static final ResourceKey<Registry<Loaded<Cut>>> CUTS =
            ResourceKey.createRegistryKey(SlopArmor.id("cut"));
    public static final ResourceKey<Registry<Loaded<ShellMaterial>>> MATERIALS =
            ResourceKey.createRegistryKey(SlopArmor.id("material_family"));

    /** The crafted level, independent of the cut, the lining and whatever it rolled. */
    public static final DataComponentType<Double> LEVEL =
            DataComponentType.<Double>builder()
                    .persistent(Codec.DOUBLE)
                    .networkSynchronized(ByteBufCodecs.DOUBLE)
                    .build();

    static final int IRON_DURABILITY = 15;

    private static final Holder<ArmorMaterial> MATERIAL =
            Registry.registerForHolder(
                    BuiltInRegistries.ARMOR_MATERIAL,
                    SlopArmor.id("shell"),
                    new ArmorMaterial(
                            ArmorMaterials.IRON.value().defense(),
                            // As netherite: an iron piece may well become the one that is kept.
                            15,
                            SoundEvents.ARMOR_EQUIP_GENERIC,
                            () -> Ingredient.EMPTY,
                            List.of(),
                            0,
                            0));

    public static final ShellArmor HELMET = new ShellArmor(MATERIAL, ArmorItem.Type.HELMET);
    public static final ShellArmor CHESTPLATE = new ShellArmor(MATERIAL, ArmorItem.Type.CHESTPLATE);
    public static final ShellArmor LEGGINGS = new ShellArmor(MATERIAL, ArmorItem.Type.LEGGINGS);
    public static final ShellArmor BOOTS = new ShellArmor(MATERIAL, ArmorItem.Type.BOOTS);
    public static final List<ShellArmor> PIECES = List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS);

    public static final ResourceLocation LINING_TAB = SlopArmor.id("lining");
    public static final ResourceLocation SHELL_TAB = SlopArmor.id("shell");

    private Shells() {}

    /** Before any world is loaded. */
    public static void register() {
        DynamicRegistries.registerSynced(SHELLS, Loaded.codec(Shell.CODEC));
        DynamicRegistries.registerSynced(LININGS, Loaded.codec(Lining.CODEC));
        DynamicRegistries.registerSynced(CUTS, Loaded.codec(Cut.CODEC));
        DynamicRegistries.registerSynced(MATERIALS, Loaded.codec(ShellMaterial.CODEC));
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopArmor.id("fit"), Fit.TYPE);
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopArmor.id("level"), LEVEL);
        for (ShellArmor piece : PIECES) {
            Registry.register(
                    BuiltInRegistries.ITEM,
                    SlopArmor.id("shell_" + piece.getType().getName()),
                    piece);
        }
        Families.register();
        Linings.register();
        ShellCommand.register();
        Benches.register(LINING_TAB, new LiningTab());
        Benches.register(SHELL_TAB, new ShellTab());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    for (ResourceLocation shell : ids(entries.getContext().holders(), SHELLS)) {
                        // The same as at the crafting table.
                        for (ShellArmor piece : PIECES) {
                            entries.accept(create(piece, shell, Optional.empty(), ArmorBase.IRON));
                        }
                    }
                });
    }

    public static Optional<Shell> shell(HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, SHELLS, id);
    }

    public static Optional<Lining> lining(HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, LININGS, id);
    }

    public static Optional<Cut> cut(HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, CUTS, id);
    }

    public static Optional<ShellMaterial> material(
            HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, MATERIALS, id);
    }

    /** What a pack's author should hear about. */
    public static void report(HolderLookup.Provider registries, List<String> problems) {
        Loaded.report(registries, SHELLS, problems);
        Loaded.report(registries, LININGS, problems);
        Loaded.report(registries, CUTS, problems);
        Loaded.report(registries, MATERIALS, problems);
    }

    /** The model of a piece. Without data for it, the name of its shell or cut. */
    public static ResourceLocation look(HolderLookup.Provider registries, Fit fit) {
        return fit.parts()
                .map(parts ->
                        cut(registries, parts.cut())
                                .map(cut -> cut.look(parts.material()))
                                .orElse(parts.cut()))
                .orElseGet(() -> {
                    ResourceLocation id = fit.shell().orElseThrow();
                    return shell(registries, id).map(Shell::look).orElse(id);
                });
    }

    public static Optional<Weight> weight(HolderLookup.Provider registries, Fit fit) {
        return fit.parts()
                .map(parts -> cut(registries, parts.cut()).map(Cut::weight))
                .orElseGet(
                        () -> fit.shell().flatMap(id -> shell(registries, id)).map(Shell::weight));
    }

    static Optional<Ingredient> repair(HolderLookup.Provider registries, Fit fit) {
        return fit.parts()
                .map(parts -> material(registries, parts.material()).map(ShellMaterial::repair))
                .orElseGet(
                        () -> fit.shell().flatMap(id -> shell(registries, id)).map(Shell::repair));
    }

    /** What the material of this piece gains and pays now. Sets and other armor do neither. */
    public static ShellMaterial.Trade trade(ItemStack stack) {
        HolderLookup.Provider registries = ArmorRegistries.current();
        return registries == null || !(stack.getItem() instanceof ShellArmor)
                ? ShellMaterial.Trade.NONE
                : trade(registries, ShellArmor.fit(stack));
    }

    /** The trait of the metal it is made of. A named set has none, as its bonuses are its own. */
    public static Optional<ResourceLocation> trait(
            HolderLookup.Provider registries, ItemStack stack) {
        return stack.getItem() instanceof ShellArmor
                ? ShellArmor.fit(stack)
                        .parts()
                        .flatMap(parts -> material(registries, parts.material()))
                        .flatMap(ShellMaterial::trait)
                : Optional.empty();
    }

    static ShellMaterial.Trade trade(HolderLookup.Provider registries, Fit fit) {
        return fit.parts()
                .flatMap(parts -> material(registries, parts.material()))
                .map(material -> material.trade(ArmorSpells.exist()))
                .orElse(ShellMaterial.Trade.NONE);
    }

    /** What everything somebody wears gains and pays together. */
    public static ShellMaterial.Trade trade(LivingEntity wearer) {
        ShellMaterial.Trade sum = ShellMaterial.Trade.NONE;
        for (ShellArmor piece : PIECES) {
            ItemStack stack = wearer.getItemBySlot(piece.getEquipmentSlot());
            ShellMaterial.Trade trade = trade(stack);
            if (stack.is(piece) && !trade.equals(ShellMaterial.Trade.NONE)) {
                sum = sum.and(trade);
            }
        }
        return sum;
    }

    /** All that could be read, in the same order everywhere. */
    static <T> List<ResourceLocation> ids(
            HolderLookup.Provider registries, ResourceKey<Registry<Loaded<T>>> registry) {
        return registries.lookup(registry).stream()
                .flatMap(lookup -> lookup.listElements())
                .filter(holder -> holder.value().value().isPresent())
                .map(holder -> holder.key().location())
                .sorted()
                .toList();
    }

    /** A new piece with the protection of its material. */
    public static ItemStack create(
            ShellArmor piece,
            ResourceLocation shell,
            Optional<ResourceLocation> lining,
            double level) {
        ItemStack stack = new ItemStack(piece);
        make(stack, level);
        stack.set(Fit.TYPE, new Fit(shell, lining));
        return stack;
    }

    /** A new piece that belongs to no set. */
    public static ItemStack create(
            HolderLookup.Provider registries,
            ShellArmor piece,
            Fit.Parts parts,
            Optional<ResourceLocation> lining,
            double level) {
        ItemStack stack = new ItemStack(piece);
        make(stack, level);
        dress(registries, stack, new Fit(parts.cut(), parts.material(), lining));
        return stack;
    }

    /** For a piece without wear: its shell and lining, and how long that lasts. */
    private static void dress(HolderLookup.Provider registries, ItemStack stack, Fit fit) {
        ItemStack plain = stack.copy();
        // Sets change nothing, so this is what the material itself is worth.
        plain.set(Fit.TYPE, Fit.DEFAULT);
        stack.set(Fit.TYPE, fit);
        refit(registries, plain, stack);
    }

    /** The same piece of another material, for an upgrade. */
    public static Optional<ItemStack> withMaterial(
            HolderLookup.Provider registries, ItemStack armor, ResourceLocation id) {
        Fit fit = ShellArmor.fit(armor);
        if (fit.parts().isEmpty() || material(registries, id).isEmpty()) {
            return Optional.empty();
        }
        ItemStack result = armor.copy();
        result.set(Fit.TYPE, fit.withParts(new Fit.Parts(fit.parts().get().cut(), id)));
        refit(registries, armor, result);
        return Optional.of(result);
    }

    /** A new material can set a level or change how long a piece lasts. */
    static void refit(HolderLookup.Provider registries, ItemStack before, ItemStack after) {
        double was = trade(registries, ShellArmor.fit(before)).durability();
        double is = trade(registries, ShellArmor.fit(after)).durability();
        Optional<ResourceLocation> previous =
                ShellArmor.fit(before).parts().map(Fit.Parts::material);
        Optional<Double> level =
                ShellArmor.fit(after)
                        .parts()
                        .map(Fit.Parts::material)
                        .filter(id -> !previous.equals(Optional.of(id)))
                        .flatMap(id -> material(registries, id))
                        .flatMap(ShellMaterial::level)
                        .filter(next -> next != Armor.materialLevel(before));
        level.ifPresent(next -> make(after, next));
        if (was != is || level.isPresent()) {
            // Always from the original, so swapping back and forth never adds up.
            int whole = durability((ShellArmor) after.getItem(), Armor.materialLevel(after));
            after.set(DataComponents.MAX_DAMAGE, Math.max(1, (int) Math.round(whole * is)));
        }
    }

    /** Interpolate the crafted numbers. ArmorBase applies the find as on any other item. */
    public static void make(ItemStack stack, double level) {
        if (!(stack.getItem() instanceof ShellArmor piece)) {
            return;
        }
        level = Math.clamp(level, ArmorBase.IRON, ArmorBase.NETHERITE);
        if (level == ArmorBase.IRON
                && !stack.has(LEVEL)
                && stack.getOrDefault(
                                DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                        .modifiers()
                        .isEmpty()) {
            return;
        }
        stack.set(LEVEL, level);
        ArmorItem.Type type = piece.getType();
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(piece.getEquipmentSlot());
        ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + type.getName());
        ArmorMaterial iron = ArmorMaterials.IRON.value();
        ArmorMaterial diamond = ArmorMaterials.DIAMOND.value();
        ArmorMaterial netherite = ArmorMaterials.NETHERITE.value();
        double armor =
                at(
                        level,
                        iron.getDefense(type),
                        diamond.getDefense(type),
                        netherite.getDefense(type));
        double toughness = at(level, iron.toughness(), diamond.toughness(), netherite.toughness());
        double knockback =
                at(
                        level,
                        iron.knockbackResistance(),
                        diamond.knockbackResistance(),
                        netherite.knockbackResistance());
        ItemAttributeModifiers.Builder gives =
                ItemAttributeModifiers.builder()
                        .add(Attributes.ARMOR, add(id, armor), group)
                        .add(Attributes.ARMOR_TOUGHNESS, add(id, toughness), group);
        if (knockback > 0) {
            gives.add(Attributes.KNOCKBACK_RESISTANCE, add(id, knockback), group);
        }
        ItemAttributeModifiers previous =
                stack.getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (ItemAttributeModifiers.Entry entry : previous.modifiers()) {
            if (!entry.modifier().is(id)
                    || entry.slot() != group
                    || !(entry.attribute().equals(Attributes.ARMOR)
                            || entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)
                            || entry.attribute().equals(Attributes.KNOCKBACK_RESISTANCE))) {
                gives.add(entry.attribute(), entry.modifier(), entry.slot());
            }
        }
        stack.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                gives.build().withTooltip(previous.showInTooltip()));
        stack.set(DataComponents.MAX_DAMAGE, durability(piece, level));
        if (level == ArmorBase.NETHERITE) {
            stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE);
        } else {
            stack.remove(DataComponents.FIRE_RESISTANT);
        }
        Armor.upgraded(stack);
    }

    private static double at(double level, double iron, double diamond, double netherite) {
        return level <= ArmorBase.DIAMOND
                ? iron + (level - ArmorBase.IRON) * (diamond - iron)
                : diamond + (level - ArmorBase.DIAMOND) * (netherite - diamond);
    }

    private static int durability(ShellArmor piece, double level) {
        ArmorItem.Type type = piece.getType();
        return (int)
                Math.round(
                        at(
                                level,
                                type.getDurability(IRON_DURABILITY),
                                type.getDurability(33),
                                type.getDurability(37)));
    }

    private static AttributeModifier add(ResourceLocation id, double amount) {
        return new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Picks shell and lining of a piece from loot. Without data it stays as it is. */
    public static void find(
            ItemStack stack, HolderLookup.Provider registries, RandomSource random) {
        if (!(stack.getItem() instanceof ShellArmor)) {
            return;
        }
        List<ResourceLocation> shells = ids(registries, SHELLS);
        List<ResourceLocation> cuts =
                ArmorConfig.file().get().freePieces() ? ids(registries, CUTS) : List.of();
        Optional<Integer> pick =
                GearRolls.pick(
                        IntStream.range(0, shells.size() + cuts.size()).boxed().toList(),
                        i ->
                                i < shells.size()
                                        ? shell(registries, shells.get(i)).orElseThrow().found()
                                        : cut(registries, cuts.get(i - shells.size()))
                                                .orElseThrow()
                                                .found(),
                        random);
        if (pick.isPresent() && pick.get() >= shells.size()) {
            findFree(stack, cuts.get(pick.get() - shells.size()), registries, random);
            return;
        }
        Optional<ResourceLocation> shell = pick.map(shells::get);
        Optional<ResourceLocation> lining =
                GearRolls.pick(
                        ids(registries, LININGS),
                        id -> lining(registries, id).orElseThrow().found(),
                        random);
        shell.ifPresent(id -> stack.set(Fit.TYPE, new Fit(id, lining)));
    }

    /** Material and lining go by what the cut and the lining usually come with. */
    private static void findFree(
            ItemStack stack,
            ResourceLocation id,
            HolderLookup.Provider registries,
            RandomSource random) {
        Cut cut = cut(registries, id).orElseThrow();
        // A metal with a level is only found where other armor of that level is.
        double level = Armor.materialLevel(stack);
        ResourceLocation material =
                GearRolls.pick(
                                ids(registries, MATERIALS).stream()
                                        .filter(each ->
                                                material(registries, each)
                                                        .flatMap(ShellMaterial::level)
                                                        .filter(of ->
                                                                Math.round(of) != Math.round(level))
                                                        .isEmpty())
                                        .toList(),
                                each ->
                                        Usual.weight(
                                                material(registries, each).orElseThrow().foundNow(),
                                                cut.materials(),
                                                each),
                                random)
                        .orElse(MaterialFamily.METAL);
        Optional<ResourceLocation> lining =
                GearRolls.pick(
                        ids(registries, LININGS),
                        each -> {
                            Lining found = lining(registries, each).orElseThrow();
                            return Usual.weight(found.found(), found.materials(), material);
                        },
                        random);
        dress(registries, stack, new Fit(id, material, lining));
    }

    /** The fixed shells on somebody, with how many pieces of each they wear. */
    public static Map<ResourceLocation, Integer> worn(LivingEntity wearer) {
        Map<ResourceLocation, Integer> worn = new HashMap<>();
        for (ShellArmor piece : PIECES) {
            ItemStack stack = wearer.getItemBySlot(piece.getEquipmentSlot());
            if (stack.is(piece)) {
                ShellArmor.fit(stack).shell().ifPresent(id -> worn.merge(id, 1, Integer::sum));
            }
        }
        return worn;
    }
}
