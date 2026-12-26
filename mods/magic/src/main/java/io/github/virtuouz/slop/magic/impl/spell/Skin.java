package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.api.Standing;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Leaves the caster's empty skin standing where they are. Ordinary enemies that are after the
 * caster go for it instead.
 *
 * @param radius how far around it they are fooled
 */
record Skin(double seconds, double radius) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("skin");

    static final MapCodec<Skin> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.5, 60)
                                            .fieldOf("seconds")
                                            .forGetter(Skin::seconds),
                                    DataCodecs.number("radius", 1, 32)
                                            .optionalFieldOf("radius", 16.0)
                                            .forGetter(Skin::radius))
                            .apply(i, Skin::new));

    private static final int REDRAW = 5;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        SkinEntity body = new SkinEntity(SkinEntity.TYPE, cast.level());
        Vec3 at = cast.caster().position();
        body.moveTo(at.x, at.y, at.z, cast.caster().getYRot(), 0);
        if (cast.level().addFreshEntity(body)) {
            Left left = new Left(cast, at, body);
            // At once, or they strike the caster once more.
            left.fool();
            Spells.start(cast, left);
        }
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.TIME, Grows.SIZE);
    }

    private final class Left extends Standing {
        final SkinEntity body;
        final Vec3 right;
        final Vec3 ahead;
        final DustParticleOptions dust;

        Left(Cast cast, Vec3 at, SkinEntity body) {
            super(cast, at, cast.grown().ticks(seconds), 0);
            this.body = body;
            ahead = cast.ahead();
            right = new Vec3(-ahead.z, 0, ahead.x);
            dust = cast.dust(0.9F);
            sound(1.2F);
        }

        @Override
        protected void stand() {
            if (age() % REDRAW == 0) {
                fool();
                draw();
            }
        }

        void fool() {
            double around = cast.grown().of(Grows.SIZE, radius);
            for (Mob mob :
                    cast.level()
                            .getEntitiesOfClass(
                                    Mob.class,
                                    AABB.ofSize(at, around * 2, around * 2, around * 2),
                                    mob ->
                                            isAfter(mob, cast.caster())
                                                    && Ordinary.enemy(cast.caster(), mob))) {
                turn(mob, body);
            }
        }

        private static boolean isAfter(Mob mob, LivingEntity whom) {
            return mob.getTarget() == whom;
        }

        /** Some mobs think with a target, others with a memory. */
        private static void turn(Mob mob, LivingEntity to) {
            mob.setTarget(to);
            var brain = mob.getBrain();
            if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, to);
            }
        }

        /** The outline of somebody who isn't in there: hollow, with the head hanging. */
        private void draw() {
            part(-0.14, 0, 0.1, 0.72);
            part(0.14, 0, 0.1, 0.72);
            part(0, 0.75, 0.25, 0.68);
            part(-0.38, 0.65, 0.09, 0.75);
            part(0.38, 0.65, 0.09, 0.75);
            Vec3 neck = at.add(ahead.scale(0.18));
            box(neck, 0, 1.4, 0.2, 0.36);
        }

        private void part(double aside, double low, double half, double tall) {
            box(at, aside, low, half, tall);
        }

        private void box(Vec3 from, double aside, double low, double half, double tall) {
            Vec3 left = from.add(right.scale(aside - half)).add(0, low, 0);
            Vec3 other = from.add(right.scale(aside + half)).add(0, low, 0);
            Vec3 up = new Vec3(0, tall, 0);
            Effects.line(cast.level(), dust, left, left.add(up), 0.18);
            Effects.line(cast.level(), dust, other, other.add(up), 0.18);
            Effects.line(cast.level(), dust, left.add(up), other.add(up), 0.18);
        }

        private void sound(float pitch) {
            cast.level()
                    .playSound(
                            null,
                            at.x,
                            at.y,
                            at.z,
                            SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                            SoundSource.PLAYERS,
                            1.5F,
                            pitch * 0.6F);
        }

        /** It folds up, and whoever stood before it sees the caster again. */
        @Override
        public void end() {
            for (Mob mob :
                    cast.level()
                            .getEntitiesOfClass(
                                    Mob.class,
                                    AABB.ofSize(at, 64, 64, 64),
                                    mob -> isAfter(mob, body))) {
                if (cast.caster().isAlive()
                        && cast.caster().level() == mob.level()
                        && mob.canAttack(cast.caster())) {
                    turn(mob, cast.caster());
                } else {
                    mob.setTarget(null);
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            }
            body.discard();
            Effects.cloud(cast.level(), dust, at.add(0, 0.2, 0), 24, new Vec3(0.3, 0.1, 0.3), 0);
            sound(0.8F);
        }
    }
}
