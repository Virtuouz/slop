package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A thrown splinter of bone, which does what the arrow of the same mob would. To the game it is a
 * snowball holding a marked bone, so players without the mod see a bone fly, and this mod's players
 * see the shard. It collides like any projectile: a shield or a wall stops it.
 */
public final class BoneShard extends Snowball {
    private static final String MARK = SlopMobAffixes.MOD_ID + ":bone_shard";
    // What an arrow's damage varies by.
    private static final double DIFFICULTY_DAMAGE = 0.11;
    private static final double DAMAGE_SPREAD = 0.57425;
    private static final double ARROW_GRAVITY = 0.05;

    private double damage;

    private BoneShard(Mob thrower) {
        super(thrower.level(), thrower);
        ItemStack bone = new ItemStack(Items.BONE);
        CompoundTag mark = new CompoundTag();
        mark.putBoolean(MARK, true);
        bone.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
        setItem(bone);
    }

    /** Whether a thrown item is one of these, as far as a player's game can tell. */
    public static boolean is(ItemStack stack) {
        return stack.is(Items.BONE)
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MARK);
    }

    /**
     * Throws one at a target, as unsteadily as a skeleton shoots.
     *
     * @param base the damage before the speed, as an arrow's base damage
     */
    public static BoneShard fling(Mob thrower, LivingEntity target, double base, double speed) {
        BoneShard shard = new BoneShard(thrower);
        int difficulty = thrower.level().getDifficulty().getId();
        shard.damage =
                base + thrower.getRandom().triangle(difficulty * DIFFICULTY_DAMAGE, DAMAGE_SPREAD);
        double x = target.getX() - shard.getX();
        double z = target.getZ() - shard.getZ();
        double flat = Math.sqrt(x * x + z * z);
        // It goes where a skeleton's arrow would, which aims this high and falls faster. The ticks
        // of the flight, over which both slow by 1%, give how much farther the arrow would fall.
        double ticks = Math.log(1 - Math.min(0.9, flat * 0.01 / speed)) / Math.log(0.99);
        double farther = ARROW_GRAVITY - shard.getDefaultGravity();
        double y =
                target.getY(1.0 / 3)
                        - shard.getY()
                        + flat * 0.2
                        - farther * ticks * Math.max(0, ticks - 1) / 2;
        shard.shoot(x, y, z, (float) speed, 14 - difficulty * 4);
        thrower.level().addFreshEntity(shard);
        return shard;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive()) {
            Fx.dot(level, ParticleTypes.CRIT, position());
        }
    }

    /** It breaks on whatever it meets, whether or not it hurt. */
    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (getOwner() instanceof Mob thrower) {
            // As an arrow, the faster it still is the more it does.
            int amount = Mth.ceil(getDeltaMovement().length() * damage);
            hit.getEntity().hurt(damageSources().mobProjectile(this, thrower), amount);
        }
    }

    /** As a snowball, it then shows its item's chips and is gone, and a block it hit is told. */
    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            Fx.sound(level, hit.getLocation(), SoundEvents.BONE_BLOCK_BREAK, 0.9, 1.5);
        }
    }

    /** Loaded again it would only be a snowball. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
