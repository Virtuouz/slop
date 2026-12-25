package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;

/** The message of a death in Doom's center, which names what the dead had not brought. */
final class DoomDeath {
    static final ResourceKey<DamageType> TYPE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("doom"));
    private static final String KEY = "death.attack.slop_bosses.doom";

    private DoomDeath() {}

    static void register() {
        ForceFields.deathSource(TYPE, DoomDeath::source);
    }

    private static DamageSource source(Entity dead) {
        Holder<DamageType> type =
                dead.level()
                        .registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(TYPE);
        // Looked at now: the items are dropped before the message is read again.
        String key = dead instanceof Player player ? KEY + lacked(player) : KEY;
        return new DamageSource(type) {
            @Override
            public Component getLocalizedDeathMessage(LivingEntity killed) {
                return Component.translatable(key, killed.getDisplayName());
            }
        };
    }

    private static String lacked(Player player) {
        if (!player.getInventory().hasAnyMatching(DoomDeath::ranged)) {
            return ".no_bow";
        }
        return player.getInventory().hasAnyMatching(stack -> stack.is(Items.ENDER_PEARL))
                ? ""
                : ".no_pearl";
    }

    private static boolean ranged(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem
                || stack.getItem() instanceof TridentItem
                || stack.getItem() instanceof SnowballItem
                || stack.getItem() instanceof EggItem
                || stack.getItem() instanceof WindChargeItem;
    }
}
