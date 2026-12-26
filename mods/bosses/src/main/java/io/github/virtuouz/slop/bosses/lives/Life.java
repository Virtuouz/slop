package io.github.virtuouz.slop.bosses.lives;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One of the lives of a boss, from a file {@code data/<namespace>/boss_lives/<name>.json}.
 *
 * @param boss the boss it is in this life, or empty for the one the fight began with
 * @param name the translation key of its name on the boss bar, or empty for that boss's own
 * @param health how many times the health in that boss's settings
 * @param fight the file of its attacks, or empty for that boss's own
 * @param form the one it begins this life in, see {@link BossKind#forms}, or empty for the usual
 *     one. What changes it later is a landmark of its attacks, see {@link FormCall}
 * @param followers whether it has the followers of that boss
 * @param xp what it leaves at the end of this life, or empty for that boss's settings
 * @param scene what plays between this life and the next, from the last blow on
 */
public record Life(
        Optional<ResourceLocation> boss,
        Optional<String> name,
        double health,
        Optional<ResourceLocation> fight,
        Optional<String> form,
        boolean followers,
        Optional<Integer> xp,
        Optional<ResourceLocation> scene) {

    /** That of a boss without a file, and of the last life. */
    public static final Life USUAL =
            new Life(
                    Optional.empty(),
                    Optional.empty(),
                    1,
                    Optional.empty(),
                    Optional.empty(),
                    true,
                    Optional.empty(),
                    Optional.empty());

    private static final Codec<Life> ONE =
            RecordCodecBuilder.<Life>create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("boss")
                                                    .forGetter(Life::boss),
                                            Codec.STRING
                                                    .optionalFieldOf("name")
                                                    .forGetter(Life::name),
                                            Codec.doubleRange(0.01, 100)
                                                    .optionalFieldOf("health", 1.0)
                                                    .forGetter(Life::health),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("fight")
                                                    .forGetter(Life::fight),
                                            Codec.STRING
                                                    .optionalFieldOf("form")
                                                    .forGetter(Life::form),
                                            Codec.BOOL
                                                    .optionalFieldOf("followers", true)
                                                    .forGetter(Life::followers),
                                            Codec.intRange(0, 100_000)
                                                    .optionalFieldOf("xp")
                                                    .forGetter(Life::xp),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("scene")
                                                    .forGetter(Life::scene))
                                    .apply(i, Life::new))
                    .validate(Life::check);

    /** The whole file. */
    static final Codec<List<Life>> CODEC =
            ONE.listOf()
                    .validate(lives ->
                            lives.isEmpty()
                                    ? DataResult.error(() -> "there are no lives in it")
                                    : DataResult.success(lives))
                    .fieldOf("lives")
                    .codec();

    private DataResult<Life> check() {
        if (boss.isEmpty()) {
            return DataResult.success(this);
        }
        BossKind kind = kind(boss.get());
        if (kind == null) {
            return DataResult.error(() -> "there is no boss " + boss.get());
        }
        return problem(kind)
                .map(problem -> DataResult.<Life>error(() -> problem))
                .orElse(DataResult.success(this));
    }

    /** What is wrong with it for a boss of this kind. */
    Optional<String> problem(BossKind kind) {
        return form.filter(name -> !kind.forms().containsKey(name))
                .map(name -> kind.name() + " has no form " + name);
    }

    @Nullable
    static BossKind kind(ResourceLocation boss) {
        return Bosses.kinds().stream()
                .filter(kind -> SlopBosses.id(kind.name()).equals(boss))
                .findFirst()
                .orElse(null);
    }
}
