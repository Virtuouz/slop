package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * One of the four pieces of our own armor. Its shell and lining are in the stack, see {@link Fit}.
 */
public final class ShellArmor extends ArmorItem {
    ShellArmor(Holder<ArmorMaterial> material, Type type) {
        super(
                material,
                type,
                new Properties()
                        .stacksTo(1)
                        .durability(type.getDurability(Shells.DURABILITY[0]))
                        .component(Fit.TYPE, Fit.DEFAULT));
    }

    public static Fit fit(ItemStack stack) {
        return stack.getOrDefault(Fit.TYPE, Fit.DEFAULT);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(
                getDescriptionId(), Component.translatable(Shell.key(fit(stack).shell()) + ".of"));
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        HolderLookup.Provider registries = ArmorRegistries.current();
        return registries != null
                && Shells.shell(registries, fit(stack).shell())
                        .filter(shell -> shell.repair().test(repair))
                        .isPresent();
    }
}
