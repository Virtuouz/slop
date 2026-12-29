package io.github.virtuouz.slop.core.impl.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.Amount;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.effect.Conditions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.core.api.gear.effect.PriceType;
import io.github.virtuouz.slop.core.api.gear.effect.Prices;
import io.github.virtuouz.slop.core.api.gear.effect.Trigger;
import io.github.virtuouz.slop.core.api.gear.effect.Triggers;
import io.github.virtuouz.slop.core.api.gear.score.Price;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The registries behind the API, and the triggers, conditions, actions and prices of this mod. */
public final class EffectTypes {
    public static final TypeRegistry<Trigger> TRIGGERS =
            new TypeRegistry<>("trigger", Trigger::type);
    public static final TypeRegistry<Condition> CONDITIONS =
            new TypeRegistry<>("condition", Condition::type);
    public static final TypeRegistry<Action> ACTIONS = new TypeRegistry<>("action", Action::type);
    public static final TypeRegistry<PriceType> PRICES =
            new TypeRegistry<>("price", PriceType::type);

    /**
     * The namespace of the built-in types, their names and their tags. It is history: they were
     * Slop Weapons' own before the core took them over, and data packs and saved items name them.
     */
    public static final String NAMESPACE = "slop_weapons";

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

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
    }

    /** Those that came from Slop Armor keep their names, which data packs use. */
    private static ResourceLocation armor(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_armor", path);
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
        Actions.register(id("extra_hit_damage"), ExtraHitDamage.CODEC);
        Actions.register(id("pin"), Pin.CODEC);
        Actions.register(id("stagger"), AddStagger.CODEC);
        Actions.register(id("if_boss"), IfBoss.CODEC);
        Actions.register(Around.ID, Around.CODEC);
        Actions.register(Shove.ID, Shove.CODEC);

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

    record EveryNthHit(int count, boolean sameEnemy) implements Trigger {
        static final MapCodec<EveryNthHit> CODEC =
                RecordCodecBuilder.<EveryNthHit>mapCodec(i ->
                                i.group(
                                                whole("n", 1, 1_000_000)
                                                        .fieldOf("n")
                                                        .forGetter(EveryNthHit::count),
                                                Codec.BOOL
                                                        .optionalFieldOf("same_enemy", false)
                                                        .forGetter(EveryNthHit::sameEnemy))
                                        .apply(i, EveryNthHit::new))
                        .validate(trigger ->
                                trigger.sameEnemy && trigger.count < 2
                                        ? DataResult.error(
                                                () -> "n: must be at least 2 with same_enemy")
                                        : DataResult.success(trigger));

        @Override
        public Component describe() {
            return line(
                    "trigger.slop_weapons.every_n_hits" + (sameEnemy ? ".same_enemy" : ""), count);
        }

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
                                    amount.get(context.strength()) * context.share(),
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

    /**
     * {@code amount} is the part of the speed that is lost. Bosses are slowed half as long. With
     * {@code quiet} there is no snow, for what shows itself in another way.
     */
    record Slow(Amount amount, double seconds, boolean quiet) implements Action {
        /** However strong, a slowed enemy still moves. */
        static final double MOST = 0.6;

        static final MapCodec<Slow> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Amount.CODEC.fieldOf("amount").forGetter(Slow::amount),
                                        number("seconds", 0.05, 600)
                                                .fieldOf("seconds")
                                                .forGetter(Slow::seconds),
                                        Codec.BOOL
                                                .optionalFieldOf("quiet", false)
                                                .forGetter(Slow::quiet))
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
                                (int) Math.round(length * context.share() * 20),
                                quiet);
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
                                    (float) (amount.get(context.strength()) * context.share())));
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
            owner.heal((float) (amount.get(context.strength()) * context.share()));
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

    /** {@code fraction} of the damage the hit did, again. Nothing without a hit. */
    record ExtraHitDamage(double fraction) implements Action {
        static final MapCodec<ExtraHitDamage> CODEC =
                number("fraction", 0, 100)
                        .fieldOf("fraction")
                        .xmap(ExtraHitDamage::new, ExtraHitDamage::fraction);

        @Override
        public ResourceLocation type() {
            return id("extra_hit_damage");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .ifPresent(target ->
                            EffectEngine.damage(
                                    context.owner(),
                                    target,
                                    (float) (context.damage() * fraction)));
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_weapons.extra_hit_damage", number(fraction * 100));
        }
    }

    public static void holdFoe(ServerPlayer owner, LivingEntity target, double seconds) {
        if (target.isAlive() && Harm.allowed(owner, target)) {
            hold(target, seconds);
        }
    }

    private static void hold(LivingEntity target, double seconds) {
        if (Immovable.is(target)) {
            Afflictions.slow(target, Slow.MOST, (int) Math.round(seconds * 10), false);
        } else {
            Afflictions.pin(target, (int) Math.round(seconds * 20));
        }
    }

    /** Holds the target where it stands. What can't be moved is only slowed, and half as long. */
    record Pin(double seconds) implements Action {
        static final MapCodec<Pin> CODEC =
                number("seconds", 0.05, 60).fieldOf("seconds").xmap(Pin::new, Pin::seconds);

        @Override
        public ResourceLocation type() {
            return id("pin");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.isAlive() && Harm.allowed(context.owner(), target))
                    .ifPresent(target -> hold(target, seconds * context.share()));
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_weapons.pin", number(seconds));
        }
    }

    /** Fills the stagger bar, which only the combat engine draws and acts on. */
    record AddStagger(double points) implements Action {
        static final MapCodec<AddStagger> CODEC =
                number("points", 0, 10_000)
                        .fieldOf("points")
                        .xmap(AddStagger::new, AddStagger::points);

        @Override
        public ResourceLocation type() {
            return id("stagger");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.isAlive() && Harm.allowed(context.owner(), target))
                    .ifPresent(target -> {
                        if (target instanceof Mob mob) {
                            Stagger.add(mob, context.owner(), points * context.share());
                        }
                    });
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_weapons.stagger", number(points));
        }
    }

    /** One list of actions for bosses, another for everything else. */
    record IfBoss(List<Action> then, List<Action> otherwise) implements Action {
        private static final Codec<List<Action>> LIST =
                Codec.lazyInitialized(() -> ACTIONS.codec()).listOf(0, 16);

        static final MapCodec<IfBoss> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        LIST.optionalFieldOf("then", List.of())
                                                .forGetter(IfBoss::then),
                                        LIST.optionalFieldOf("otherwise", List.of())
                                                .forGetter(IfBoss::otherwise))
                                .apply(i, IfBoss::new));

        @Override
        public ResourceLocation type() {
            return id("if_boss");
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .ifPresent(target ->
                            (Harm.isBoss(target) ? then : otherwise)
                                    .forEach(action -> action.run(context)));
        }

        @Override
        public Component describe(double strength) {
            return line(
                    "action.slop_weapons.if_boss", list(then, strength), list(otherwise, strength));
        }

        private static Component list(List<Action> actions, double strength) {
            var text = Component.empty();
            for (int i = 0; i < actions.size(); i++) {
                if (i > 0) {
                    text.append(", ");
                }
                text.append(actions.get(i).describe(strength));
            }
            return text;
        }
    }

    /** Other actions, on every enemy near the player. */
    record Around(double radius, List<Action> actions) implements Action {
        static final ResourceLocation ID = armor("around");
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
                EffectContext on = context.against(foe);
                actions.forEach(action -> action.run(on));
            }
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_armor.around", number(radius), IfBoss.list(actions, strength));
        }
    }

    /** Throws the target away from the player, less if it resists knockback. */
    record Shove(Amount amount) implements Action {
        static final ResourceLocation ID = armor("shove");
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
                    .filter(target -> !Immovable.is(target))
                    .ifPresent(target -> {
                        target.knockback(
                                amount.get(context.strength()) * context.share(),
                                owner.x - target.getX(),
                                owner.z - target.getZ());
                        // A player's own game has to hear of it.
                        target.hurtMarked = true;
                    });
        }

        @Override
        public Component describe(double strength) {
            return line("action.slop_armor.shove", number(amount.get(strength)));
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
