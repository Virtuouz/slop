package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.impl.gem.GemItem;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.armor.impl.trim.WornTrims;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearReroll;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Armor as the core sees it: the rolled pieces a player wears, and the trims that are effects. */
public final class ArmorGear implements GearMod {
    static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);
    private static final GearDraw DRAWS = new Draws();

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return ArmorRegistries.EFFECTS;
    }

    @Override
    public Optional<ResourceKey<Registry<Loaded<GemData>>>> gems() {
        return Optional.of(ArmorRegistries.GEMS);
    }

    @Override
    public Optional<ResourceLocation> gemOf(ItemStack stack) {
        return Optional.ofNullable(stack.get(GemItem.GEM));
    }

    @Override
    public Optional<TextColor> nameColor(ItemStack stack, HolderLookup.Provider registries) {
        return Armor.rarity(stack, registries).map(Rarity::color);
    }

    @Override
    public Optional<GearReroll> reroll() {
        return Optional.of(ArmorReroll.REROLL);
    }

    @Override
    public Optional<GearDraw> draw() {
        return Optional.of(DRAWS);
    }

    @Override
    public boolean hasRoll(ItemStack stack) {
        return ArmorRoll.present(stack);
    }

    @Override
    public OptionalDouble score(ItemStack stack, HolderLookup.Provider registries) {
        return Armor.score(stack);
    }

    @Override
    public Map<ResourceLocation, Double> metals(ItemStack stack, HolderLookup.Provider registries) {
        return Shells.trait(registries, stack).map(trait -> Map.of(trait, 1.0)).orElse(Map.of());
    }

    @Override
    public Optional<ResourceLocation> material(ItemStack stack) {
        return stack.getItem() instanceof ShellArmor
                ? ShellArmor.fit(stack).parts().map(Fit.Parts::material)
                : Optional.empty();
    }

    @Override
    public Optional<ItemStack> withMaterial(
            ItemStack stack, ResourceLocation material, HolderLookup.Provider registries) {
        return Shells.withMaterial(registries, stack, material);
    }

    @Override
    public List<GearPiece> worn(Player player) {
        List<GearPiece> pieces = pieces(player);
        pieces.addAll(WornTrims.gear(player));
        return pieces;
    }

    /** The rolled pieces anyone wears, mobs and armor stands too. */
    static List<GearPiece> pieces(LivingEntity wearer) {
        List<GearPiece> pieces = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = wearer.getItemBySlot(slot);
            // Armor without a roll has nothing the core could use, and this is asked every tick.
            if (ArmorRoll.read(stack).isPresent() && Armor.slot(stack).equals(Optional.of(slot))) {
                pieces.add(new Worn(wearer, Armor.gearSlot(slot), stack));
            }
        }
        return pieces;
    }

    private record Worn(LivingEntity wearer, GearSlot slot, ItemStack stack) implements GearPiece {
        @Override
        public List<GearEffect> effects() {
            return Armor.effects(stack, slot, wearer.registryAccess(), ArmorSettings.shown());
        }

        @Override
        public List<ResourceLocation> gems() {
            return Armor.roll(stack).gems();
        }

        @Override
        public int gemSlots() {
            return Armor.gemSlots(stack, wearer.registryAccess(), ArmorSettings.shown().config());
        }
    }

    /** The one draw of armor, as it is found or made. */
    private static final class Draws implements GearDraw {
        @Override
        public void draw(
                ItemStack stack,
                GearSource source,
                HolderLookup.Provider registries,
                RandomSource random) {
            if (canRoll(stack)
                    && random.nextDouble() < ArmorConfig.file().get().chances().of(source)) {
                ArmorRoller.draw(stack, registries, random, source);
            }
        }

        private static boolean canRoll(ItemStack stack) {
            return Armor.canRoll(stack, ArmorConfig.file().get()) && !ArmorRoll.present(stack);
        }

        @Override
        public void roll(
                ItemStack stack,
                GearSource source,
                HolderLookup.Provider registries,
                RandomSource random) {
            if (canRoll(stack)) {
                ArmorRoller.draw(stack, registries, random, source);
            }
        }

        @Override
        public boolean isGear(ItemStack ingredient) {
            return Armor.slot(ingredient).isPresent();
        }
    }
}
