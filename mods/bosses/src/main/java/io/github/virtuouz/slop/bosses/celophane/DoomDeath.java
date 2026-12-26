package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The message of a death in Doom's center, which names what the dead had not brought. */
final class DoomDeath {
    static final ResourceKey<DamageType> TYPE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("doom"));
    private static final String KEY = "death.attack.slop_bosses.doom";

    private DoomDeath() {}

    static void register() {
        ForceFields.deathSource(TYPE, DoomDeath::source);
        // After the death the drops are there, and have not moved yet.
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, how) -> {
            if (dead instanceof ServerPlayer player && how.is(TYPE)) {
                Boss boss = bringer(player);
                if (boss != null) {
                    boss.fight().traded(player.getUUID(), player.level().getGameTime());
                    dropUnderTheHole(player, holeOf(boss));
                }
            }
        });
    }

    /**
     * The game throws what a player carried up to half a block a tick to the side. From the height
     * of the hole that carries it over twenty blocks: past the ground that was looked at, off the
     * island or into the exit portal. So it falls straight from the middle of the hole, onto the
     * ground under it.
     */
    private static void dropUnderTheHole(ServerPlayer dead, ForceField field) {
        Vec3 middle = field.center();
        AABB around = AABB.ofSize(dead.position(), 4, 6, 4);
        for (Entity drop :
                dead.serverLevel()
                        .getEntities(
                                (Entity) null,
                                around,
                                entity ->
                                        (entity instanceof ItemEntity
                                                        || entity instanceof ExperienceOrb)
                                                && entity.tickCount == 0)) {
            drop.setPos(middle.x, drop.getY(), middle.z);
            drop.setDeltaMovement(0, drop.getDeltaMovement().y, 0);
            drop.hasImpulse = true;
        }
    }

    /** Whose Doom killed them: the one whose middle they were in. */
    @Nullable
    private static Boss bringer(ServerPlayer dead) {
        return dead
                .serverLevel()
                .getEntitiesOfClass(Boss.class, dead.getBoundingBox().inflate(320))
                .stream()
                .filter(boss -> {
                    ForceField field = holeOf(boss);
                    return field != null && field.center().distanceTo(dead.position()) < 8;
                })
                .findFirst()
                .orElse(null);
    }

    @Nullable
    private static ForceField holeOf(Boss boss) {
        return boss.behavior() instanceof CelophaneFight fight ? fight.doom().field() : null;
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
