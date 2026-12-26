package io.github.virtuouz.slop.armor.client.gem;

import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Where on the body a gem sits, in pixels of the model, as in the part's own cubes: x to the
 * wearer's left, y down, z backward.
 *
 * @param tilt how far the armor leans back there, in degrees: 0 faces forward, 90 up
 * @param turn how far it faces to the wearer's left, in degrees
 * @param band whether the metal band around the head, body or leg is drawn, which only fits armor
 *     of vanilla's shape
 */
public record GemPlace(
        Part part, float x, float y, float z, float tilt, float turn, float size, boolean band) {
    /** The body part it moves with. */
    public enum Part {
        HEAD(model -> model.head),
        BODY(model -> model.body),
        RIGHT_LEG(model -> model.rightLeg),
        LEFT_LEG(model -> model.leftLeg);

        private final Function<HumanoidModel<?>, ModelPart> part;

        Part(Function<HumanoidModel<?>, ModelPart> part) {
            this.part = part;
        }

        ModelPart of(HumanoidModel<?> model) {
            return part.apply(model);
        }
    }

    /** A place on armor of vanilla's shape. */
    static GemPlace usual(Part part, float y, float z, float tilt) {
        return new GemPlace(part, 0, y, z, tilt, 0, 1, true);
    }
}
