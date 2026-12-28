package io.github.virtuouz.slop.mobaffixes.mob;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * How a look moves apart from its animations: the fields {@code hurt}, {@code death} and {@code
 * own_recovery} of its settings file. A wrong value is told and counts as left out.
 *
 * @param hurtToEnd whether the reaction to a hit plays to its end, or only during the red flash
 * @param hurtLoops the server's loops, such as a weak state, that it interrupts then
 * @param steady the bones that stay with the walk while the reaction is added to it, if the look
 *     names them
 * @param planted the limbs that hold on to the ground meanwhile, though what carries them moves
 * @param redTicks for how long the dying body is red
 * @param ownRecovery the moves that go on at their own speed after the strike
 */
public record LookMotion(
        boolean hurtToEnd,
        Set<String> hurtLoops,
        Optional<Set<String>> steady,
        Set<String> planted,
        int redTicks,
        Set<String> ownRecovery) {
    public static final LookMotion USUAL =
            new LookMotion(
                    false, Set.of(), Optional.empty(), Set.of(), Integer.MAX_VALUE, Set.of());

    private static final Codec<Set<String>> NAMES =
            Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);

    public static LookMotion read(JsonObject look, Consumer<String> mistakes) {
        JsonObject hurt =
                section(look, "hurt", Set.of("to_end", "loops", "steady", "planted"), mistakes);
        JsonObject death = section(look, "death", Set.of("red_ticks"), mistakes);
        return new LookMotion(
                value(hurt, "to_end", Codec.BOOL, USUAL.hurtToEnd, mistakes),
                value(hurt, "loops", NAMES, USUAL.hurtLoops, mistakes),
                value(
                        hurt,
                        "steady",
                        NAMES.xmap(Optional::of, Optional::orElseThrow),
                        USUAL.steady,
                        mistakes),
                value(hurt, "planted", NAMES, USUAL.planted, mistakes),
                value(
                        death,
                        "red_ticks",
                        Codec.intRange(0, Integer.MAX_VALUE),
                        USUAL.redTicks,
                        mistakes),
                value(look, "own_recovery", NAMES, USUAL.ownRecovery, mistakes));
    }

    private static JsonObject section(
            JsonObject look, String name, Set<String> known, Consumer<String> mistakes) {
        if (!look.has(name)) {
            return new JsonObject();
        }
        if (!look.get(name).isJsonObject()) {
            mistakes.accept(name + " must be an object");
            return new JsonObject();
        }
        JsonObject section = look.getAsJsonObject(name);
        for (String key : section.keySet()) {
            if (!known.contains(key)) {
                mistakes.accept(name + " has no field " + key);
            }
        }
        return section;
    }

    private static <T> T value(
            JsonObject from, String name, Codec<T> codec, T usual, Consumer<String> mistakes) {
        if (!from.has(name)) {
            return usual;
        }
        return codec.parse(JsonOps.INSTANCE, from.get(name))
                .ifError(error -> mistakes.accept(name + ": " + error.message()))
                .result()
                .orElse(usual);
    }

    /** Whether the body is red. */
    public boolean red(int hurtTime, int deathTime) {
        return deathTime > 0 ? deathTime <= redTicks : hurtTime > 0;
    }
}
