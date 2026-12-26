package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She calls fire with her hands. While she does, her nuns don't cast, and if she is broken off the
 * fire goes too. Both hands together send out {@link FireRings rings}, which go on by themselves
 * when she has long let her hands sink.
 */
abstract class FlameAttack<S> extends Attack<S> {
    // The last wave of both hands, and when they are up in it.
    static final int END_TICKS = 24;
    static final int RING_TICK = 7;
    // Whoever has dug in or stands this deep in water is still hit.
    private static final double DEEP = 1.5;

    final MorwennaBehavior hers;
    private final List<Entity> flames = new ArrayList<>();
    private boolean dancing;

    @Nullable private FireRings rings;
    @Nullable private FireRings.Course course;
    private Vec3 middle = Vec3.ZERO;
    @Nullable private RingGround ground;
    private int ringsSince;
    private int ring = -1;
    // By which ring someone was hit last.
    private final Map<UUID, Integer> hit = new HashMap<>();

    FlameAttack(Start<S> start) {
        super(start);
        hers = MorwennaAttacks.of(boss);
    }

    final void startDancing() {
        dancing = true;
        hers.setDancing(true);
        own(() -> hers.setDancing(false));
        boss.followers().hold(2);
    }

    final void stopDancing() {
        dancing = false;
        hers.setDancing(false);
    }

    final boolean isDancing() {
        return dancing;
    }

    /** What goes when she is broken off while her hands are up. */
    final void remember(Entity flame) {
        flames.removeIf(Entity::isRemoved);
        flames.add(flame);
    }

    // The rings

    /** The first is marked now, around where she stands. They stay there if she leaves. */
    final void sendRings(FireRings numbers) {
        rings = numbers;
        course = numbers.course(boss.getScale());
        middle = boss.position();
        ground = new RingGround(level, middle);
        ringsSince = tick;
        show(MorwennaAttacks.FIRE_RINGS, middle, course.over(), course.save());
        sound(middle, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5F);
    }

    /** To be called in each tick. */
    final void burnRings() {
        if (course == null) {
            return;
        }
        int now = tick - ringsSince;
        int burning = course.burning(now);
        if (burning < 0) {
            return;
        }
        if (burning != ring) {
            ring = burning;
            sound(middle, SoundEvents.BLAZE_SHOOT, 3, 0.5F);
        }
        double most = course.outer(ring) + 1;
        for (LivingEntity one :
                victims(new AABB(middle, middle).inflate(most, most + course.height(), most))) {
            // The ring after the one that hit them spares them: there is no time to turn back in.
            if (hit.getOrDefault(one.getUUID(), -2) < ring - 1 && burns(one) && burn(one)) {
                hit.put(one.getUUID(), ring);
            }
        }
    }

    /** By the middle of their feet, so that whoever sees themselves inside the mark is right. */
    private boolean burns(LivingEntity one) {
        double away = one.position().subtract(middle).horizontalDistance();
        if (away < course.inner(ring) || away >= course.outer(ring)) {
            return false;
        }
        RingGround.Column column = ground.at(one.getX(), one.getZ());
        return within(one.getY() - column.ground()) || within(one.getY() - column.land());
    }

    private boolean within(double over) {
        return over >= -DEEP && over <= course.height();
    }

    private boolean burn(LivingEntity one) {
        double amount = rings.damage();
        if (one.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            amount *= rings.fireResistantShare();
        }
        if (!hurt(one, MorwennaAttacks.BLACK_FLAME, amount, null)) {
            return false;
        }
        one.igniteForSeconds((float) rings.fireSeconds());
        return true;
    }

    /** The last one has burnt out, or none was sent. */
    final boolean ringsOver() {
        return course == null || tick - ringsSince >= course.over();
    }

    // Once she has let go, only the rings are left, and they stay when she leaves by her pool.
    @Override
    protected boolean survives(Ending ending) {
        return ending != Ending.VANISHED || isFree();
    }

    // Once her hands are down, the pillars burn out by themselves.
    @Override
    protected void ended(Ending ending) {
        if (ending != Ending.WHOLE && dancing) {
            boss.stopAnimation();
            takeAway(ending, () -> flames.forEach(Entity::discard));
        }
    }
}
