package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearReroll;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.arrow.ArrowParts;
import io.github.virtuouz.slop.weapons.impl.arrow.Arrows;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Weapons as the core sees them. A player's effects are on the one in the main hand, their gems may
 * be in both hands.
 */
public final class WeaponGear implements GearMod {
    private static final GearDraw DRAWS = new Draws();

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return WeaponRegistries.EFFECTS;
    }

    @Override
    public Optional<ResourceKey<Registry<Loaded<GemData>>>> gems() {
        return Optional.of(WeaponRegistries.GEMS);
    }

    @Override
    public Optional<ResourceLocation> gemOf(ItemStack stack) {
        return stack.is(GemItem.ITEM)
                ? Optional.ofNullable(stack.get(GemItem.GEM))
                : Optional.empty();
    }

    @Override
    public Optional<Identity> identity(ItemStack stack) {
        if (!hasRoll(stack)) return Optional.empty();
        WeaponData data = Weapons.data(stack);
        return Optional.of(
                new Identity(
                        data.rarity(),
                        data.named(),
                        data.base().filter(Base::crafted).isPresent()));
    }

    @Override
    public Optional<TextColor> nameColor(ItemStack stack, HolderLookup.Provider registries) {
        if (!(stack.getItem() instanceof WeaponItem)) {
            return Optional.empty();
        }
        return Weapons.data(stack)
                .rarity()
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id))
                .map(Rarity::color);
    }

    @Override
    public OptionalDouble score(ItemStack stack, HolderLookup.Provider registries) {
        return Weapons.score(stack, registries);
    }

    @Override
    public Optional<GearReroll> reroll() {
        return Optional.of(AnvilReroll.REROLL);
    }

    @Override
    public Optional<GearDraw> draw() {
        return Optional.of(DRAWS);
    }

    @Override
    public boolean hasRoll(ItemStack stack) {
        return stack.getItem() instanceof WeaponItem || Weapons.isRolled(stack);
    }

    @Override
    public Map<ResourceLocation, Double> metals(ItemStack stack, HolderLookup.Provider registries) {
        if (!(stack.getItem() instanceof WeaponItem) || Weapons.isBroken(stack)) {
            return Map.of();
        }
        Map<ResourceLocation, Double> metals = new HashMap<>();
        // Each weapon has these two: a bow answers with its limbs and its grip.
        for (Part.Slot slot : List.of(Part.Slot.BLADE, Part.Slot.HANDLE)) {
            // The same shares as for everything else that a material does.
            double share = slot == Part.Slot.BLADE ? Trade.mix(1, 0) : Trade.mix(0, 1);
            Weapons.material(registries, stack, slot)
                    .flatMap(Material::trait)
                    .ifPresent(trait -> metals.merge(trait, share, Double::sum));
        }
        return metals;
    }

    private static boolean ofParts(ItemStack stack) {
        return stack.getItem() instanceof WeaponItem || stack.getItem() instanceof LooseBlade;
    }

    @Override
    public Optional<ResourceLocation> material(ItemStack stack) {
        if (stack.is(Arrows.BUNDLE)) return Arrows.bundle(stack).map(ArrowParts::material);
        return ofParts(stack) ? Weapons.data(stack).material() : Optional.empty();
    }

    @Override
    public Optional<ItemStack> withMaterial(
            ItemStack stack, ResourceLocation material, HolderLookup.Provider registries) {
        if (stack.is(Arrows.BUNDLE)) return Arrows.upgrade(stack, material, registries);
        WeaponData data = Weapons.data(stack);
        // A named weapon is its recipe.
        if (!ofParts(stack)
                || Rework.damaged(stack).isPresent()
                || data.named().isPresent()
                || WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, material)
                        .isEmpty()) {
            return Optional.empty();
        }
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data.withMaterial(material)));
        Weapons.refresh(stack, registries);
        return Optional.of(stack);
    }

    @Override
    public OptionalInt weaponGemLimit() {
        return OptionalInt.of(WeaponConfig.file().get().activeGems());
    }

    @Override
    public List<GearPiece> worn(Player player) {
        return pieces(
                player,
                player.registryAccess(),
                Volley.weapon(player).map(List::of).orElseGet(() -> Gems.places(player)),
                WeaponConfig.file().get().gemsPerWeapon(),
                DualWield.paired(player));
    }

    /**
     * The weapons in these places, the main hand first.
     *
     * @param paired whether the off hand's weapon fights too, so that a two-handed one doesn't take
     *     that hand
     */
    public static List<GearPiece> pieces(
            HolderLookup.Provider registries,
            List<ItemStack> places,
            int perWeapon,
            boolean paired) {
        return pieces(null, registries, places, perWeapon, paired);
    }

    private static List<GearPiece> pieces(
            Player player,
            HolderLookup.Provider registries,
            List<ItemStack> places,
            int perWeapon,
            boolean paired) {
        List<GearPiece> pieces = new ArrayList<>();
        for (int place = 0; place < places.size(); place++) {
            pieces.add(
                    new Held(
                            // Effects act from the main hand only.
                            place == 0 ? player : null,
                            registries,
                            places.get(place),
                            place == 1 && !paired ? places.getFirst() : ItemStack.EMPTY,
                            perWeapon));
        }
        return pieces;
    }

    /**
     * @param holder whose effects these are, or null if it isn't the hand they act from
     * @param other the main hand's weapon, if this is the off hand it may take
     */
    private record Held(
            Player holder,
            HolderLookup.Provider registries,
            ItemStack stack,
            ItemStack other,
            int perWeapon)
            implements GearPiece {
        @Override
        public GearSlot slot() {
            return GearSlot.WEAPON;
        }

        @Override
        public List<GearEffect> effects() {
            if (holder == null) {
                return List.of();
            }
            // During a paired hit the engine puts the striking weapon in this hand.
            List<GearEffect> effects = Weapons.effects(stack, registries);
            Optional<GearEffect> spell = LesserSpells.of(registries, stack);
            List<GearEffect> shape =
                    stack.getItem() instanceof WeaponItem
                            ? Weapons.ofParts(stack, registries, CombatSignals.isActive())
                            : List.of();
            if (spell.isEmpty() && shape.isEmpty()) {
                return effects;
            }
            List<GearEffect> together = new ArrayList<>(effects);
            together.addAll(shape);
            spell.ifPresent(together::add);
            return together;
        }

        @Override
        public boolean carriesBoosts() {
            return stack.getItem() instanceof WeaponItem;
        }

        @Override
        public GearSlot gemSlot() {
            return Gems.kind(registries, stack);
        }

        @Override
        public List<ResourceLocation> gems() {
            List<ResourceLocation> gems = Weapons.data(stack).gems();
            boolean weapon =
                    !gems.isEmpty()
                            && (stack.getItem() instanceof MagicWeaponItem
                                    || Weapons.isRolled(stack)
                                    || !stack.isEmpty()
                                            && WeaponRegistries.typeOf(registries, stack.getItem())
                                                    .isPresent());
            return weapon ? gems : List.of();
        }

        @Override
        public int gemSlots() {
            return Gems.slots(registries, stack, perWeapon);
        }

        @Override
        public boolean broken() {
            return Weapons.isBroken(stack);
        }

        @Override
        public Optional<String> gemsBlocked() {
            boolean taken =
                    !other.isEmpty()
                            && Weapons.twoHanded(registries, other)
                            && !Weapons.oneHanded(registries, other);
            return taken ? Optional.of("two_handed") : Optional.empty();
        }
    }
}
