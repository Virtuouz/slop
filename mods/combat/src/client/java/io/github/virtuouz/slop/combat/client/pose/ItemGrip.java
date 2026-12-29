package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a held item's grip and blade are, read from its model, so that the blade points where the
 * pose says, whatever the model's own tilt in the hand. A weapon's picture runs from the grip at
 * the lower left to the tip at the upper right, as vanilla's tools do.
 *
 * @param length from the grip to the tip
 */
public record ItemGrip(
        Vector3f grip,
        Vector3f blade,
        Vector3f face,
        float length,
        Optional<BladeModel.Outline> outline,
        Optional<BladeModel.Edge> edge,
        Matrix4f display) {
    private static final Map<SpriteContents, Optional<BladeModel.Edge>> EDGES = new WeakHashMap<>();

    private static final Optional<BladeModel.Edge> DIAGONAL =
            Optional.of(new BladeModel.Edge(.11F, .11F, .5F, .5F, "metal", 1));

    private static Optional<BladeModel.Edge> edge(BakedModel model, ItemStack stack) {
        if (model instanceof BladeModel drawn && drawn.edge().isPresent()) return drawn.edge();
        if (stack.isEmpty()) return Optional.empty();
        // A custom model can supply its edge. Otherwise use the same diagonal as the grip solver.
        if (model.isCustomRenderer()) return DIAGONAL;
        SpriteContents picture = model.getParticleIcon().contents();
        int n = picture.width();
        if (picture.height() != n || n > 512) return DIAGONAL;
        return EDGES.computeIfAbsent(
                picture,
                sprite ->
                        BladeModel.Edge.of(
                                        n,
                                        .22 * n,
                                        .78 * n,
                                        "metal",
                                        1,
                                        i -> !sprite.isTransparent(0, i % n, i / n))
                                .or(() -> DIAGONAL));
    }

    public static ItemGrip of(
            LivingEntity holder, ItemStack stack, ItemDisplayContext context, boolean left) {
        PoseStack display = new PoseStack();
        var model =
                Minecraft.getInstance()
                        .getItemRenderer()
                        .getModel(stack, holder.level(), holder, holder.getId());
        Optional<BladeModel.Outline> outline =
                model instanceof BladeModel blade ? blade.outline() : Optional.empty();
        model.getTransforms().getTransform(context).apply(left, display);
        Matrix4f matrix = display.last().pose();
        Vector3f grip;
        float length;
        Vector3f blade = matrix.transformDirection(new Vector3f(1, 1, 0));
        if (outline.isPresent()) {
            var shape = outline.get();
            grip = matrix.transformPosition(new Vector3f(shape.gripX(), shape.gripY(), 0));
            length = blade.length() * shape.length() / (float) Math.sqrt(2);
        } else {
            grip = matrix.transformPosition(new Vector3f(-0.28F, -0.28F, 0));
            length = matrix.transformPosition(new Vector3f(0.5F, 0.5F, 0)).distance(grip);
        }
        return new ItemGrip(
                grip,
                blade.normalize(),
                matrix.transformDirection(new Vector3f(0, 0, 1)).normalize(),
                length,
                outline,
                edge(model, stack),
                matrix);
    }

    /** The turn that brings the blade to {@code to} and its flat side as near {@code side}. */
    public Quaternionf turn(Vector3f to, Vector3f side) {
        Matrix3f from = basis(blade, face);
        return basis(to, side).mul(from.transpose()).getNormalizedRotation(new Quaternionf());
    }

    private static Matrix3f basis(Vector3f along, Vector3f side) {
        Vector3f x = new Vector3f(along).normalize();
        Vector3f y = new Vector3f(side).sub(new Vector3f(x).mul(x.dot(side)));
        if (y.lengthSquared() < 1.0E-6F) {
            // The side lies along the blade: any other does.
            y.set(x.y, x.z, x.x).sub(new Vector3f(x).mul(x.dot(y)));
        }
        y.normalize();
        return new Matrix3f(x, y, new Vector3f(x).cross(y));
    }

    static Vector3f vector(Vec3 v, float x, float y, float z) {
        return new Vector3f((float) v.x * x, (float) v.y * y, (float) v.z * z);
    }
}
