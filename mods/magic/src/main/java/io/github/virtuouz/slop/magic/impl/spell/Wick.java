package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.magic.SlopMagic;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;

/** A pickable body only. Its standing spell decides what a hit does and who it harms. */
public final class Wick extends Entity {
    public static final EntityType<Wick> TYPE =
            EntityType.Builder.of(Wick::new, MobCategory.MISC)
                    .sized(0.75F, 1.25F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(4)
                    .build("wick");
    private boolean struck;

    Wick(EntityType<? extends Wick> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setSilent(true);
    }

    static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, SlopMagic.id("wick"), TYPE);
    }

    @Override
    public boolean isPickable() {
        return !struck;
    }

    @Override
    public boolean canUsePortal(boolean passengers) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    boolean hit() {
        if (level().isClientSide || struck || isRemoved()) return false;
        struck = true;
        return true;
    }

    boolean struck() {
        return struck;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        // The collision already lit the wick. Accept the impact so arrows do not bounce back.
        if (direct instanceof Projectile) return hit() || struck;
        return direct instanceof LivingEntity attacker && attacker.hasLineOfSight(this) && hit();
    }

    @Override
    public ProjectileDeflection deflection(Projectile projectile) {
        // Even shots without damage count. Never turn aside a boss's attack.
        if (hit() && projectile.getOwner() instanceof LivingEntity owner && Immovable.is(owner)) {
            return (shot, entity, random) -> {};
        }
        return ProjectileDeflection.NONE;
    }
}
