package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.api.Standing;
import java.util.Set;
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
        final Vec3 stance;
        final float height;
        final int number = SpellShape.next();

        Left(Cast cast, Vec3 at, SkinEntity body) {
            super(cast, at, cast.grown().ticks(seconds), 0);
            this.body = body;
            // Freeze the facing, head tilt and crouch before the caster slides away.
            stance = cast.ahead().add(0, cast.look().y, 0);
            height = cast.caster().getBbHeight();
            sound(1.2F);
        }

        @Override
        protected void stand() {
            if (age() % REDRAW == 0) {
                fool();
                draw(cast.grown().ticks(seconds) - age());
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

        private void draw(int left) {
            new SpellShape(
                            number,
                            cast.painter("hide"),
                            at,
                            stance,
                            0,
                            body.getBbWidth(),
                            height,
                            1,
                            0,
                            age(),
                            left)
                    .show(cast);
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
            draw(0);
            sound(0.8F);
        }
    }
}
