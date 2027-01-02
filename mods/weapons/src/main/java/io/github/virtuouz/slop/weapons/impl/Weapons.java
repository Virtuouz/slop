package io.github.virtuouz.slop.weapons.impl;

import com.google.common.collect.MapMaker;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.score.EffectShare;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponBase;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Writes what a weapon does into vanilla's components, from what was rolled and today's data. */
public final class Weapons {
    static final ResourceLocation REACH =
            ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "reach");
    private static final ResourceLocation MATERIAL =
            ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "material");
    // What a player does without a weapon; vanilla's modifiers add to it.
    static final double PLAYER_DAMAGE = 1;
    static final double PLAYER_ATTACK_SPEED = 4;
    static final double PLAYER_REACH = 3;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Weapons() {}

    public static WeaponData data(ItemStack stack) {
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component != null) {
            return component.data().orElse(WeaponData.PLAIN);
        }
        // Another weapon's score isn't stored: it follows the item's damage and speed.
        return OtherRoll.read(stack)
                .map(roll ->
                        new WeaponData(
                                Optional.of(0.0),
                                roll.base(),
                                roll.rarity(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                roll.effects(),
                                roll.gems(),
                                Optional.empty(),
                                WeaponData.VERSION))
                .orElse(WeaponData.PLAIN);
    }

    /** Whether this is vanilla's or another mod's weapon with a roll. */
    public static boolean isRolled(ItemStack stack) {
        return !(stack.getItem() instanceof WeaponItem) && OtherRoll.present(stack);
    }

    static void write(ItemStack stack, WeaponData data) {
        if (stack.getItem() instanceof WeaponItem
                || stack.getItem() instanceof MagicWeaponItem
                || stack.getItem() instanceof LooseBlade) {
            stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        } else {
            new OtherRoll(data.rarity(), data.effects(), data.gems(), data.base()).write(stack);
        }
    }

    /**
     * What it is worth to loot as a whole, of our own weapons and others. Players never see it.
     * Empty if it is no weapon.
     */
    public static OptionalDouble score(ItemStack stack, HolderLookup.Provider registries) {
        return stack.getItem() instanceof WeaponItem
                ? OptionalDouble.of(
                        Strength.score(registries, data(stack), WeaponRegistries.curve(registries)))
                : OtherKinds.score(stack, data(stack));
    }

    /** Which drawing its parts have, from 1 to 5. Its score has no part in that. */
    public static int form(ItemStack stack, HolderLookup.Provider registries) {
        return Rarity.form(registries, WeaponRegistries.RARITIES, data(stack).rarity());
    }

    private static ScoreSettings settings(
            HolderLookup.Provider registries, Network.Settings shared) {
        return new ScoreSettings(
                WeaponRegistries.curve(registries), shared.powerScale(), shared.maxShare());
    }

    /** Used up, but kept: it does next to nothing until it is repaired. */
    public static boolean isBroken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    /** What repairs the weapon: the blade's material. */
    public static Optional<Material> material(HolderLookup.Provider registries, ItemStack stack) {
        return material(registries, stack, Part.Slot.BLADE);
    }

    static Optional<Material> material(
            HolderLookup.Provider registries, ItemStack stack, Part.Slot slot) {
        return data(stack)
                .material(slot)
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id));
    }

    /** Two thirds of the blade's and one third of the handle's, or empty without a material. */
    public static OptionalInt durability(HolderLookup.Provider registries, ItemStack stack) {
        Optional<Material> blade = material(registries, stack);
        if (blade.isEmpty()) {
            return OptionalInt.empty();
        }
        Material handle = material(registries, stack, Part.Slot.HANDLE).orElse(blade.get());
        return OptionalInt.of(
                (int)
                        Math.round(
                                Trade.mix(
                                                durability(registries, blade.get()),
                                                durability(registries, handle))
                                        * rolled(stack).durability()));
    }

    /** What the weapon rolled, or the plain numbers of a crafted one. */
    static Base rolled(ItemStack stack) {
        return data(stack).base().orElse(Base.CRAFTED);
    }

    private static double durability(HolderLookup.Provider registries, Material material) {
        // The same with and without Slop Combat.
        return material.durability()
                * Trades.of(registries, material, true, LesserSpells.exist()).durability();
    }

    /** Whether this kind of weapon takes both hands, before what is on this one. */
    public static boolean twoHanded(HolderLookup.Provider registries, ItemStack stack) {
        var entry = WeaponEntries.of(stack);
        if (entry != null && entry.twoHanded()) return true;
        return Kinds.of(registries).of(stack.getItem()).map(Kinds.Kind::twoHanded).orElse(false);
    }

    static Optional<Named> named(HolderLookup.Provider registries, ItemStack stack) {
        return data(stack)
                .named()
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.NAMED, id));
    }

    /**
     * Brings a weapon's vanilla components up to date. Nothing is written that is already right,
     * and a weapon whose type has no data keeps what it has.
     */
    public static void refresh(ItemStack stack, HolderLookup.Provider registries) {
        refresh(stack, registries, Network.Settings.own());
    }

    /** The same with these settings, for a preview in the player's game. */
    public static void refresh(
            ItemStack stack, HolderLookup.Provider registries, Network.Settings settings) {
        // Nothing of another item is ever rewritten.
        if (!(stack.getItem() instanceof WeaponItem)) {
            return;
        }
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component != null && component.data().isEmpty()) {
            warn("A broken weapon became a plain one: " + component.error());
        }
        // Its name follows the data. A rename at the anvil still covers it.
        named(registries, stack)
                .filter(named -> !named.name().equals(stack.get(DataComponents.ITEM_NAME)))
                .ifPresent(named -> stack.set(DataComponents.ITEM_NAME, named.name()));
        Kinds kinds = Kinds.of(registries);
        Optional<Kinds.Kind> kind = kinds.of(stack.getItem());
        if (kind.isEmpty()) {
            return;
        }

        OptionalInt durability = durability(registries, stack);
        if (durability.isPresent() && stack.getMaxDamage() != durability.getAsInt()) {
            boolean usedUp = isBroken(stack);
            stack.set(DataComponents.MAX_DAMAGE, durability.getAsInt());
            // Changed data may make it weaker, but doesn't break it.
            stack.setDamageValue(
                    usedUp
                            ? stack.getDamageValue()
                            : Math.min(stack.getDamageValue(), durability.getAsInt() - 1));
        }

        boolean broken = isBroken(stack);
        Numbers known = component == null ? null : NUMBERS.get(component);
        ItemAttributeModifiers modifiers;
        if (known != null && known.isFor(kinds, kind.get(), settings, broken)) {
            modifiers = known.modifiers();
        } else {
            Loadout loadout = loadout(stack, registries, kind.get(), settings);
            modifiers =
                    modifiers(
                            loadout,
                            broken,
                            !kind.get().type().ranged()
                                    && !(stack.getItem() instanceof CastingWeapon));
            // Whether one such effect works is up to the combat engine's settings.
            if (component != null
                    && loadout.effects().stream()
                            .flatMap(effect -> effect.data().stream())
                            .noneMatch(EffectData::oneHanded)) {
                NUMBERS.put(component, new Numbers(kinds, kind.get(), settings, broken, modifiers));
            }
        }
        if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        }
    }

    /** What a weapon does, worked out once for as long as nothing it goes by changes. */
    private record Numbers(
            Kinds kinds,
            Kinds.Kind kind,
            Network.Settings settings,
            boolean broken,
            ItemAttributeModifiers modifiers) {
        private boolean isFor(
                Kinds nowKinds, Kinds.Kind nowKind, Network.Settings now, boolean nowBroken) {
            return kinds == nowKinds
                    && kind == nowKind
                    && broken == nowBroken
                    && settings.equals(now);
        }
    }

    // By the component object, which never changes: another roll is another object.
    private static final Map<WeaponComponent, Numbers> NUMBERS =
            new MapMaker().weakKeys().makeMap();

    private record Loadout(
            WeaponStats stats, double reach, Trade trade, List<GearEffect> effects) {}

    /** The effects of the weapon, or none if the stack is no weapon. */
    public static List<GearEffect> effects(ItemStack stack, HolderLookup.Provider registries) {
        if (data(stack).effects().isEmpty()) {
            return List.of();
        }
        return effects(stack, registries, Network.Settings.own());
    }

    /** The same with the settings the server sent, for the tooltip. */
    static List<GearEffect> shownEffects(ItemStack stack, HolderLookup.Provider registries) {
        return effects(stack, registries, Network.shown());
    }

    /**
     * Whether an effect or a gem of the weapon lets one hand hold it. Worked out anew each time, so
     * a re-roll or a gem taken out ends it at once. Without Slop Combat nothing does.
     */
    public static boolean oneHanded(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.getItem() instanceof CastingWeapon
                || !CombatSignals.isActive()
                || stack.isEmpty()
                || isBroken(stack)) {
            return false;
        }
        WeaponData data = data(stack);
        boolean effect =
                data.effects().stream()
                        .anyMatch(rolled ->
                                Gear.effect(registries, rolled.id())
                                        .filter(found ->
                                                found.oneHanded()
                                                        && GearEffect.unable(
                                                                        found,
                                                                        GearSlot.WEAPON,
                                                                        true)
                                                                .isEmpty())
                                        .isPresent());
        if (effect || data.gems().isEmpty()) {
            return effect;
        }
        int slots = Gems.slots(registries, stack, Network.shown().gemsPerWeapon());
        return data.gems().stream()
                .limit(slots)
                .anyMatch(gem ->
                        Gear.gem(registries, gem)
                                .filter(found ->
                                        found.slots().contains(Gems.kind(registries, stack)))
                                .filter(found -> found.behavior().oneHanded())
                                .isPresent());
    }

    static List<GearEffect> effects(
            ItemStack stack, HolderLookup.Provider registries, Network.Settings shared) {
        if (isRolled(stack)) {
            // Its damage stays what it is, so its effects work at a part of their strength.
            WeaponBase base = new WeaponBase(Math.max(0.01, OtherKinds.hand(stack).speed()), 1, 1);
            ScoreSettings settings = settings(registries, shared);
            double power = settings.curve().budget(OtherKinds.place(stack, settings));
            return loadout(stack, registries, Optional.empty(), base, List.of(), power, shared)
                    .effects()
                    .stream()
                    .map(effect ->
                            new GearEffect(
                                    effect.id(),
                                    effect.data(),
                                    effect.strength()
                                            * shared.effectPower()
                                            * effect.data()
                                                    .map(EffectData::otherWeapons)
                                                    .orElse(1.0),
                                    effect.asleep()))
                    .toList();
        }
        return Kinds.of(registries)
                .of(stack.getItem())
                .map(kind -> loadout(stack, registries, kind, shared).effects())
                .orElse(List.of());
    }

    /** What the shapes of its parts do by themselves. They pay for it with their share. */
    static List<GearEffect> ofParts(
            ItemStack stack, HolderLookup.Provider registries, boolean engine) {
        Optional<Component> broken =
                isBroken(stack)
                        ? Optional.of(Component.translatable("tooltip.slop_weapons.asleep.broken"))
                        : Optional.empty();
        return parts(data(stack), registries).stream()
                .flatMap(part -> part.effect().stream())
                .map(id -> {
                    Optional<EffectData> effect = Gear.effect(registries, id);
                    return new GearEffect(
                            id,
                            effect,
                            1,
                            broken.or(() ->
                                    effect.flatMap(data ->
                                            GearEffect.unable(data, GearSlot.WEAPON, engine))));
                })
                .toList();
    }

    private static List<Part> parts(WeaponData data, HolderLookup.Provider registries) {
        return List.of(data.blade(), data.handle()).stream()
                .flatMap(Optional::stream)
                .flatMap(
                        id -> WeaponRegistries.get(registries, WeaponRegistries.PARTS, id).stream())
                .toList();
    }

    /** What type and parts give the weapon before its score, whatever it is made of. */
    static WeaponBase base(ItemStack stack, HolderLookup.Provider registries, WeaponType type) {
        return base(stack, registries, type, Trade.NONE);
    }

    private static WeaponBase base(
            ItemStack stack, HolderLookup.Provider registries, WeaponType type, Trade trade) {
        double speedFactor = 1;
        for (Part part : parts(data(stack), registries)) {
            speedFactor *= part.speedFactor();
        }
        return new WeaponBase(type.attackSpeed(), speedFactor, type.damageFactor(), trade.damage());
    }

    private static Loadout loadout(
            ItemStack stack,
            HolderLookup.Provider registries,
            Kinds.Kind kind,
            Network.Settings shared) {
        WeaponData data = data(stack);
        Trade trade = Trades.acting(registries, stack, shared.engine());
        List<Double> shares = new ArrayList<>();
        double reach = 0;
        for (Part part : parts(data, registries)) {
            shares.add(part.share());
            reach += part.reach();
        }
        Loadout loadout =
                loadout(
                        stack,
                        registries,
                        Optional.of(kind),
                        base(stack, registries, kind.type(), trade),
                        shares,
                        Strength.power(registries, data, WeaponRegistries.curve(registries)),
                        shared);
        Base rolled = rolled(stack);
        return new Loadout(
                faster(loadout.stats(), rolled.speed()),
                reach + (PLAYER_REACH + reach) * (rolled.reach() - 1),
                trade,
                loadout.effects());
    }

    /**
     * Another attack speed with the same damage per hit. What would be faster or slower than a
     * weapon can be goes into the damage instead, so that nothing rolled is lost.
     */
    static WeaponStats faster(WeaponStats stats, double factor) {
        if (factor == 1) {
            return stats;
        }
        double wanted = stats.attackSpeed() * factor;
        double speed = Math.clamp(wanted, WeaponBase.MIN_ATTACK_SPEED, WeaponBase.MAX_ATTACK_SPEED);
        return new WeaponStats(stats.damage() * wanted / speed, speed, stats.effects());
    }

    private static Loadout loadout(
            ItemStack stack,
            HolderLookup.Provider registries,
            Optional<Kinds.Kind> kind,
            WeaponBase base,
            List<Double> shares,
            double power,
            Network.Settings shared) {
        WeaponData data = data(stack);
        ScoreSettings settings = settings(registries, shared);

        // One of each, and only those that can act cost damage.
        Map<ResourceLocation, Double> rolled = new LinkedHashMap<>();
        data.effects().forEach(effect -> rolled.putIfAbsent(effect.id(), effect.share()));
        Map<ResourceLocation, EffectData> found = new HashMap<>();
        Map<ResourceLocation, Component> sleeping = new HashMap<>();
        List<ResourceLocation> awake = new ArrayList<>();
        List<EffectShare> costs = new ArrayList<>();
        boolean broken = isBroken(stack);
        rolled.forEach((id, share) -> {
            Optional<EffectData> effect = Gear.effect(registries, id);
            if (effect.isEmpty()) {
                return;
            }
            found.put(id, effect.get());
            Optional<Component> reason =
                    broken
                            ? Optional.of(
                                    Component.translatable("tooltip.slop_weapons.asleep.broken"))
                            : GearEffect.unable(effect.get(), GearSlot.WEAPON, shared.engine())
                                    .or(() ->
                                            kind.flatMap(ofKind ->
                                                    unfit(
                                                            effect.get(),
                                                            ofKind,
                                                            stack,
                                                            registries)));
            if (reason.isPresent()) {
                sleeping.put(id, reason.get());
            }
            // A broken weapon does no damage anyway, so its shares don't matter.
            if (reason.isEmpty()) {
                awake.add(id);
                costs.add(
                        EffectShare.rolled(share, effect.get().price().price())
                                .withMaximum(
                                        effect.get().maximum().orElse(Double.POSITIVE_INFINITY)));
            }
        });
        WeaponStats stats =
                Scores.buildOrPlain(settings, power, base, shares, costs, Weapons::warn);

        List<GearEffect> effects = new ArrayList<>();
        rolled.forEach((id, share) -> {
            EffectData effect = found.get(id);
            int index = awake.indexOf(id);
            double strength = 0;
            Optional<Component> reason = Optional.ofNullable(sleeping.get(id));
            if (index >= 0 && index < stats.effects().size()) {
                strength = stats.effects().get(index).value();
            } else if (effect != null) {
                strength =
                        Math.min(
                                share
                                        * power
                                        * settings.powerScale()
                                        / effect.price()
                                                .price()
                                                .pointsPerUnit(base.hitsPerSecond()),
                                effect.maximum().orElse(Double.POSITIVE_INFINITY));
                // The numbers are broken, so nothing may act.
                if (reason.isEmpty()) {
                    reason =
                            Optional.of(
                                    Component.translatable("tooltip.slop_weapons.asleep.broken"));
                }
            }
            effects.add(new GearEffect(id, Optional.ofNullable(effect), strength, reason));
        });
        return new Loadout(stats, 0, Trade.NONE, effects);
    }

    /**
     * Why an effect does nothing on this kind of weapon, if so. Only a swapped part can bring it
     * there, and another one wakes it again.
     */
    private static Optional<Component> unfit(
            EffectData effect, Kinds.Kind kind, ItemStack stack, HolderLookup.Provider registries) {
        if (Kinds.of(registries).isLeftOver(kind, effect)) {
            return Optional.of(
                    Component.translatable(
                            "tooltip.slop_weapons.asleep.kind", stack.getItem().getDescription()));
        }
        return effect.oneHanded()
                        && registries instanceof RegistryAccess access
                        && !DualWield.twoHanded(access, stack)
                ? Optional.of(Component.translatable("tooltip.slop_weapons.asleep.one_handed"))
                : Optional.empty();
    }

    static WeaponStats shot(
            ItemStack stack, HolderLookup.Provider registries, Network.Settings settings) {
        return Kinds.of(registries)
                .of(stack.getItem())
                .map(kind -> loadout(stack, registries, kind, settings).stats())
                .orElse(new WeaponStats(1, 1, List.of()));
    }

    private static ItemAttributeModifiers modifiers(
            Loadout loadout, boolean broken, boolean melee) {
        WeaponStats stats = loadout.stats();
        double reach = loadout.reach();

        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        if (melee) {
            builder.add(
                            Attributes.ATTACK_DAMAGE,
                            new AttributeModifier(
                                    Item.BASE_ATTACK_DAMAGE_ID,
                                    broken ? 0 : stats.damage() - PLAYER_DAMAGE,
                                    AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND)
                    .add(
                            Attributes.ATTACK_SPEED,
                            new AttributeModifier(
                                    Item.BASE_ATTACK_SPEED_ID,
                                    stats.attackSpeed() - PLAYER_ATTACK_SPEED,
                                    AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND);
            // One that is rolled may also be a little shorter.
            if (reach != 0 && !broken) {
                builder.add(
                        Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH, reach, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND);
            }
        }
        // Of the main hand only, so a second weapon in the off hand adds nothing.
        material(builder, Attributes.ARMOR, loadout.trade().armor());
        material(builder, Attributes.KNOCKBACK_RESISTANCE, loadout.trade().knockbackResistance());
        // Vanilla takes these away whenever the weapon leaves the hand.
        for (GearEffect effect : loadout.effects()) {
            if (effect.asleep().isEmpty()) {
                effect.data()
                        .filter(d -> d.attribute().isPresent() && effect.strength() > 0)
                        .ifPresent(d ->
                                BuiltInRegistries.ATTRIBUTE
                                        .getHolder(d.attribute().get())
                                        .ifPresent(attribute ->
                                                builder.add(
                                                        attribute,
                                                        new AttributeModifier(
                                                                boost(effect.id()),
                                                                effect.strength(),
                                                                d.operation().orElseThrow()),
                                                        EquipmentSlotGroup.MAINHAND)));
            }
        }
        return builder.build();
    }

    private static void material(
            ItemAttributeModifiers.Builder builder, Holder<Attribute> attribute, double amount) {
        if (amount > 0) {
            builder.add(
                    attribute,
                    new AttributeModifier(MATERIAL, amount, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
    }

    private static ResourceLocation boost(ResourceLocation effect) {
        return ResourceLocation.fromNamespaceAndPath(
                SlopWeapons.MOD_ID, "effect/" + effect.getNamespace() + "/" + effect.getPath());
    }

    private static void warn(String message) {
        // Weapons are looked at every tick.
        if (LOGGED.add(message)) {
            SlopWeapons.LOGGER.warn(message);
        }
    }
}
