package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;

/** Gives the caster effects. Strength is how long they last. */
public record Boost(List<Given> effects) implements SpellAction {
    /**
     * @param level as the game shows it: the first is 1
     */
    public record Given(Holder<MobEffect> effect, int level, double seconds) {
        static final Codec<Given> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                MobEffect.CODEC
                                                        .fieldOf("effect")
                                                        .forGetter(Given::effect),
                                                Codec.intRange(1, 10)
                                                        .optionalFieldOf("level", 1)
                                                        .forGetter(Given::level),
                                                DataCodecs.number("seconds", 0, 3600)
                                                        .fieldOf("seconds")
                                                        .forGetter(Given::seconds))
                                        .apply(i, Given::new)),
                        "effect",
                        "level",
                        "seconds");
    }

    static final ResourceLocation TYPE = SlopMagic.id("boost");

    static final MapCodec<Boost> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(Given.CODEC.listOf(1, 8).fieldOf("effects").forGetter(Boost::effects))
                            .apply(i, Boost::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void cast(Cast cast) {
        ServerPlayer caster = cast.caster();
        for (Given given : effects) {
            caster.addEffect(
                    // Without swirls, which would hide the fight from the caster.
                    new MobEffectInstance(
                            given.effect(),
                            MagicConfig.ticks(given.seconds() * cast.strength()),
                            given.level() - 1,
                            false,
                            false,
                            true),
                    caster);
        }
        ServerLevel level = caster.serverLevel();
        var dust = new DustParticleOptions(Vec3.fromRGB24(cast.color()).toVector3f(), 1.2F);
        for (int ring = 0; ring < 3; ring++) {
            Vec3 middle = caster.position().add(0, 0.2 + 0.7 * ring, 0);
            Effects.ring(level, dust, middle, 0.9, ring * 0.2, 24);
        }
        level.playSound(
                null,
                caster.blockPosition(),
                SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS,
                0.8F,
                1.5F);
    }
}
