package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Who sprints for a while runs faster, until they stop, strike or are hit.
 *
 * @param faster the part of the speed that is added
 * @param after seconds of sprinting it takes
 */
public record LongRun(List<Double> faster, double after) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("long_run");
    static final MapCodec<LongRun> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("faster", 0, 10)
                                            .fieldOf("faster")
                                            .forGetter(LongRun::faster),
                                    DataCodecs.number("after", 0, 600)
                                            .optionalFieldOf("after", 4.0)
                                            .forGetter(LongRun::after))
                            .apply(i, LongRun::new));

    // Below this in a tick somebody runs against a wall, squared.
    private static final double STEP = 0.05 * 0.05;
    // A corner or a doorstep doesn't end a run.
    private static final int STUMBLE = 5;
    private static final DustParticleOptions SAND =
            new DustParticleOptions(new Vector3f(0.85F, 0.76F, 0.52F), 0.9F);

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static final class State {
        private Vec3 at;
        private int ran;
        private int stopped;
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            over(entity);
            over(source.getEntity());
        });
        // The last hit isn't told as damage.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> over(source.getEntity()));
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, RuleText.number(after), value(step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.percent(faster, step) + "%");
    }

    /** Also once more when the last piece comes off. */
    static void tick(ServerPlayer player) {
        var run = Trims.rule(player, LongRun.class);
        State state = STATES.get(player);
        boolean sprints =
                run.isPresent()
                        && player.isAlive()
                        && player.isSprinting()
                        && !player.isSwimming()
                        && !player.isFallFlying()
                        && !player.isPassenger();
        if (state == null) {
            if (!sprints) {
                return;
            }
            state = new State();
            state.at = player.position();
            STATES.put(player, state);
        }
        double far = player.position().subtract(state.at).multiply(1, 0, 1).lengthSqr();
        state.at = player.position();
        state.stopped = far < STEP ? state.stopped + 1 : 0;
        if (!sprints || state.stopped > STUMBLE) {
            over(player);
            return;
        }
        state.ran++;
        int needed = (int) Math.round(run.get().rule().after * 20);
        if (state.ran < needed) {
            return;
        }
        set(player, run.get().rule().faster.get(run.get().step() - 1));
        if (state.ran == needed) {
            begins(player);
        } else if (state.ran % 3 == 0 && player.onGround()) {
            Effects.cloud(
                    player.serverLevel(),
                    SAND,
                    player.position().add(0, 0.1, 0),
                    2,
                    new Vec3(0.2, 0.05, 0.2),
                    0);
        }
    }

    private static void set(ServerPlayer player, double part) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier now = speed == null ? null : speed.getModifier(ID);
        if (speed != null && (now == null || now.amount() != part)) {
            speed.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            ID, part, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    private static void over(Entity entity) {
        if (entity instanceof ServerPlayer player && STATES.remove(player) != null) {
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(ID);
            }
        }
    }

    private static void begins(ServerPlayer player) {
        Effects.cloud(
                player.serverLevel(),
                SAND,
                player.position().add(0, 0.2, 0),
                14,
                new Vec3(0.35, 0.1, 0.35),
                0);
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.SAND_BREAK,
                        SoundSource.PLAYERS,
                        0.5F,
                        0.7F);
    }
}
