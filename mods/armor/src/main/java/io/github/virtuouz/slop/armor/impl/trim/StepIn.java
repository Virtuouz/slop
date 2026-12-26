package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.RollStrikes;
import io.github.virtuouz.slop.core.api.effect.Effects;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A blow right after a roll carries the player to whom they look at.
 *
 * @param blocks how far at most
 */
public record StepIn(List<Double> blocks) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("step_in");
    static final MapCodec<StepIn> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("blocks", 1, 16)
                                            .fieldOf("blocks")
                                            .forGetter(StepIn::blocks))
                            .apply(i, StepIn::new));

    private static final DustParticleOptions BONE =
            new DustParticleOptions(new Vector3f(0.85F, 0.80F, 0.68F), 0.8F);

    static void register() {
        TrimRules.register(ID, CODEC);
        RollStrikes.offer(
                ID,
                new RollStrikes.Stride() {
                    @Override
                    public double blocks(ServerPlayer player, boolean heavy) {
                        return Trims.rule(player, StepIn.class)
                                .map(active -> active.rule().blocks.get(active.step() - 1))
                                .orElse(0.0);
                    }

                    @Override
                    public void taken(ServerPlayer player, Entity target) {
                        show(player, target);
                    }
                });
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.needsRolls(RuleText.line(ID, value(step)));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    /** Streaks along the way, as of something drawn through the air. */
    private static void show(ServerPlayer player, Entity target) {
        Vec3 to = target.position().subtract(player.position()).multiply(1, 0, 1);
        Vec3 side = new Vec3(-to.z, 0, to.x).normalize().scale(0.35);
        for (int i = -1; i <= 1; i++) {
            Vec3 from = player.position().add(side.scale(i)).add(0, 0.9 + 0.35 * i, 0);
            Effects.line(player.serverLevel(), BONE, from, from.add(to.scale(0.85)), 0.25);
        }
        Effects.cloud(
                player.serverLevel(),
                ParticleTypes.POOF,
                player.position().add(0, 0.1, 0),
                6,
                new Vec3(0.2, 0.02, 0.2),
                0.03);
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.PLAYERS,
                        0.7F,
                        0.6F);
    }
}
