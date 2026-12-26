package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Jumps;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Sneaking gathers wind, and the next jump goes high up. The fall counts from where it began.
 *
 * @param height how many blocks up
 * @param rest seconds until wind gathers again
 * @param gather seconds of sneaking it takes
 */
public record Leap(List<Double> height, List<Double> rest, double gather) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("leap");
    static final MapCodec<Leap> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("height", 1, 64)
                                            .fieldOf("height")
                                            .forGetter(Leap::height),
                                    TrimRules.steps("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(Leap::rest),
                                    DataCodecs.number("gather", 0.1, 60)
                                            .optionalFieldOf("gather", 1.0)
                                            .forGetter(Leap::gather))
                            .apply(i, Leap::new));

    /** Before what any jump while sneaking sets off, as this one is prepared. */
    private static final int ORDER = 0;

    // Who stands up first and jumps then may still leap.
    private static final int KEEPS = 10;
    // Whoever only peeks over an edge sees nothing of it.
    private static final int SHOWS = 6;
    private static final int TRAIL = 12;
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;
    // What a jump rises in its second tick.
    private static final double NEXT_TICK = 0.33;
    private static final DustParticleOptions WIND =
            new DustParticleOptions(new Vector3f(0.80F, 0.90F, 0.92F), 0.8F);

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static final class State {
        private int sneaking;
        private int kept;
        private int trail;
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        Jumps.use(ID, ORDER, Leap::take);
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(
                ID,
                RuleText.number(gather),
                RuleText.number(height, step),
                RuleText.number(rest, step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(height, step));
    }

    static void tick(ServerPlayer player) {
        var leap = Trims.rule(player, Leap.class);
        State state = STATES.get(player);
        if (leap.isEmpty() || !player.isAlive() || player.isSpectator()) {
            STATES.remove(player);
            return;
        }
        if (state == null) {
            state = new State();
            STATES.put(player, state);
        }
        if (state.trail > 0) {
            trail(player, state);
        }
        int gathered = (int) Math.round(leap.get().rule().gather * 20);
        boolean may =
                player.onGround()
                        && player.isShiftKeyDown()
                        && !player.isPassenger()
                        && !Held.is(player)
                        && !Marks.within(player, ID, leap.get().rule().rest(leap.get().step()));
        if (!may) {
            state.sneaking = 0;
            if (state.kept > 0) {
                state.kept--;
            }
            return;
        }
        state.sneaking++;
        if (state.sneaking >= gathered) {
            state.kept = KEEPS;
        }
        // Nothing gathers where it wouldn't be allowed to lift them.
        if (state.sneaking >= Math.min(SHOWS, gathered)
                && (state.sneaking <= gathered || state.sneaking % 10 == 0)
                && MayMove.refusal(request(player)).isEmpty()) {
            gathering(player, Math.min(1, state.sneaking / (double) gathered));
            if (state.sneaking == gathered) {
                gathered(player);
            }
        }
    }

    private double rest(int step) {
        return rest.get(step - 1);
    }

    private static MayMove.Request request(ServerPlayer player) {
        return new MayMove.Request(player, ID, Optional.empty());
    }

    private static Runnable take(ServerPlayer player) {
        State state = STATES.get(player);
        var leap = Trims.rule(player, Leap.class);
        if (state == null
                || state.kept == 0
                || leap.isEmpty()
                || player.isPassenger()
                || Held.is(player)
                || player.isInWater()
                || !MayMove.ask(request(player))) {
            return null;
        }
        state.kept = 0;
        state.sneaking = 0;
        Vec3 from = player.position();
        int step = leap.get().step();
        Marks.set(player, ID);
        return () -> {
            // By the time their game hears of it, it is at least one tick further up.
            double risen = player.getY() - from.y + NEXT_TICK;
            double left = leap.get().rule().height.get(step - 1) - risen;
            up(player, from, left);
            state.trail = TRAIL;
        };
    }

    private static void up(ServerPlayer player, Vec3 from, double blocks) {
        Vec3 along = player.getKnownMovement();
        player.setDeltaMovement(along.x, speed(blocks), along.z);
        // The player's own game does the flying.
        player.hurtMarked = true;
        // As after a wind charge: what lies above the start is no fall.
        player.currentImpulseImpactPos = from;
        player.setIgnoreFallDamageFromCurrentImpulse(true);
        burst(player.serverLevel(), player, from);
    }

    /** The speed at which somebody has to start to rise this far. */
    public static double speed(double blocks) {
        double low = 0;
        double high = 16;
        for (int i = 0; i < 40; i++) {
            double middle = (low + high) / 2;
            if (rise(middle) < blocks) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return high;
    }

    private static double rise(double speed) {
        double height = 0;
        for (double now = speed; now > 0; now = (now - GRAVITY) * DRAG) {
            height += now;
        }
        return height;
    }

    // How it looks

    /** Two streaks of wind that wind up the player, closer and closer. */
    private static void gathering(ServerPlayer player, double done) {
        ServerLevel level = player.serverLevel();
        double turn = player.tickCount * 0.75;
        double radius = 1.15 - 0.5 * done;
        for (int i = 0; i < 2; i++) {
            double start = turn + i * Math.PI;
            Effects.arc(
                    level,
                    WIND,
                    player.position().add(0, 0.1 + 0.9 * done * (0.5 + 0.5 * i), 0),
                    radius,
                    start,
                    1.1,
                    5);
        }
    }

    private static void gathered(ServerPlayer player) {
        Effects.ring(
                player.serverLevel(),
                // Clouds would sink into the ground next to a player.
                ParticleTypes.POOF,
                player.position().add(0, 0.2, 0),
                0.7,
                0,
                12);
        // Quiet: a sneaking player may have reasons.
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.BREEZE_INHALE,
                        SoundSource.PLAYERS,
                        0.35F,
                        1.5F);
    }

    private static void burst(ServerLevel level, ServerPlayer player, Vec3 at) {
        Effects.dot(level, ParticleTypes.GUST_EMITTER_SMALL, at.add(0, 0.2, 0));
        var ground = level.getBlockState(player.getOnPos());
        if (!ground.isAir()) {
            Effects.cloud(
                    level,
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    at.add(0, 0.1, 0),
                    24,
                    new Vec3(0.6, 0.05, 0.6),
                    0.25);
        }
        level.playSound(
                null, at.x, at.y, at.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.9F, 0.9F);
        level.playSound(
                null,
                at.x,
                at.y,
                at.z,
                SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,
                0.5F,
                0.7F);
    }

    /** The wind lets go of the feet, wider the further down it is. */
    private static void trail(ServerPlayer player, State state) {
        double turn = state.trail * 0.9;
        double wide = 0.35 + 0.05 * (TRAIL - state.trail);
        for (int i = 0; i < 2; i++) {
            Effects.arc(
                    player.serverLevel(),
                    WIND,
                    player.position().add(0, -0.15, 0),
                    wide,
                    turn + i * Math.PI,
                    1.6,
                    6);
        }
        if (state.trail % 3 == 0) {
            Effects.dot(
                    player.serverLevel(),
                    ParticleTypes.SMALL_GUST,
                    player.position().add(0, -0.4, 0));
        }
        state.trail = player.onGround() ? 0 : state.trail - 1;
    }
}
