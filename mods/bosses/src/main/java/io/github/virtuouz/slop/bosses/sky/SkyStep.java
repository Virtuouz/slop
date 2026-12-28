package io.github.virtuouz.slop.bosses.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The scene step {@code slop_bosses:sky}: cracks the sky, breaks it open or closes it again. It
 * only shows, so the server does nothing; the players' games work everything out from the scene's
 * clock. The place and looks are those of the first step with a name; later steps of the name only
 * need the effect.
 *
 * @param offset puts it in the air at this distance from the scene's origin instead of in the sky
 * @param seconds how long closing takes; 0 is at once
 */
public record SkyStep(
        Effect effect,
        String name,
        float yaw,
        float elevation,
        Optional<Float> size,
        Optional<Vec3> offset,
        long seed,
        Optional<Integer> color,
        Optional<ResourceLocation> layer,
        double seconds)
        implements SceneStep {
    public static final ResourceLocation TYPE = SlopBosses.id("sky");

    public enum Effect {
        CRACK,
        BREAK,
        CLOSE
    }

    private static final Codec<Effect> EFFECT =
            Codec.STRING.comapFlatMap(
                    word -> {
                        for (Effect effect : Effect.values()) {
                            if (effect.name().toLowerCase(Locale.ROOT).equals(word)) {
                                return DataResult.success(effect);
                            }
                        }
                        return DataResult.error(
                                () -> "effect is crack, break or close, not " + word);
                    },
                    effect -> effect.name().toLowerCase(Locale.ROOT));

    // "#1a0533"
    private static final Codec<Integer> COLOR =
            Codec.STRING.comapFlatMap(
                    word -> {
                        if (!word.matches("#[0-9a-fA-F]{6}")) {
                            return DataResult.error(
                                    () -> "a color is # and six hex digits, not " + word);
                        }
                        return DataResult.success(Integer.parseInt(word.substring(1), 16));
                    },
                    color -> String.format(Locale.ROOT, "#%06x", color));

    static final MapCodec<SkyStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    EFFECT.fieldOf("effect").forGetter(SkyStep::effect),
                                    Codec.STRING
                                            .optionalFieldOf("name", "sky")
                                            .forGetter(SkyStep::name),
                                    Codec.FLOAT
                                            .optionalFieldOf("yaw", 180F)
                                            .forGetter(SkyStep::yaw),
                                    Codec.floatRange(-30, 90)
                                            .optionalFieldOf("elevation", 40F)
                                            .forGetter(SkyStep::elevation),
                                    Codec.floatRange(0.5F, 70)
                                            .optionalFieldOf("size")
                                            .forGetter(SkyStep::size),
                                    Vec3.CODEC.optionalFieldOf("offset").forGetter(SkyStep::offset),
                                    Codec.LONG.optionalFieldOf("seed", 1L).forGetter(SkyStep::seed),
                                    COLOR.optionalFieldOf("color").forGetter(SkyStep::color),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("layer")
                                            .forGetter(SkyStep::layer),
                                    Codec.doubleRange(0, 600)
                                            .optionalFieldOf("seconds", 6.0)
                                            .forGetter(SkyStep::seconds))
                            .apply(i, SkyStep::new));

    /** The place and looks it gives a break, in a scene with this origin. */
    public SkyPane pane(Vec3 origin) {
        float radius = size.orElse(offset.isPresent() ? 2F : 52F);
        return new SkyPane(offset.map(origin::add), yaw, elevation, radius, seed, color, layer);
    }

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return switch (effect) {
            case CRACK -> SkyTimes.CRACK_TICKS;
            case BREAK -> SkyTimes.BREAK_TICKS;
            case CLOSE -> SceneDefinition.ticks(seconds);
        };
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        // Kept apart from the names of placed entities by the space.
        String key = "sky " + name;
        if (effect == Effect.CLOSE) {
            return placed.contains(key)
                    ? Optional.empty()
                    : Optional.of("nothing called \"" + name + "\" has been cracked or broken");
        }
        placed.add(key);
        return Optional.empty();
    }
}
