package io.github.virtuouz.slop.combat.impl.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * What a key with a number sets off: {@code data/<pack>/slop_combat/ability/<id>.json}. See
 * "Abilities" in {@code docs/combat-engine.md}.
 *
 * @param cooldown in seconds
 * @param move the graph it plays, if it has one
 * @param does what else comes of it
 */
public record Ability(
        Sort sort,
        double cooldown,
        Optional<ResourceLocation> move,
        List<Does> does,
        int charges,
        int killWindow) {
    public Ability(Sort sort, double cooldown, Optional<ResourceLocation> move, List<Does> does) {
        this(sort, cooldown, move, does, 1, 0);
    }

    /** When it may begin, and what comes after it. */
    public enum Sort implements StringRepresentable {
        /** Out of any node, and the combo goes on with the node that would have come next. */
        WOVEN,
        /** Out of any node, and the combo is over. */
        FINISHER,
        /** Only between combos. */
        ALONE;

        static final Codec<Sort> CODEC = StringRepresentable.fromEnum(Sort::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum When implements StringRepresentable {
        BEGIN,
        HIT,
        END;

        static final Codec<When> CODEC = StringRepresentable.fromEnum(When::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum To implements StringRepresentable {
        SELF,
        VICTIM;

        static final Codec<To> CODEC = StringRepresentable.fromEnum(To::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * One thing that an ability does: it gives a state, runs an action or plays an effect.
     *
     * @param blow with {@link When#HIT}: only this blow of the move
     * @param to whom, or empty for the victim of a hit and the player otherwise
     */
    public record Does(
            When when,
            Optional<String> blow,
            Optional<To> to,
            Optional<ResourceLocation> state,
            Optional<Action> action,
            double strength,
            Optional<ResourceLocation> effect) {
        static final Codec<Does> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Does>mapCodec(i ->
                                        i.group(
                                                        DataCodecs.named("when", When.CODEC)
                                                                .fieldOf("when")
                                                                .forGetter(Does::when),
                                                        Codec.STRING
                                                                .optionalFieldOf("blow")
                                                                .forGetter(Does::blow),
                                                        DataCodecs.named("to", To.CODEC)
                                                                .optionalFieldOf("to")
                                                                .forGetter(Does::to),
                                                        DataCodecs.named(
                                                                        "state",
                                                                        ResourceLocation.CODEC)
                                                                .optionalFieldOf("state")
                                                                .forGetter(Does::state),
                                                        DataCodecs.named("action", Actions.codec())
                                                                .optionalFieldOf("action")
                                                                .forGetter(Does::action),
                                                        DataCodecs.number("strength", 0, 1024)
                                                                .optionalFieldOf("strength", 1.0)
                                                                .forGetter(Does::strength),
                                                        DataCodecs.named(
                                                                        "effect",
                                                                        ResourceLocation.CODEC)
                                                                .optionalFieldOf("effect")
                                                                .forGetter(Does::effect))
                                                .apply(i, Does::new)))
                        .codec()
                        .validate(Does::checked);

        private DataResult<Does> checked() {
            int things =
                    (state.isPresent() ? 1 : 0)
                            + (action.isPresent() ? 1 : 0)
                            + (effect.isPresent() ? 1 : 0);
            if (things != 1) {
                return DataResult.error(
                        () -> "needs exactly one of state, action and effect, has " + things);
            }
            if (when != When.HIT && blow.isPresent()) {
                return DataResult.error(() -> "blow: only with \"when\": \"hit\"");
            }
            if (when != When.HIT && to.filter(whom -> whom == To.VICTIM).isPresent()) {
                return DataResult.error(() -> "to: a victim only with \"when\": \"hit\"");
            }
            return DataResult.success(this);
        }

        /** Whom it is done to. */
        public To whom() {
            return to.orElse(when == When.HIT ? To.VICTIM : To.SELF);
        }
    }

    public static final Codec<Ability> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Ability>mapCodec(i ->
                                    i.group(
                                                    DataCodecs.named("sort", Sort.CODEC)
                                                            .fieldOf("sort")
                                                            .forGetter(Ability::sort),
                                                    DataCodecs.number("cooldown", 0, 3600)
                                                            .fieldOf("cooldown")
                                                            .forGetter(Ability::cooldown),
                                                    DataCodecs.named("move", ResourceLocation.CODEC)
                                                            .optionalFieldOf("move")
                                                            .forGetter(Ability::move),
                                                    DataCodecs.named("does", Does.CODEC.listOf())
                                                            .optionalFieldOf("does", List.of())
                                                            .forGetter(Ability::does),
                                                    Codec.intRange(1, 8)
                                                            .optionalFieldOf("charges", 1)
                                                            .forGetter(Ability::charges),
                                                    Codec.intRange(0, 72000)
                                                            .optionalFieldOf("kill_window", 0)
                                                            .forGetter(Ability::killWindow))
                                            .apply(i, Ability::new)))
                    .codec()
                    .validate(Ability::checked);

    /**
     * What a player's game needs of it: when it may begin, how long it rests and what it plays.
     * What it does is the server's alone.
     */
    public static final Codec<Ability> SENT =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Sort.CODEC.fieldOf("sort").forGetter(Ability::sort),
                                    Codec.DOUBLE.fieldOf("cooldown").forGetter(Ability::cooldown),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("move")
                                            .forGetter(Ability::move),
                                    Codec.intRange(1, 8)
                                            .optionalFieldOf("charges", 1)
                                            .forGetter(Ability::charges),
                                    Codec.intRange(0, 72000)
                                            .optionalFieldOf("kill_window", 0)
                                            .forGetter(Ability::killWindow))
                            .apply(
                                    i,
                                    (sort, cooldown, move, charges, window) ->
                                            new Ability(
                                                    sort, cooldown, move, List.of(), charges,
                                                    window)));

    public Ability {
        does = List.copyOf(does);
    }

    private DataResult<Ability> checked() {
        if (move.isEmpty() && does.stream().anyMatch(one -> one.when() != When.BEGIN)) {
            return DataResult.error(
                    () -> "does: without a move only \"when\": \"begin\" can happen");
        }
        return DataResult.success(this);
    }

    public int cooldownTicks() {
        return (int) Math.round(cooldown * 20);
    }
}
