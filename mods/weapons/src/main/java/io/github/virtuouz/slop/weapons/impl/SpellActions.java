package io.github.virtuouz.slop.weapons.impl;

import static io.github.virtuouz.slop.core.api.gear.DataCodecs.number;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.effect.Conditions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The parts of spell files that the core doesn't already supply. */
final class SpellActions {
    private SpellActions() {}

    static void register() {
        Conditions.register(id("after_pause"), AfterPause.CODEC);
        Conditions.register(id("full_draw"), MapCodec.unit(new FullDraw()));
        Conditions.register(id("perfect_release"), MapCodec.unit(new PerfectRelease()));
        Actions.register(id("echo"), Echo.CODEC);
        Actions.register(id("flash"), MapCodec.unit(new Flash()));
        Actions.register(id("bite"), Bite.CODEC);
        Actions.register(id("throw"), Throw.CODEC);
        Actions.register(id("in_full"), InFull.CODEC);
        Actions.register(id("late_fire"), LateFire.CODEC);
        SpellShapes.register();
        SpellTicks.register();
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name);
    }

    static String shown(double value) {
        return Double.toString(Math.round(value * 100) / 100.0).replaceFirst("\\.0$", "");
    }

    private static boolean canHit(EffectContext context, LivingEntity target) {
        return context.damage() > 0
                && target.isAlive()
                && context.owner().level() == target.level()
                && Effects.mayHarm(context.owner(), target);
    }

    record AfterPause(double seconds) implements Condition {
        static final MapCodec<AfterPause> CODEC =
                number("seconds", 0.05, 60)
                        .fieldOf("seconds")
                        .xmap(AfterPause::new, AfterPause::seconds);

        @Override
        public ResourceLocation type() {
            return id("after_pause");
        }

        @Override
        public boolean test(EffectContext context) {
            return context.target().filter(target -> canHit(context, target)).isPresent()
                    && SpellTicks.afterPause(context.owner(), seconds);
        }

        @Override
        public Component describe() {
            return Component.translatable(type().toLanguageKey("condition"), shown(seconds));
        }
    }

    /** The hit came from a bow that was fully drawn. */
    record FullDraw() implements Condition {
        @Override
        public ResourceLocation type() {
            return id("full_draw");
        }

        @Override
        public boolean test(EffectContext context) {
            return Shot.isFull();
        }

        @Override
        public Component describe() {
            return Component.translatable(type().toLanguageKey("condition"));
        }
    }

    /**
     * The hit came from a bow let go at the right moment. Unlike a heavy hit, it needs no Slop
     * Combat.
     */
    record PerfectRelease() implements Condition {
        @Override
        public ResourceLocation type() {
            return id("perfect_release");
        }

        @Override
        public boolean test(EffectContext context) {
            return Shot.isPerfect();
        }

        @Override
        public Component describe() {
            return Component.translatable(type().toLanguageKey("condition"));
        }
    }

    record Echo(double seconds, double fraction) implements Action {
        static final MapCodec<Echo> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("seconds", 0.05, 60)
                                                .fieldOf("seconds")
                                                .forGetter(Echo::seconds),
                                        number("fraction", 0, 10)
                                                .fieldOf("fraction")
                                                .forGetter(Echo::fraction))
                                .apply(i, Echo::new));

        @Override
        public ResourceLocation type() {
            return id("echo");
        }

        @Override
        public void run(EffectContext context) {
            var player = context.owner();
            context.target()
                    .filter(target -> canHit(context, target))
                    .ifPresent(target ->
                            SpellTicks.echo(
                                    player,
                                    target,
                                    seconds,
                                    (float) (fraction * context.damage())));
        }

        @Override
        public Component describe(double strength) {
            return Component.translatable(
                    type().toLanguageKey("action"), shown(fraction * 100), shown(seconds));
        }
    }

    record Flash() implements Action {
        @Override
        public ResourceLocation type() {
            return id("flash");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .ifPresent(target ->
                            SpellRelease.send(
                                    SpellRelease.Kind.LIGHT,
                                    context.owner(),
                                    target,
                                    9,
                                    0,
                                    0,
                                    List.of()));
        }
    }

    /** Jaws close on the enemy's legs. Only to be seen and heard, half as long on bosses. */
    record Bite(double seconds) implements Action {
        static final MapCodec<Bite> CODEC =
                number("seconds", 0.05, 60).fieldOf("seconds").xmap(Bite::new, Bite::seconds);

        @Override
        public ResourceLocation type() {
            return id("bite");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.isAlive() && Effects.mayHarm(context.owner(), target))
                    .ifPresent(target -> {
                        double length = Effects.isBoss(target) ? seconds / 2 : seconds;
                        SpellRelease.send(
                                SpellRelease.Kind.BITE,
                                context.owner(),
                                target,
                                (int) Math.round(length * 20),
                                0,
                                0,
                                List.of());
                        target.level()
                                .playSound(
                                        null,
                                        target.blockPosition(),
                                        SoundEvents.EVOKER_FANGS_ATTACK,
                                        SoundSource.PLAYERS,
                                        1,
                                        .7f);
                    });
        }

        @Override
        public Component describe(double strength) {
            return Component.translatable(type().toLanguageKey("action"));
        }
    }

    /**
     * Another action, counted as a whole swing's however small the blow was. For what only the
     * first of several blows can set off, such as after a pause.
     */
    record InFull(Action action) implements Action {
        static final MapCodec<InFull> CODEC =
                Actions.codec().fieldOf("action").xmap(InFull::new, InFull::action);

        @Override
        public ResourceLocation type() {
            return id("in_full");
        }

        @Override
        public void run(EffectContext context) {
            action.run(
                    new EffectContext(
                            context.owner(),
                            context.target(),
                            context.effect(),
                            context.event(),
                            context.strength(),
                            (float) (context.damage() / context.share())));
        }

        @Override
        public Component describe(double strength) {
            return action.describe(strength);
        }
    }

    record Throw(double blocks) implements Action {
        static final MapCodec<Throw> CODEC =
                number("blocks", 0.1, 16).fieldOf("blocks").xmap(Throw::new, Throw::blocks);

        @Override
        public ResourceLocation type() {
            return id("throw");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> canHit(context, target) && !Effects.isBoss(target))
                    .ifPresent(target -> {
                        Vec3 away = target.position().subtract(context.owner().position());
                        if (away.horizontalDistanceSqr() < 1e-5) {
                            away = Vec3.directionFromRotation(0, context.owner().getYRot());
                        }
                        // With 0.4 lift, ground drag then air drag carry unit speed 5.17 blocks.
                        Vec3 velocity = away.multiply(1, 0, 1).normalize().scale(blocks / 5.17);
                        target.setDeltaMovement(velocity.add(0, 0.4, 0));
                        target.hasImpulse = true;
                        target.hurtMarked = true;
                    });
        }

        @Override
        public Component describe(double strength) {
            return Component.translatable(type().toLanguageKey("action"), shown(blocks));
        }
    }

    record LateFire(double seconds, double fraction, double cap, double radius, double splash)
            implements Action {
        static final MapCodec<LateFire> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("seconds", 0.05, 60)
                                                .fieldOf("seconds")
                                                .forGetter(LateFire::seconds),
                                        number("fraction", 0, 10)
                                                .fieldOf("fraction")
                                                .forGetter(LateFire::fraction),
                                        number("cap", 0, 10)
                                                .fieldOf("cap")
                                                .forGetter(LateFire::cap),
                                        number("radius", 0.1, 16)
                                                .fieldOf("radius")
                                                .forGetter(LateFire::radius),
                                        number("splash", 0, 1)
                                                .fieldOf("splash")
                                                .forGetter(LateFire::splash))
                                .apply(i, LateFire::new));

        @Override
        public ResourceLocation type() {
            return id("late_fire");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> canHit(context, target))
                    .ifPresent(target ->
                            SpellTicks.plant(context.owner(), target, context.damage(), this));
        }

        @Override
        public Component describe(double strength) {
            return Component.translatable(
                    type().toLanguageKey("action"),
                    shown(seconds),
                    shown(fraction * 100),
                    shown(cap),
                    shown(radius),
                    shown(splash * 100));
        }
    }
}
