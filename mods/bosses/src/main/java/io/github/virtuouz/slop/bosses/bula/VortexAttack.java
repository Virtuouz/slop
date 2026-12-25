package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vortex of Will. He raises the staff, a spiral lies down on the ground and turns faster and
 * faster. It draws players in along the ground, and bursts. It is short, lifts nobody and kills
 * nobody outright: whoever sprints at once is out, and whoever waited can still roll.
 */
public final class VortexAttack extends BulaAttack<VortexAttack.Numbers> {
    /**
     * Distances are in blocks, and damage is before armor.
     *
     * @param warnSeconds the spiral lies on the ground before it pulls
     * @param pullSeconds from the first pull to the burst
     * @param burstRadius who is within it when it bursts is hit
     * @param damage in the middle
     * @param edgeDamage at the edge of the burst
     * @param throwStrength of the knockback away from the middle
     */
    public record Numbers(
            double warnSeconds,
            double pullSeconds,
            double burstRadius,
            double damage,
            double edgeDamage,
            double throwStrength) {
        public static final Numbers USUAL = new Numbers(1.5, 2.5, 6.5, 40, 18, 1.2);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.5, 10, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("pull_seconds", 0.5, 20, USUAL.pullSeconds)
                                                .forGetter(Numbers::pullSeconds),
                                        number("burst_radius", 1, 20, USUAL.burstRadius)
                                                .forGetter(Numbers::burstRadius),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("edge_damage", 0, 1000, USUAL.edgeDamage)
                                                .forGetter(Numbers::edgeDamage),
                                        number("throw_strength", 0, 5, USUAL.throwStrength)
                                                .forGetter(Numbers::throwStrength))
                                .apply(i, Numbers::new));
    }

    /** The file {@code force_field/settings.json}: how strongly it pulls, and from how far. */
    static final ResourceLocation FIELD = SlopBosses.id("vortex");

    static final ResourceLocation DAMAGE = SlopBosses.id("vortex_of_will");

    /** Its moment is when the staff strikes. */
    private static final Clip CLIP = Clip.of("bula", "vortex");

    // Two of them this near would leave no way out.
    private static final double APART = 15;
    private static final double HIGH = 5;

    private final int warn = ticks(settings.warnSeconds());
    private final int burst = warn + ticks(settings.pullSeconds());
    private final List<Vec3> middles = new ArrayList<>();
    private final List<AttackEffect> spirals = new ArrayList<>();
    private final List<ForceField> fields = new ArrayList<>();

    VortexAttack(Start<Numbers> start) {
        super(start);
    }

    /** The staff can't be brought down faster than it looks right. */
    static String problem(Numbers numbers) {
        double least = CLIP.leastTicks() / 20.0;
        return numbers.warnSeconds() + numbers.pullSeconds() < least - 0.001
                ? "warn_seconds and pull_seconds must be at least " + least + " together"
                : null;
    }

    @Override
    protected boolean begin() {
        wake(Instrument.STAFF);
        Cue blow = cue(burst).clip(CLIP).hit(this::burst);
        at(warn, this::pull);
        at(blow.clipEnd(), this::finish);
        own(this::endFields);
        List<LivingEntity> prey = everyone();
        int most = phase == 1 ? 1 : (prey.size() + 1) / 2;
        for (LivingEntity one : prey) {
            Vec3 at = Terrain.on(level, one.position());
            if (middles.size() < most
                    && middles.stream().noneMatch(other -> other.distanceTo(at) < APART)) {
                middles.add(at);
            }
        }
        if (middles.isEmpty()) {
            Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot).scale(14);
            middles.add(Terrain.on(level, boss.position().add(ahead)));
        }
        CompoundTag shape = new CompoundTag();
        shape.putInt("warn", warn);
        shape.putInt("burst", burst);
        shape.putFloat("radius", (float) settings.burstRadius());
        shape.putFloat("reach", (float) reach());
        for (Vec3 at : middles) {
            spirals.add(show(BulaAttacks.VORTEX_SPIRAL, at, burst + 24, shape));
            sound(at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.5F);
        }
        return true;
    }

    private static double reach() {
        return FieldTypes.get(FIELD).map(FieldType::range).orElse(0.0);
    }

    private void pull() {
        FieldTypes.get(FIELD)
                .ifPresent(type -> {
                    for (Vec3 at : middles) {
                        fields.add(ForceFields.start(level, at, type, boss, burst - warn));
                    }
                });
    }

    @Override
    protected void act() {
        if (tick < burst && tick % 8 == 0) {
            float share = (float) tick / burst;
            middles.forEach(
                    at -> sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.5F + 1.3F * share));
        }
    }

    private void burst() {
        endFields();
        spirals.forEach(this::burst);
        boss.shake(0.5F, 12);
    }

    private void burst(AttackEffect spiral) {
        Vec3 at = spiral.position();
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F);
        sound(at, SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.5F);
        double radius = settings.burstRadius();
        for (LivingEntity one : victims(new AABB(at, at).inflate(radius + 1, HIGH, radius + 1))) {
            // Its edge is where it is drawn: whoever stands with the middle of their body outside
            // is out.
            double away = one.position().subtract(at).horizontalDistance();
            if (away <= radius
                    && hurt(
                            one,
                            DAMAGE,
                            Mth.lerp(away / radius, settings.damage(), settings.edgeDamage()),
                            spiral)) {
                fling(one, at, settings.throwStrength());
            }
        }
    }

    private void endFields() {
        fields.forEach(ForceField::end);
        fields.clear();
    }
}
