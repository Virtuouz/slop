package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.effect.Trigger;
import io.github.virtuouz.slop.weapons.api.score.EffectShare;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponBase;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.data.EffectData;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Writes what a weapon does into vanilla's components, from what was rolled and today's data. */
public final class Weapons {
    private static final ResourceLocation REACH =
            ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "reach");
    private static final String ENGINE = "slop_combat";
    // What a player does without a weapon; vanilla's modifiers add to it.
    private static final double PLAYER_DAMAGE = 1;
    private static final double PLAYER_ATTACK_SPEED = 4;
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
                                0,
                                roll.rarity(),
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
        if (stack.getItem() instanceof WeaponItem) {
            stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        } else {
            new OtherRoll(data.rarity(), data.effects(), data.gems()).write(stack);
        }
    }

    /** The score that gives the tier. */
    public static double score(ItemStack stack, HolderLookup.Provider registries) {
        return isRolled(stack)
                ? OtherKinds.score(stack, settings(registries, Network.shown()))
                : data(stack).score();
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

    public static Optional<Material> material(HolderLookup.Provider registries, ItemStack stack) {
        return data(stack)
                .material()
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id));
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
        // Nothing of another item is ever rewritten.
        if (!(stack.getItem() instanceof WeaponItem)) {
            return;
        }
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component != null && component.data().isEmpty()) {
            warn("A broken weapon became tier I: " + component.error());
        }
        // Its name follows the data. A rename at the anvil still covers it.
        named(registries, stack)
                .filter(named -> !named.name().equals(stack.get(DataComponents.ITEM_NAME)))
                .ifPresent(named -> stack.set(DataComponents.ITEM_NAME, named.name()));
        Optional<WeaponType> type = WeaponRegistries.typeOf(registries, stack.getItem());
        if (type.isEmpty()) {
            return;
        }

        material(registries, stack)
                .ifPresent(material -> {
                    if (stack.getMaxDamage() != material.durability()) {
                        stack.set(DataComponents.MAX_DAMAGE, material.durability());
                        stack.setDamageValue(stack.getDamageValue());
                    }
                });

        ItemAttributeModifiers modifiers = modifiers(stack, registries, type.get());
        if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
        }
    }

    /**
     * One rolled effect on a weapon.
     *
     * @param data empty if no file describes it
     * @param strength what its share pays for; for a sleeping one what it would pay for
     * @param asleep why it does nothing and takes no share, if so
     */
    public record Rolled(
            ResourceLocation id,
            Optional<EffectData> data,
            double strength,
            Optional<Component> asleep) {}

    private record Loadout(WeaponStats stats, double reach, List<Rolled> effects) {}

    /** The effects of the weapon, or none if the stack is no weapon. */
    public static List<Rolled> effects(ItemStack stack, HolderLookup.Provider registries) {
        if (data(stack).effects().isEmpty()) {
            return List.of();
        }
        return effects(stack, registries, Network.Settings.own());
    }

    /** The same with the settings the server sent, for the tooltip. */
    static List<Rolled> shownEffects(ItemStack stack, HolderLookup.Provider registries) {
        return effects(stack, registries, Network.shown());
    }

    /**
     * Whether an effect or a gem of the weapon lets one hand hold it. Worked out anew each time, so
     * a re-roll or a gem taken out ends it at once. Without Slop Combat nothing does.
     */
    public static boolean oneHanded(HolderLookup.Provider registries, ItemStack stack) {
        if (!CombatSignals.isActive() || stack.isEmpty() || isBroken(stack)) {
            return false;
        }
        WeaponData data = data(stack);
        boolean effect =
                data.effects().stream()
                        .anyMatch(rolled ->
                                WeaponRegistries.get(
                                                registries, WeaponRegistries.EFFECTS, rolled.id())
                                        .filter(found ->
                                                found.oneHanded() && asleep(found, true).isEmpty())
                                        .isPresent());
        if (effect || data.gems().isEmpty()) {
            return effect;
        }
        int slots = Gems.slots(registries, stack, Network.shown().gemsPerWeapon());
        return data.gems().stream()
                .limit(slots)
                .anyMatch(gem ->
                        WeaponRegistries.get(registries, WeaponRegistries.GEMS, gem)
                                .filter(found -> found.behavior().oneHanded())
                                .isPresent());
    }

    private static List<Rolled> effects(
            ItemStack stack, HolderLookup.Provider registries, Network.Settings shared) {
        if (isRolled(stack)) {
            // Its damage stays what it is, so its effects work at a part of their strength.
            WeaponBase base = new WeaponBase(Math.max(0.01, OtherKinds.hand(stack).speed()), 1, 1);
            double score = OtherKinds.score(stack, settings(registries, shared));
            return loadout(stack, registries, base, List.of(), score, shared).effects().stream()
                    .map(effect ->
                            new Rolled(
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
        return WeaponRegistries.typeOf(registries, stack.getItem())
                .map(type -> loadout(stack, registries, type, shared).effects())
                .orElse(List.of());
    }

    /** Whether it can act here: its mod is installed, and something can set it off. */
    static Optional<Component> asleep(EffectData effect, boolean engine) {
        Optional<String> missing =
                effect.requires()
                        .filter(mod ->
                                !FabricLoader.getInstance().isModLoaded(mod)
                                        || mod.equals(ENGINE) && !engine);
        if (missing.isEmpty()
                && !engine
                && (effect.oneHanded()
                        || effect.trigger().map(Trigger::needsEngine).orElse(false))) {
            missing = Optional.of(ENGINE);
        }
        return missing.map(mod ->
                Component.translatable(
                        "tooltip.slop_weapons.asleep.needs",
                        Component.translatableWithFallback("mod.slop_weapons." + mod, mod)));
    }

    private static List<Part> parts(WeaponData data, HolderLookup.Provider registries) {
        return List.of(data.blade(), data.handle()).stream()
                .flatMap(Optional::stream)
                .flatMap(
                        id -> WeaponRegistries.get(registries, WeaponRegistries.PARTS, id).stream())
                .toList();
    }

    /** What type and parts give the weapon before its score. */
    static WeaponBase base(ItemStack stack, HolderLookup.Provider registries, WeaponType type) {
        double speedFactor = 1;
        for (Part part : parts(data(stack), registries)) {
            speedFactor *= part.speedFactor();
        }
        return new WeaponBase(type.attackSpeed(), speedFactor, type.damageFactor());
    }

    private static Loadout loadout(
            ItemStack stack,
            HolderLookup.Provider registries,
            WeaponType type,
            Network.Settings shared) {
        WeaponData data = data(stack);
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
                        base(stack, registries, type),
                        shares,
                        data.score(),
                        shared);
        return new Loadout(loadout.stats(), reach, loadout.effects());
    }

    private static Loadout loadout(
            ItemStack stack,
            HolderLookup.Provider registries,
            WeaponBase base,
            List<Double> shares,
            double score,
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
            Optional<EffectData> effect =
                    WeaponRegistries.get(registries, WeaponRegistries.EFFECTS, id);
            if (effect.isEmpty()) {
                return;
            }
            found.put(id, effect.get());
            Optional<Component> reason =
                    broken
                            ? Optional.of(
                                    Component.translatable("tooltip.slop_weapons.asleep.broken"))
                            : asleep(effect.get(), shared.engine());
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
                Scores.buildOrPlain(settings, score, base, shares, costs, Weapons::warn);

        List<Rolled> effects = new ArrayList<>();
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
                                        * settings.budget(score)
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
            effects.add(new Rolled(id, Optional.ofNullable(effect), strength, reason));
        });
        return new Loadout(stats, 0, effects);
    }

    private static ItemAttributeModifiers modifiers(
            ItemStack stack, HolderLookup.Provider registries, WeaponType type) {
        Loadout loadout = loadout(stack, registries, type, Network.Settings.own());
        WeaponStats stats = loadout.stats();
        double reach = loadout.reach();

        boolean broken = isBroken(stack);
        ItemAttributeModifiers.Builder builder =
                ItemAttributeModifiers.builder()
                        .add(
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
        if (reach > 0 && !broken) {
            builder.add(
                    Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(REACH, reach, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
        }
        // Vanilla takes these away whenever the weapon leaves the hand.
        for (Rolled effect : loadout.effects()) {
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
