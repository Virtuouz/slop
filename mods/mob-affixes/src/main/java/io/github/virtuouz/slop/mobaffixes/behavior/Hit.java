package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * One attack that landed: melee, an arrow or other projectile, the mob's own magic, or a creeper's
 * blast. Damage that a keyword caused doesn't count.
 *
 * @param blocked a shield stopped it. Most keywords should do nothing then.
 */
public record Hit(Mob mob, LivingEntity target, DamageSource source, boolean blocked) {}
