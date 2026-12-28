package io.github.virtuouz.slop.magic.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A spell, from {@code data/<namespace>/slop_magic/spell}.
 *
 * @param sigil which one traces from a book. It is also the spell's icon
 * @param color of everything that belongs to it, without transparency
 * @param cooldown in seconds
 * @param charge how many seconds a staff takes to charge it
 * @param grows what a stronger cast has more of
 * @param aim how far away a place on the ground can be aimed at, or empty if the spell needs none
 * @param sound when it is released
 */
public record Spell(
        ResourceLocation sigil,
        Kind kind,
        int color,
        double cooldown,
        double charge,
        List<Grows> grows,
        Optional<Double> aim,
        Optional<Holder<SoundEvent>> sound,
        Map<String, ResourceLocation> painters,
        Optional<ResourceLocation> texture,
        List<SpellAction> actions) {
    /** So many actions may be inside each other. */
    static final int MOST_DEEP = 4;

    static final int MOST_ACTIONS = 24;

    /** On so many creatures at once may one action run, all around it multiplied. */
    static final int MOST_TARGETS = 64;

    public enum Kind implements StringRepresentable {
        DAMAGE("damage"),
        CONTROL("control"),
        UTILITY("utility"),
        BUFF("buff");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Codec<ResourceLocation> PAINTER =
            Codec.STRING.comapFlatMap(
                    name -> ResourceLocation.read(name).mapError(error -> "painters: " + error),
                    ResourceLocation::toString);

    public static final Codec<Spell> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<Spell>create(i ->
                                    i.group(
                                                    ResourceLocation.CODEC
                                                            .fieldOf("sigil")
                                                            .forGetter(Spell::sigil),
                                                    Kind.CODEC
                                                            .fieldOf("kind")
                                                            .forGetter(Spell::kind),
                                                    TextColor.CODEC
                                                            .xmap(
                                                                    TextColor::getValue,
                                                                    TextColor::fromRgb)
                                                            .fieldOf("color")
                                                            .forGetter(Spell::color),
                                                    DataCodecs.number("cooldown", 0, 3600)
                                                            .fieldOf("cooldown")
                                                            .forGetter(Spell::cooldown),
                                                    DataCodecs.number("charge", 0, 60)
                                                            .optionalFieldOf("charge", 1.0)
                                                            .forGetter(Spell::charge),
                                                    Grows.CODEC
                                                            .listOf(1, Grows.values().length)
                                                            .fieldOf("grows")
                                                            .forGetter(Spell::grows),
                                                    DataCodecs.number("aim", 1, 48)
                                                            .optionalFieldOf("aim")
                                                            .forGetter(Spell::aim),
                                                    BuiltInRegistries.SOUND_EVENT
                                                            .holderByNameCodec()
                                                            .optionalFieldOf("sound")
                                                            .forGetter(Spell::sound),
                                                    Codec.unboundedMap(Codec.STRING, PAINTER)
                                                            .optionalFieldOf("painters", Map.of())
                                                            .forGetter(Spell::painters),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("texture")
                                                            .forGetter(Spell::texture),
                                                    SpellActions.list()
                                                            .fieldOf("actions")
                                                            .forGetter(Spell::actions))
                                            .apply(i, Spell::new))
                            .validate(Spell::check),
                    "sigil",
                    "kind",
                    "color",
                    "cooldown",
                    "charge",
                    "grows",
                    "aim",
                    "sound",
                    "painters",
                    "texture",
                    "actions");

    public Grown grown(double strength) {
        return new Grown(Set.copyOf(grows), strength);
    }

    /** What keeps it from working at a place, or empty if it can be released there. */
    public Optional<Component> obstacle(Level level, Vec3 place) {
        return actions.stream()
                .flatMap(action -> action.obstacle(level, place).stream())
                .findFirst();
    }

    private static DataResult<Spell> check(Spell spell) {
        for (SpellAction action : spell.actions) {
            if (action.needsTarget()) {
                return DataResult.error(() ->
                        "actions: "
                                + action.type()
                                + " needs somebody to act on, so put it into an action that finds"
                                + " them, such as slop_magic:bolt or slop_magic:area");
            }
        }
        int deep = deep(spell.actions);
        if (deep > MOST_DEEP) {
            return DataResult.error(() ->
                    "actions: they are inside each other "
                            + deep
                            + " deep, but may be at most "
                            + MOST_DEEP);
        }
        int count = count(spell.actions);
        if (count > MOST_ACTIONS) {
            return DataResult.error(
                    () -> "actions: there are " + count + ", but may be at most " + MOST_ACTIONS);
        }
        long targets = targets(spell.actions);
        if (targets > MOST_TARGETS) {
            return DataResult.error(() ->
                    "actions: one may run on "
                            + targets
                            + " creatures at once, but at most "
                            + MOST_TARGETS
                            + " are allowed. Set a smaller \"most\"");
        }
        Set<Grows> known = EnumSet.noneOf(Grows.class);
        collect(spell.actions, known);
        if (spell.aim.isPresent()) {
            known.add(Grows.RANGE);
        }
        for (Grows sort : spell.grows) {
            if (!known.contains(sort)) {
                return DataResult.error(() ->
                        "grows: no action of this spell has any "
                                + sort.getSerializedName()
                                + " to grow");
            }
        }
        return DataResult.success(spell);
    }

    private static int deep(List<SpellAction> actions) {
        return actions.stream().mapToInt(action -> 1 + deep(action.inside())).max().orElse(0);
    }

    private static int count(List<SpellAction> actions) {
        return actions.stream().mapToInt(action -> 1 + count(action.inside())).sum();
    }

    private static long targets(List<SpellAction> actions) {
        return actions.stream()
                .mapToLong(action -> action.targets() * Math.max(1, targets(action.inside())))
                .max()
                .orElse(0);
    }

    private static void collect(List<SpellAction> actions, Set<Grows> into) {
        for (SpellAction action : actions) {
            into.addAll(action.grows());
            collect(action.inside(), into);
        }
    }

    public static Component name(ResourceLocation id) {
        return Component.translatable(id.toLanguageKey("spell"));
    }

    /** What it does, in a sentence or two. */
    public static Component description(ResourceLocation id) {
        return Component.translatable(id.toLanguageKey("spell") + ".description");
    }
}
