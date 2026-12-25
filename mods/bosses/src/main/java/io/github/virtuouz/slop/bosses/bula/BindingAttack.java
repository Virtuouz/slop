package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The binding. A ring of his golden ribbons lies around each player and draws together. Whoever is
 * still in it can't walk for a while, for longer if they fight alone. It doesn't hurt: what hurts is
 * what he does next.
 */
final class BindingAttack extends BulaAttack<BindingAttack.Numbers> {
    /**
     * @param radius of each ring as it is laid
     * @param aloneSeconds it holds whoever fights alone
     */
    record Numbers(double warnSeconds, double radius, double holdSeconds, double aloneSeconds) {
        static final Numbers USUAL = new Numbers(1.2, 2.5, 1.5, 3);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.6, 5, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("radius", 1, 8, USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        number("hold_seconds", 0.1, 10, USUAL.holdSeconds)
                                                .forGetter(Numbers::holdSeconds),
                                        number("alone_seconds", 0.1, 10, USUAL.aloneSeconds)
                                                .forGetter(Numbers::aloneSeconds))
                                .apply(i, Numbers::new));
    }

    // What its painter knows it by.
    static final int LIES = 0;
    static final int HOLDS = 1;
    static final int EMPTY = 2;
    static final int FADES = 10;

    /** Its moment is when the hands close. */
    private static final Clip CLIP = Clip.of("bula", "binding");

    private static final double HIGH = 2;

    BindingAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        List<LivingEntity> prey = everyone();
        if (prey.isEmpty()) {
            return false;
        }
        int held = ticks(prey.size() == 1 ? settings.aloneSeconds() : settings.holdSeconds());
        int warn = ticks(settings.warnSeconds());
        int hit = Math.max(warn, CLIP.moment());
        Cue close = cue(hit).warned(warn).clip(CLIP);
        for (LivingEntity one : prey) {
            AttackEffect[] ring = new AttackEffect[1];
            close.mark(() -> {
                CompoundTag shape = new CompoundTag();
                shape.putInt("warn", warn);
                shape.putFloat("radius", (float) settings.radius());
                Vec3 at = Terrain.on(level, one.position());
                ring[0] = show(BulaAttacks.RIBBONS, at, warn + held + FADES, shape);
                sound(at, SoundEvents.CHAIN_PLACE, 2, 0.6F);
            });
            close.hit(() -> bind(ring[0], held));
        }
        // The next attack may begin while they are held.
        at(close.clipEnd(), () -> letGo());
        at(Math.max(close.clipEnd(), hit + held) + 1, this::finish);
        return true;
    }

    private void bind(AttackEffect ring, int held) {
        Vec3 at = ring.position();
        double radius = settings.radius();
        List<LivingEntity> in =
                victims(new AABB(at, at).inflate(radius, HIGH, radius)).stream()
                        .filter(one ->
                                one.position().subtract(at).horizontalDistance() <= radius)
                        .toList();
        if (in.isEmpty()) {
            ring.stage(EMPTY);
            ring.endIn(FADES);
            return;
        }
        for (LivingEntity one : in) {
            hold(one, held);
        }
        // It closes on whom it caught.
        Vec3 to = in.get(0).position();
        ring.setPos(to.x, to.y, to.z);
        ring.stage(HOLDS);
        sound(to, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 2.5F, 0.5F);
    }
}
