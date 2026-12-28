package io.github.virtuouz.slop.bosses.client.render;

import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.Reader;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * What of a model trails behind its animation: {@code trails/<model>.json}. Without the file,
 * nothing does. Lengths are in blocks, for a boss of its usual size.
 *
 * @param still animations that begin so are shown as they were made: a fall that has to end on the
 *     ground, or a dance
 * @param body where nothing that trails may go: her limbs, and what a warning is read from
 */
record Trails(List<String> still, List<Limb> body, List<Chains> chains, List<Floating> floating) {
    /** Everything this near to the line between two bones. */
    record Limb(String from, String to, double radius) {
        private static final Codec<Limb> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.STRING.fieldOf("from").forGetter(Limb::from),
                                        Codec.STRING.fieldOf("to").forGetter(Limb::to),
                                        Codec.DOUBLE.fieldOf("radius").forGetter(Limb::radius))
                                .apply(i, Limb::new));
    }

    /**
     * How something swings.
     *
     * @param quick how soon it follows: 6 is a heavy plate, 12 light cloth
     * @param damping how soon it is calm again: at 1 it never swings past
     * @param air how much it is held back while it is carried along
     */
    record Swing(double quick, double damping, double air) {
        private static final Codec<Swing> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        // Quicker than its steps can follow, it would never settle.
                                        Codec.doubleRange(1, 40)
                                                .fieldOf("quick")
                                                .forGetter(Swing::quick),
                                        Codec.doubleRange(0.1, 1)
                                                .fieldOf("damping")
                                                .forGetter(Swing::damping),
                                        Codec.doubleRange(0, 1)
                                                .fieldOf("air")
                                                .forGetter(Swing::air))
                                .apply(i, Swing::new));
    }

    /**
     * Hair and cloth: chains of the same kind.
     *
     * @param stages the stages in which they are to be seen
     * @param bones for each chain its bones, each the parent of the next
     * @param tip how far the last bone hangs down, in the model's pixels; 0 if as far as the one
     *     before it
     * @param first by how many degrees the first joint bends off the animation at most
     * @param last the same for the last joint; those between are between
     */
    record Chains(
            List<Integer> stages,
            List<List<String>> bones,
            double tip,
            Swing swing,
            double first,
            double last) {
        private static final Codec<Chains> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT
                                                .listOf()
                                                .fieldOf("stages")
                                                .forGetter(Chains::stages),
                                        Codec.STRING
                                                .listOf()
                                                .listOf()
                                                .fieldOf("bones")
                                                .forGetter(Chains::bones),
                                        Codec.DOUBLE
                                                .optionalFieldOf("tip", 0.0)
                                                .forGetter(Chains::tip),
                                        Swing.CODEC.fieldOf("swing").forGetter(Chains::swing),
                                        Codec.DOUBLE.fieldOf("first").forGetter(Chains::first),
                                        Codec.DOUBLE.fieldOf("last").forGetter(Chains::last))
                                .apply(i, Chains::new));
    }

    /**
     * Parts that hang on nothing.
     *
     * @param reach how far off its place each is at most
     * @param tilt by how many degrees it turns off the animation at most
     * @param gather how much of the way to the body they are drawn in while it races along
     */
    record Floating(
            List<Integer> stages,
            List<String> bones,
            Swing swing,
            double reach,
            double tilt,
            double gather) {
        private static final Codec<Floating> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT
                                                .listOf()
                                                .fieldOf("stages")
                                                .forGetter(Floating::stages),
                                        Codec.STRING
                                                .listOf()
                                                .fieldOf("bones")
                                                .forGetter(Floating::bones),
                                        Swing.CODEC.fieldOf("swing").forGetter(Floating::swing),
                                        Codec.DOUBLE.fieldOf("reach").forGetter(Floating::reach),
                                        Codec.DOUBLE.fieldOf("tilt").forGetter(Floating::tilt),
                                        Codec.DOUBLE
                                                .optionalFieldOf("gather", 0.0)
                                                .forGetter(Floating::gather))
                                .apply(i, Floating::new));
    }

    private static final Codec<Trails> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.STRING
                                            .listOf()
                                            .optionalFieldOf("still", List.of())
                                            .forGetter(Trails::still),
                                    Limb.CODEC
                                            .listOf()
                                            .optionalFieldOf("body", List.of())
                                            .forGetter(Trails::body),
                                    Chains.CODEC
                                            .listOf()
                                            .optionalFieldOf("chains", List.of())
                                            .forGetter(Trails::chains),
                                    Floating.CODEC
                                            .listOf()
                                            .optionalFieldOf("floating", List.of())
                                            .forGetter(Trails::floating))
                            .apply(i, Trails::new));

    /** Those of a model, or null if nothing of it trails. */
    @Nullable
    static Trails of(String model) {
        ResourceLocation file = SlopBosses.id("trails/" + model + ".json");
        var found = Minecraft.getInstance().getResourceManager().getResource(file);
        if (found.isEmpty()) {
            return null;
        }
        try (Reader reader = found.get().openAsReader()) {
            return read(reader);
        } catch (IOException | RuntimeException e) {
            SlopBosses.LOGGER.warn("Could not read {}: nothing of it trails", file, e);
            return null;
        }
    }

    static Trails read(Reader reader) {
        return CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(reader))
                .getOrThrow(JsonParseException::new);
    }

    /** What of it is to be seen in one stage. */
    Trails at(int stage) {
        return new Trails(
                still,
                body,
                chains.stream().filter(kind -> kind.stages.contains(stage)).toList(),
                floating.stream().filter(kind -> kind.stages.contains(stage)).toList());
    }

    boolean isEmpty() {
        return chains.isEmpty() && floating.isEmpty();
    }

    boolean isStill(String animation) {
        return still.stream().anyMatch(animation::startsWith);
    }
}
