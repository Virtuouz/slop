package io.github.virtuouz.slop.bosses.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets a shot hit what the game's own search misses. */
@Mixin(Projectile.class)
public interface ProjectileHits {
    @Invoker("canHitEntity")
    boolean slop_bosses$canHit(Entity target);

    @Invoker("hitTargetOrDeflectSelf")
    ProjectileDeflection slop_bosses$hit(HitResult hit);
}
