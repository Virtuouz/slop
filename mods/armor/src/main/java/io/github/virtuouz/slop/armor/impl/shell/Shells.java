package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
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

    // The tiers follow iron, diamond and netherite: they last and protect as long as those.
    static final int[] DURABILITY = {15, 33, 37};
    private static final List<Holder<ArmorMaterial>> LIKE =
            List.of(ArmorMaterials.IRON, ArmorMaterials.DIAMOND, ArmorMaterials.NETHERITE);

    private static final Holder<ArmorMaterial> MATERIAL =
            Registry.registerForHolder(
                    BuiltInRegistries.ARMOR_MATERIAL,
                    SlopArmor.id("shell"),
                    new ArmorMaterial(
                            ArmorMaterials.IRON.value().defense(),
                            // As netherite: a tier I piece may well become the one that is kept.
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

    public static final ResourceLocation SHELL_TAB = SlopArmor.id("shell");
    public static final ResourceLocation LINING_TAB = SlopArmor.id("lining");

    private Shells() {}

    /** Before any world is loaded. */
    public static void register() {
        DynamicRegistries.registerSynced(SHELLS, Loaded.codec(Shell.CODEC));
        DynamicRegistries.registerSynced(LININGS, Loaded.codec(Lining.CODEC));
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopArmor.id("fit"), Fit.TYPE);
        for (ShellArmor piece : PIECES) {
            Registry.register(
                    BuiltInRegistries.ITEM,
                    SlopArmor.id("shell_" + piece.getType().getName()),
                    piece);
        }
        Families.register();
        Linings.register();
        ShellCommand.register();
        Benches.register(SHELL_TAB, new ShellTab());
        Benches.register(LINING_TAB, new LiningTab());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    for (ResourceLocation shell : ids(entries.getContext().holders(), SHELLS)) {
                        for (int tier = 1; tier <= 3; tier++) {
                            for (ShellArmor piece : PIECES) {
                                entries.accept(create(piece, shell, Optional.empty(), tier));
                            }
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

    /** A new piece. Tiers IV and V are of tier III and raised by a roll, as with any armor. */
    public static ItemStack create(
            ShellArmor piece, ResourceLocation shell, Optional<ResourceLocation> lining, int tier) {
        ItemStack stack = new ItemStack(piece);
        make(stack, tier);
        stack.set(Fit.TYPE, new Fit(shell, lining));
        return stack;
    }

    /** Gives the piece what its tier is worth: durability, armor and the rest. */
    private static void make(ItemStack stack, int tier) {
        ShellArmor piece = (ShellArmor) stack.getItem();
        int step = Math.clamp(tier, 1, 3) - 1;
        if (step == 0) {
            return;
        }
        ArmorMaterial like = LIKE.get(step).value();
        EquipmentSlot slot = piece.getEquipmentSlot();
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
        ResourceLocation id =
                ResourceLocation.withDefaultNamespace("armor." + piece.getType().getName());
        ItemAttributeModifiers.Builder gives =
                ItemAttributeModifiers.builder()
                        .add(Attributes.ARMOR, add(id, like.getDefense(piece.getType())), group)
                        .add(Attributes.ARMOR_TOUGHNESS, add(id, like.toughness()), group);
        if (like.knockbackResistance() > 0) {
            gives.add(Attributes.KNOCKBACK_RESISTANCE, add(id, like.knockbackResistance()), group);
        }
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, gives.build());
        stack.set(DataComponents.MAX_DAMAGE, piece.getType().getDurability(DURABILITY[step]));
        if (step == 2) {
            stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE);
        }
    }

    private static AttributeModifier add(ResourceLocation id, double amount) {
        return new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Picks shell and lining of a piece from loot. Without data it stays as it is. */
    public static void find(
            ItemStack stack, int tier, HolderLookup.Provider registries, RandomSource random) {
        if (!(stack.getItem() instanceof ShellArmor)) {
            return;
        }
        make(stack, tier);
        Optional<ResourceLocation> shell =
                GearRolls.pick(
                        ids(registries, SHELLS),
                        id -> shell(registries, id).orElseThrow().found(),
                        random);
        Optional<ResourceLocation> lining =
                GearRolls.pick(
                        ids(registries, LININGS),
                        id -> lining(registries, id).orElseThrow().found(),
                        random);
        shell.ifPresent(id -> stack.set(Fit.TYPE, new Fit(id, lining)));
    }

    /** What each shell comes to on somebody, with how many pieces of it they wear. */
    public static Map<ResourceLocation, Integer> worn(LivingEntity wearer) {
        Map<ResourceLocation, Integer> worn = new HashMap<>();
        for (ShellArmor piece : PIECES) {
            ItemStack stack = wearer.getItemBySlot(piece.getEquipmentSlot());
            if (stack.is(piece)) {
                worn.merge(ShellArmor.fit(stack).shell(), 1, Integer::sum);
            }
        }
        return worn;
    }
}
