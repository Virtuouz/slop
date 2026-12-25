package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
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
final class VortexAttack extends Attack {
    /** The file {@code force_field/vortex.json}: how strongly it pulls, and from how far. */
    static final ResourceLocation FIELD = SlopBosses.id("vortex");

    /** The clip {@code vortex}: its length, and when the staff strikes. */
    private static final int CLIP_TICKS = 116;

    private static final int CLIP_STRIKE = 80;
    // Two of them this near would leave no way out.
    private static final double APART = 15;
    private static final double HIGH = 5;

    private final BulaConfig.Vortex vortex = config.vortex();
    private final int warn = ticks(vortex.warnSeconds());
    private final int burst = warn + ticks(vortex.pullSeconds());
    private final List<Vec3> middles = new ArrayList<>();
    private final List<Spell> spirals = new ArrayList<>();
    private final List<ForceField> fields = new ArrayList<>();

    VortexAttack(BulaFight fight, Boss boss) {
        super(fight, boss);
    }

    @Override
    Instrument instrument() {
        return Instrument.STAFF;
    }

    @Override
    void begin() {
        boss.play("vortex", length(), (float) CLIP_STRIKE / burst);
        List<LivingEntity> prey = fight.prey(boss);
        int most = boss.phase() == 0 ? 1 : (prey.size() + 1) / 2;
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
        shape.putFloat("radius", (float) vortex.burstRadius());
        shape.putFloat("reach", (float) reach());
        for (Vec3 at : middles) {
            spirals.add(show(Spell.Kind.VORTEX, at, burst + 24, shape));
            sound(at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.5F);
        }
    }

    private int length() {
        return Math.round((float) CLIP_TICKS * burst / CLIP_STRIKE);
    }

    private static double reach() {
        return FieldTypes.get(FIELD).map(FieldType::range).orElse(0.0);
    }

    @Override
    void act() {
        if (tick == warn) {
            FieldTypes.get(FIELD)
                    .ifPresent(type -> {
                        for (Vec3 at : middles) {
                            fields.add(ForceFields.start(level, at, type, boss, burst - warn));
                        }
                    });
        }
        if (tick < burst && tick % 8 == 0) {
            float share = (float) tick / burst;
            middles.forEach(
                    at -> sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.5F + 1.3F * share));
        }
        if (tick == burst) {
            endFields();
            spirals.forEach(this::burst);
            boss.shake(0.5F, 12);
        }
        if (tick >= length()) {
            finish();
        }
    }

    private void burst(Spell spiral) {
        Vec3 at = spiral.position();
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F);
        sound(at, SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.5F);
        double radius = vortex.burstRadius();
        for (LivingEntity one : victims(new AABB(at, at).inflate(radius + 1, HIGH, radius + 1))) {
            // Its edge is where it is drawn: whoever stands with the middle of their body outside
            // is out.
            double away = one.position().subtract(at).horizontalDistance();
            if (away <= radius
                    && hurt(
                            one,
                            "vortex_of_will",
                            Mth.lerp(away / radius, vortex.damage(), vortex.edgeDamage()),
                            spiral)) {
                fling(one, at, vortex.throwStrength());
            }
        }
    }

    private void endFields() {
        fields.forEach(ForceField::end);
        fields.clear();
    }

    @Override
    void ended(boolean whole) {
        endFields();
    }
}
