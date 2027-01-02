package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/** Whom an effect may harm, and who counts as a boss. */
public final class Harm {
    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, EffectTypes.id("bosses"));

    private Harm() {}

    public static boolean allowed(ServerPlayer owner, LivingEntity target) {
        if (target == owner || target instanceof AbstractVillager) {
            return false;
        }
        if (target instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) {
            return false;
        }
        // For players this includes the server's PvP setting and teams.
        return !(target instanceof Player player) || owner.canHarmPlayer(player);
    }

    public static boolean pinned(LivingEntity body) {
        return Afflictions.pinned(body);
    }

    /** A vanilla boss, or a mob that a mod gave a stagger bar. */
    public static boolean isBoss(LivingEntity target) {
        return target.getType().is(BOSSES)
                || target instanceof Mob mob && Stagger.target(mob).isPresent();
    }
}
