package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A blade or a head without a handle. It is what a weapon is made around, so it carries the
 * weapon's data already: what it is, of which material, and that a player made it.
 */
public final class LooseBlade extends Item {
    public static final LooseBlade ITEM = new LooseBlade();

    private LooseBlade() {
        // As whole as the weapon it becomes: a bench lets nothing change how worn an item is.
        super(new Properties().stacksTo(1).component(DataComponents.DAMAGE, 0));
    }

    static ResourceLocation id() {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "blade");
    }

    /** The first kind of weapon that it makes with some handle. */
    public static Optional<Kinds.Kind> kind(HolderLookup.Provider registries, ItemStack stack) {
        return stack.getItem() instanceof LooseBlade
                ? Weapons.data(stack)
                        .blade()
                        .flatMap(blade ->
                                Kinds.of(registries).all().stream()
                                        .filter(kind ->
                                                kind.ours()
                                                        && kind.takes(kind.type().core(), blade))
                                        .findFirst())
                : Optional.empty();
    }

    @Override
    public Component getName(ItemStack stack) {
        WeaponData data = Weapons.data(stack);
        if (data.blade().isEmpty()) {
            return super.getName(stack);
        }
        Component part = Rework.name(data.blade().get());
        return data.material()
                .<Component>map(of ->
                        Component.translatable(
                                getDescriptionId() + ".of",
                                WeaponItem.name("material", of, true),
                                part))
                .orElse(part);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        HolderLookup.Provider registries = context.registries();
        if (registries == null) {
            return;
        }
        boolean known =
                Weapons.data(stack)
                        .blade()
                        .filter(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.PARTS, id)
                                        .isPresent())
                        .isPresent();
        boolean limbs = kind(registries, stack).map(of -> of.type().ranged()).orElse(false);
        if (limbs && Weapons.data(stack).rarity().isPresent()) {
            // Preview the finished bow without activating gems on a loose part.
            var bow = stack.transmuteCopy(kind(registries, stack).orElseThrow().item());
            GemTooltip.add(lines, bow, registries, null);
        }
        lines.add(
                Component.translatable(
                                getDescriptionId()
                                        + (!known ? ".unknown" : limbs ? ".hint.limbs" : ".hint"))
                        .withStyle(ChatFormatting.GRAY));
    }
}
