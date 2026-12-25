package io.github.virtuouz.slop.armor.impl.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.armor.impl.ArmorSettings;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.Amount;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Trigger;
import io.github.virtuouz.slop.core.api.gear.effect.Triggers;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The triggers and actions that armor adds to the core's. */
public final class ArmorEffects {
    static final ResourceLocation HURT_FROM_BEHIND = SlopArmor.id("hurt_from_behind");
    static final ResourceLocation HEAVILY_HURT = SlopArmor.id("heavily_hurt");
    static final ResourceLocation STAND = SlopArmor.id("stand_still");
    static final ResourceLocation SNEAK = SlopArmor.id("sneak_still");
    static final ResourceLocation LAND = SlopArmor.id("land");
    static final ResourceLocation SPRINT = SlopArmor.id("sprint");

    private static final Perf.Part MOVES = Perf.part(SlopArmor.MOD_ID, "movement effects");

    private ArmorEffects() {}

    /** Before any data is read. */
    public static void register() {
        trigger(HURT_FROM_BEHIND, settings -> Optional.empty());
        trigger(HEAVILY_HURT, settings -> Optional.of(number(settings.heavyHit() * 100)));
        trigger(STAND, settings -> Optional.empty());
        trigger(SNEAK, settings -> Optional.empty());
        trigger(LAND, settings -> Optional.of(number(settings.fallBlocks())));
        trigger(SPRINT, settings -> Optional.empty());
        Actions.register(Around.ID, Around.CODEC);
        Actions.register(Trail.ID, Trail.CODEC);
        Actions.register(Reveal.ID, Reveal.CODEC);
        Actions.register(Shove.ID, Shove.CODEC);
        Actions.register(Root.ID, Root.CODEC);
        Actions.register(Hide.ID, Hide.CODEC);
        Actions.register(Quicken.ID, Quicken.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(
                MOVES.server(server -> {
                    Moves.tick(server);
                    Trails.tick(server);
                }));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player) {
                Moves.hurt(player, source.getEntity(), source.getSourcePosition());
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            Moves.clear();
            Trails.clear();
        });
    }

    private static void trigger(
            ResourceLocation id, Function<ArmorConfig.Effects, Optional<String>> number) {
        Triggers.register(id, MapCodec.unit(new Simple(id, number)));
    }

    /** The same effect going off on somebody else. */
    static EffectContext against(EffectContext context, ServerPlayer owner, LivingEntity target) {
        return new EffectContext(
                owner,
                Optional.of(target),
                context.effect(),
                context.event(),
                context.strength(),
                context.damage());
    }

    /** One decimal, and none for whole numbers. */
    private static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }

    private static Codec<Double> number(String name, double min, double max) {
        return DataCodecs.number(name, min, max);
    }

    private static MutableComponent line(ResourceLocation action, Object... values) {
        return Component.translatable(action.toLanguageKey("action"), values);
    }

    private static Component list(List<Action> actions, double strength) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < actions.size(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(actions.get(i).describe(strength));
        }
        return text;
    }

    /**
     * @param number what its text names of the settings, which are the server's
     */
    private record Simple(
            ResourceLocation type, Function<ArmorConfig.Effects, Optional<String>> number)
            implements Trigger {
        @Override
        public Component describe() {
            return Component.translatable(
                    type.toLanguageKey("trigger"),
                    number.apply(ArmorSettings.shown().config().effects()).orElse(""));
        }
    }

    /** Other actions, on every enemy near the player. */
    private record Around(double radius, List<Action> actions) implements Action {
        static final ResourceLocation ID = SlopArmor.id("around");
        static final MapCodec<Around> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("radius", 0.5, 32)
                                                .fieldOf("radius")
                                                .forGetter(Around::radius),
                                        Actions.codec()
                                                .listOf(1, 16)
                                                .fieldOf("actions")
                                                .forGetter(Around::actions))
                                .apply(i, Around::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            ServerPlayer owner = context.owner();
            for (LivingEntity foe :
                    Foes.near(owner, owner.level(), owner.position(), radius, context.target())) {
                EffectContext on = against(context, owner, foe);
                actions.forEach(action -> action.run(on));
            }
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(radius), list(actions, strength));
        }
    }

    /** Other actions, on every enemy that comes where the player just was. */
    private record Trail(double seconds, List<Action> actions) implements Action {
        static final ResourceLocation ID = SlopArmor.id("trail");
        static final MapCodec<Trail> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("seconds", 0.5, 30)
                                                .fieldOf("seconds")
                                                .forGetter(Trail::seconds),
                                        Actions.codec()
                                                .listOf(1, 16)
                                                .fieldOf("actions")
                                                .forGetter(Trail::actions))
                                .apply(i, Trail::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            Trails.leave(context, actions, seconds);
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(seconds), list(actions, strength));
        }
    }

    /** The target glows. {@code amount} is in seconds. */
    private record Reveal(Amount amount) implements Action {
        static final ResourceLocation ID = SlopArmor.id("reveal");
        static final MapCodec<Reveal> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(Reveal::new, Reveal::amount);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            int ticks = (int) Math.round(amount.get(context.strength()) * 20);
            context.target()
                    .ifPresent(target ->
                            target.addEffect(
                                    new MobEffectInstance(
                                            MobEffects.GLOWING, ticks, 0, false, false),
                                    context.owner()));
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(amount.get(strength)));
        }
    }

    /** Throws the target away from the player, less if it resists knockback. */
    private record Shove(Amount amount) implements Action {
        static final ResourceLocation ID = SlopArmor.id("shove");
        static final MapCodec<Shove> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(Shove::new, Shove::amount);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            Vec3 owner = context.owner().position();
            context.target()
                    // From another world there is no direction, as on a trail left there.
                    .filter(target -> target.level() == context.owner().level())
                    .ifPresent(target -> {
                        target.knockback(
                                amount.get(context.strength()),
                                owner.x - target.getX(),
                                owner.z - target.getZ());
                        // A player's own game has to hear of it.
                        target.hurtMarked = true;
                    });
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(amount.get(strength)));
        }
    }

    /** The player is pushed less. {@code amount} is the part of a push that is gone. */
    private record Root(Amount amount) implements Action {
        static final ResourceLocation ID = SlopArmor.id("root");
        static final MapCodec<Root> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(Root::new, Root::amount);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            Moves.root(context.owner(), amount.get(context.strength()));
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(Math.min(1, amount.get(strength)) * 100));
        }
    }

    /** Enemies notice the player later. {@code amount} is the part of the distance that is gone. */
    private record Hide(Amount amount) implements Action {
        static final ResourceLocation ID = SlopArmor.id("hide");
        static final MapCodec<Hide> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(Hide::new, Hide::amount);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            Moves.hide(context.owner(), amount.get(context.strength()));
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(Math.min(1, amount.get(strength)) * 100));
        }
    }

    /**
     * The player is faster for a while. {@code amount} is the part of their speed that is added.
     */
    private record Quicken(Amount amount, double seconds) implements Action {
        static final ResourceLocation ID = SlopArmor.id("quicken");
        static final MapCodec<Quicken> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Amount.CODEC.fieldOf("amount").forGetter(Quicken::amount),
                                        number("seconds", 0.05, 600)
                                                .fieldOf("seconds")
                                                .forGetter(Quicken::seconds))
                                .apply(i, Quicken::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            Moves.quicken(context.owner(), amount.get(context.strength()), seconds);
        }

        @Override
        public Component describe(double strength) {
            return line(ID, number(amount.get(strength) * 100), number(seconds));
        }
    }
}
