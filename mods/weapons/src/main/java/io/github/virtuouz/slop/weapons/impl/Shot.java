package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.data.Limbs;
import io.github.virtuouz.slop.weapons.mixin.ArrowAccessor;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One release of a bow: what its arrows know of each other while they fly. */
public final class Shot {
    /** On an arrow that is half of another. It is saved with it. */
    private static final String HALF = "slop_weapons.half";

    private static final Map<AbstractArrow, Shot> FLIGHT = new WeakHashMap<>();
    @Nullable private static Shot hitting;

    private final Volley volley;
    private final boolean full;
    private final boolean perfect;
    private final IntSet struck = new IntOpenHashSet();

    Shot(Volley volley, boolean full, boolean perfect) {
        this.volley = volley;
        this.full = full;
        this.perfect = perfect;
    }

    void attach(AbstractArrow arrow) {
        volley.attach(arrow);
        FLIGHT.put(arrow, this);
    }

    /** During the effects of a hit: whether the bow was fully drawn. */
    static boolean isFull() {
        return hitting != null && hitting.full;
    }

    /** During the effects of a hit: whether the bow was let go at the right moment. */
    static boolean isPerfect() {
        return hitting != null && hitting.perfect;
    }

    /**
     * Whether an arrow of the same release already hit this one. The game protects a mob for half a
     * second after a hit, which would swallow all but the first.
     */
    public static boolean again(AbstractArrow arrow, Entity target) {
        Shot shot = FLIGHT.get(arrow);
        return shot != null && shot.struck.contains(target.getId());
    }

    /** Whether the hit counts as a heavy one. */
    public static boolean hit(AbstractArrow arrow, LivingEntity target, float damage) {
        Shot shot = FLIGHT.get(arrow);
        if (shot != null) shot.struck.add(target.getId());
        Shot before = hitting;
        hitting = shot;
        try {
            return Volley.hit(arrow, target, damage);
        } finally {
            hitting = before;
        }
    }

    /** What part of a whole shot this arrow is, so that enchantments don't count for each. */
    public static float share(AbstractArrow arrow, Limbs limbs) {
        return (arrow.getTags().contains(HALF) ? .5f : 1)
                / limbs.arrows().map(Limbs.Many::count).orElse(1);
    }

    /** Before the arrow moves on: whether somebody is so near ahead that it splits. */
    public static void fly(AbstractArrow arrow, ServerLevel level) {
        if (((ArrowAccessor) arrow).slopWeapons$inGround()
                || arrow.getTags().contains(HALF)
                || arrow.getWeaponItem() == null
                || !(arrow.getWeaponItem().getItem() instanceof BowWeapon)) return;
        Optional<Limbs.Split> split =
                BowWeapon.limbs(arrow.getWeaponItem(), level.registryAccess()).split();
        if (split.isEmpty()) return;
        Vec3 way = arrow.getDeltaMovement();
        double speed = way.length();
        if (speed < .1) return;
        Vec3 ahead = way.scale(1 / speed);
        double nearest = Double.MAX_VALUE;
        for (LivingEntity other :
                level.getEntitiesOfClass(
                        LivingEntity.class,
                        arrow.getBoundingBox()
                                .expandTowards(ahead.scale(split.get().before()))
                                .inflate(split.get().width()),
                        e -> e != arrow.getOwner() && e.isAlive() && e.isPickable())) {
            Vec3 to = other.getBoundingBox().getCenter().subtract(arrow.position());
            double along = to.dot(ahead);
            double aside = to.subtract(ahead.scale(along)).horizontalDistance();
            if (along > 0
                    && along <= split.get().before()
                    && aside < split.get().width() + other.getBbWidth() / 2)
                nearest = Math.min(nearest, along);
        }
        if (nearest <= split.get().before()) split(arrow, level, split.get().width(), nearest);
    }

    private static void split(AbstractArrow arrow, ServerLevel level, double width, double at) {
        arrow.addTag(HALF);
        arrow.setBaseDamage(arrow.getBaseDamage() / 2);
        Entity made = arrow.getType().create(level);
        if (!(made instanceof AbstractArrow other)) return;
        CompoundTag same = arrow.saveWithoutId(new CompoundTag());
        same.remove(Entity.UUID_TAG);
        other.load(same);
        other.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        Shot shot = FLIGHT.get(arrow);
        if (shot != null) shot.attach(other);
        // Not too wide at once for what stands right before the bow.
        double turn = Math.atan(width / 2 / Math.max(at, 1));
        Vec3 way = arrow.getDeltaMovement();
        turn(arrow, way.yRot((float) turn));
        turn(other, way.yRot((float) -turn));
        level.addFreshEntity(other);
        level.playSound(
                null,
                arrow.blockPosition(),
                SoundEvents.BONE_BLOCK_BREAK,
                SoundSource.PLAYERS,
                1,
                1.6f);
    }

    private static void turn(AbstractArrow arrow, Vec3 way) {
        arrow.setDeltaMovement(way);
        arrow.setYRot((float) Math.toDegrees(Math.atan2(way.x, way.z)));
        arrow.yRotO = arrow.getYRot();
        arrow.hasImpulse = true;
    }
}
