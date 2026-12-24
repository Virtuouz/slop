package io.github.virtuouz.slop.weapons.impl.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.effect.Action;
import io.github.virtuouz.slop.weapons.api.effect.Actions;
import io.github.virtuouz.slop.weapons.api.effect.Amount;
import io.github.virtuouz.slop.weapons.api.effect.Condition;
import io.github.virtuouz.slop.weapons.api.effect.Conditions;
import io.github.virtuouz.slop.weapons.api.effect.EffectContext;
import io.github.virtuouz.slop.weapons.api.effect.PriceType;
import io.github.virtuouz.slop.weapons.api.effect.Prices;
import io.github.virtuouz.slop.weapons.api.effect.Trigger;
import io.github.virtuouz.slop.weapons.api.effect.Triggers;
import io.github.virtuouz.slop.weapons.api.score.Price;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

/** The registries behind the API, and the triggers, conditions, actions and prices of this mod. */
public final class EffectTypes {
    public static final TypeRegistry<Trigger> TRIGGERS =
            new TypeRegistry<>("trigger", Trigger::type);
    public static final TypeRegistry<Condition> CONDITIONS =
            new TypeRegistry<>("condition", Condition::type);
    public static final TypeRegistry<Action> ACTIONS = new TypeRegistry<>("action", Action::type);
    public static final TypeRegistry<PriceType> PRICES =
            new TypeRegistry<>("price", PriceType::type);

    private static final TagKey<EntityType<?>> BLOODLESS =
            TagKey.create(Registries.ENTITY_TYPE, id("bloodless"));

    public static final ResourceLocation HIT = id("hit");
    public static final ResourceLocation HEAVY_HIT = id("heavy_hit");
    public static final ResourceLocation KILL = id("kill");
    public static final ResourceLocation HURT = id("hurt");
    public static final ResourceLocation USE = id("use");
    public static final ResourceLocation WHILE_HELD = id("while_held");
    public static final ResourceLocation BLOCK = id("block");
    public static final ResourceLocation PERFECT_BLOCK = id("perfect_block");
    public static final ResourceLocation ROLL = id("roll");
    public static final ResourceLocation TARGET_EXPOSED = id("target_exposed");

    private EffectTypes() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    static void register() {
        for (ResourceLocation event : List.of(HIT, KILL, HURT, USE, TARGET_EXPOSED)) {
            simple(event, false);
        }
        for (ResourceLocation event : List.of(HEAVY_HIT, BLOCK, PERFECT_BLOCK, ROLL)) {
            simple(event, true);
        }
        Triggers.register(WHILE_HELD, WhileHeld.CODEC);
        Triggers.register(id("every_n_hits"), EveryNthHit.CODEC);

        Conditions.register(id("target_has_blood"), MapCodec.unit(new HasBlood()));
        Conditions.register(id("target_exposed"), MapCodec.unit(new Exposed()));
        Conditions.register(id("target_health_below"), HealthBelow.CODEC);
        Conditions.register(id("any_of"), AnyOf.CODEC);

        Actions.register(id("damage_over_time"), DamageOverTime.CODEC);
        Actions.register(id("slow"), Slow.CODEC);
        Actions.register(id("bonus_damage"), BonusDamage.CODEC);
        Actions.register(id("heal"), Heal.CODEC);

        Prices.register(id("damage_per_second"), DamagePerSecond.CODEC);
        Prices.register(id("per_unit"), PerUnit.CODEC);
    }

    private static void simple(ResourceLocation event, boolean needsEngine) {
        Simple trigger = new Simple(event, needsEngine);
        Triggers.register(event, MapCodec.unit(trigger));
    }

    /** One decimal, and none for whole numbers. */
    static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }

    private static Component line(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /** A number whose error names the field. */
    private static Codec<Double> number(String name, double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }

    private static Codec<Integer> whole(String name, int min, int max) {
        return Codec.INT.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }

    record Simple(ResourceLocation type, boolean needsEngine) implements Trigger {}

    record WhileHeld(int count) implements Trigger {
        static final MapCodec<WhileHeld> CODEC =
                whole("seconds", 1, 3600)
                        .optionalFieldOf("seconds", 1)
                        .xmap(WhileHeld::new, WhileHeld::count);

        @Override
        public ResourceLocation type() {
            return WHILE_HELD;
        }
    }

    record EveryNthHit(int count) implements Trigger {
        static final MapCodec<EveryNthHit> CODEC =
                whole("n", 1, 1_000_000).fieldOf("n").xmap(EveryNthHit::new, EveryNthHit::count);

        @Override
        public ResourceLocation type() {
            return id("every_n_hits");
        }

        @Override
        public ResourceLocation event() {
            return HIT;
        }
    }

    record HasBlood() implements Condition {
        @Override
        public ResourceLocation type() {
            return id("target_has_blood");
        }

        @Override
        public boolean test(EffectContext context) {
            return context.target().map(target -> !target.getType().is(BLOODLESS)).orElse(false);
        }
    }

    record Exposed() implements Condition {
        @Override
        public ResourceLocation type() {
            return TARGET_EXPOSED;
        }

        @Override
        public boolean test(EffectContext context) {
            return context.target().map(WeakStates::isExposed).orElse(false);
        }
    }

    record HealthBelow(double fraction) implements Condition {
        static final MapCodec<HealthBelow> CODEC =
                number("fraction", 0, 1)
                        .fieldOf("fraction")
                        .xmap(HealthBelow::new, HealthBelow::fraction);

        @Override
        public ResourceLocation type() {
            return id("target_health_below");
        }

        @Override
        public boolean test(EffectContext context) {
            return context.target()
                    .map(target -> target.getHealth() < target.getMaxHealth() * fraction)
                    .orElse(false);
        }

        @Override
        public Component describe() {
            return line("condition.slop_weapons.target_health_below", number(fraction * 100));
        }
    }

    record AnyOf(List<Condition> conditions) implements Condition {
        static final MapCodec<AnyOf> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.lazyInitialized(() -> CONDITIONS.codec())
                                                .listOf(1, 16)
                                                .fieldOf("conditions")
                                                .forGetter(AnyOf::conditions))
                                .apply(i, AnyOf::new));

        @Override
        public ResourceLocation type() {
            return id("any_of");
        }

        @Override
        public boolean test(EffectContext context) {
            return conditions.stream().anyMatch(condition -> condition.test(context));
        }

        @Override
        public Component describe() {
            var text = Component.empty();
            for (int i = 0; i < conditions.size(); i++) {
                if (i > 0) {
                    text.append(line("condition.slop_weapons.or"));
                }
                text.append(conditions.get(i).describe());
            }
            return text;
        }
    }

    record DamageOverTime(Amount amount, double seconds, int maxStacks) implements Action {
        static final MapCodec<DamageOverTime> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Amount.CODEC
                                                .fieldOf("amount")
                                                .forGetter(DamageOverTime::amount),
                                        number("seconds", 0.05, 600)
                                                .fieldOf("seconds")
                                                .forGetter(DamageOverTime::seconds),
                                        whole("max_stacks", 1, 100)
                                                .optionalFieldOf("max_stacks", 1)
                                                .forGetter(DamageOverTime::maxStacks))
                                .apply(i, DamageOverTime::new));

        @Override
        public ResourceLocation type() {
            return id("damage_over_time");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.isAlive() && Harm.allowed(context.owner(), target))
                    .ifPresent(target ->
                            Afflictions.bleed(
                                    context,
                                    target,
                                    amount.get(context.strength()),
                                    (int) Math.round(seconds * 20),
                                    maxStacks));
        }

        @Override
        public Component describe(double strength) {
            return line(
                    "action.slop_weapons.damage_over_time",
                    number(amount.get(strength)),
                    number(seconds),
                    maxStacks);
        }
    }

    /** {@code amount} is the part of the speed that is lost. Bosses are slowed half as long. */
    record Slow(Amount amount, double seconds) implements Action {
        /** However strong, a slowed enemy still moves. */
        static final double MOST = 0.6;

        static final MapCodec<Slow> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Amount.CODEC.fieldOf("amount").forGetter(Slow::amount),
                                        number("seconds", 0.05, 600)
                                                .fieldOf("seconds")
                                                .forGetter(Slow::seconds))
                                .apply(i, Slow::new));

        @Override
        public ResourceLocation type() {
            return id("slow");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.isAlive() && Harm.allowed(context.owner(), target))
                    .ifPresent(target -> {
                        double length = Harm.isBoss(target) ? seconds / 2 : seconds;
                        Afflictions.slow(
                                target,
                                Math.min(amount.get(context.strength()), MOST),
                                (int) Math.round(length * 20));
                    });
        }

        @Override
        public Component describe(double strength) {
            return line(
                    "action.slop_weapons.slow",
                    number(Math.min(amount.get(strength), MOST) * 100),
                    number(seconds));
        }
    }

    record BonusDamage(Amount amount) implements Action {
        static final MapCodec<BonusDamage> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(BonusDamage::new, BonusDamage::amount);

        @Override
        public ResourceLocation type() {
            return id("bonus_damage");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .ifPresent(target ->
                            EffectEngine.damage(
                                    context.owner(),
                                    target,
                                    (float) amount.get(context.strength())));
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_weapons.bonus_damage", number(amount.get(strength)));
        }
    }

    record Heal(Amount amount) implements Action {
        static final MapCodec<Heal> CODEC =
                Amount.CODEC.fieldOf("amount").xmap(Heal::new, Heal::amount);

        @Override
        public ResourceLocation type() {
            return id("heal");
        }

        @Override
        public void run(EffectContext context) {
            ServerPlayer owner = context.owner();
            if (!owner.isAlive()) {
                return;
            }
            owner.heal((float) amount.get(context.strength()));
            ((ServerLevel) owner.level())
                    .sendParticles(
                            ParticleTypes.SOUL,
                            owner.getX(),
                            owner.getY(0.6),
                            owner.getZ(),
                            6,
                            0.3,
                            0.3,
                            0.3,
                            0.02);
        }

        @Override
        public Component describe(double strength) {
            // Health is shown in points, two to a heart.
            return line("action.slop_weapons.heal", number(amount.get(strength)));
        }
    }

    /** The strength is the damage of one hit, so a faster weapon pays more for it. */
    record DamagePerSecond(double uptime) implements PriceType {
        static final MapCodec<DamagePerSecond> CODEC =
                number("uptime", 0.01, 1)
                        .optionalFieldOf("uptime", 1.0)
                        .xmap(DamagePerSecond::new, DamagePerSecond::uptime);

        @Override
        public ResourceLocation type() {
            return id("damage_per_second");
        }

        @Override
        public Price price() {
            return hitsPerSecond -> Price.damagePerSecond().pointsPerUnit(hitsPerSecond) * uptime;
        }
    }

    record PerUnit(double points) implements PriceType {
        static final MapCodec<PerUnit> CODEC =
                number("points", 0.0001, 10_000)
                        .fieldOf("points")
                        .xmap(PerUnit::new, PerUnit::points);

        @Override
        public ResourceLocation type() {
            return id("per_unit");
        }

        @Override
        public Price price() {
            return Price.perUnit(points);
        }
    }
}
