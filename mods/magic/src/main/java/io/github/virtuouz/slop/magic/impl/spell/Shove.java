package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.magic.SlopMagic;
import java.util.Optional;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Throws the foes in front back. Strength is how far. Bosses stay where they are.
 *
 * @param angle the whole opening, in degrees
 */
public record Shove(double range, double angle, double push, double lift) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("shove");

    static final MapCodec<Shove> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("range", 1, 16)
                                            .fieldOf("range")
                                            .forGetter(Shove::range),
                                    DataCodecs.number("angle", 1, 360)
                                            .fieldOf("angle")
                                            .forGetter(Shove::angle),
                                    DataCodecs.number("push", 0, 5)
                                            .fieldOf("push")
                                            .forGetter(Shove::push),
                                    DataCodecs.number("lift", 0, 2)
                                            .fieldOf("lift")
                                            .forGetter(Shove::lift))
                            .apply(i, Shove::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void cast(Cast cast) {
        ServerPlayer caster = cast.caster();
        ServerLevel level = caster.serverLevel();
        Vec3 middle = caster.position().add(0, caster.getBbHeight() / 2, 0);
        double yaw = Math.toRadians(caster.getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        for (LivingEntity foe : Foes.near(caster, level, middle, range, Optional.empty())) {
            Vec3 away = foe.position().subtract(caster.position()).multiply(1, 0, 1);
            // Whoever stands right in the caster goes straight ahead.
            away = away.lengthSqr() < 0.01 ? ahead : away.normalize();
            if (away.dot(ahead) < Math.cos(Math.toRadians(angle / 2))
                    || io.github.virtuouz.slop.core.api.gear.effect.Effects.isBoss(foe)
                    || !caster.hasLineOfSight(foe)) {
                continue;
            }
            double before = foe.getDeltaMovement().y;
            foe.knockback(push * cast.strength(), -away.x, -away.z);
            // Knockback resistance keeps some on the ground.
            if (foe.getDeltaMovement().y > before) {
                foe.push(0, lift * cast.strength(), 0);
            }
            foe.hurtMarked = true;
        }
        draw(cast, level, yaw);
        level.playSound(
                null,
                caster.blockPosition(),
                SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,
                1,
                0.8F);
    }

    /** Three waves that grow with the distance. */
    private void draw(Cast cast, ServerLevel level, double yaw) {
        var dust = new DustParticleOptions(Vec3.fromRGB24(cast.color()).toVector3f(), 1.4F);
        Vec3 middle = cast.caster().position().add(0, 0.9, 0);
        double open = Math.toRadians(angle);
        double start = yaw + Math.PI / 2 - open / 2;
        for (int wave = 1; wave <= 3; wave++) {
            double radius = range * wave / 3;
            Effects.arc(level, dust, middle, radius, start, open, (int) (radius * 6));
            Effects.arc(level, ParticleTypes.CLOUD, middle, radius, start, open, (int) radius * 2);
        }
    }
}
