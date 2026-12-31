package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.core.client.fx.FxLayer;
import io.github.virtuouz.slop.core.client.fx.FxLayers;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A local scene or move cue. Only the pose at departure survives the call. */
public final class Echo implements FxLayer {
    private record Material(
            Curve color,
            Curve rim,
            Curve width,
            Curve opacity,
            boolean additive,
            int copies,
            Curve length,
            Curve stretch)
            implements FxKinds.Plan {
        @Override
        public boolean covers() {
            return !additive;
        }
    }

    private record Departure(LivingEntity actor, float partial, Vec3 direction) {}

    // Core constructs the layers synchronously inside Fx.play on the render thread.
    private static Departure cue;
    private final Material material;
    private final FrozenPose pose;
    private final Vector3f axis;

    private Echo(Material material) {
        this.material = material;
        pose = cue == null ? null : FrozenPose.capture(cue.actor(), cue.partial());
        axis = cue == null ? new Vector3f() : cue.direction().normalize().toVector3f();
    }

    static void register() {
        FxKinds.register(
                "slop_testbed:echo",
                p ->
                        new Material(
                                p.color("color", 0),
                                p.color("rim", 0xffffff),
                                p.curve("width", 1),
                                p.curve("opacity", 1),
                                p.flag("additive", false),
                                p.whole("copies", 1, 1, 16),
                                p.curve("length", 0),
                                p.curve("stretch", 1)));
        FxLayers.register(Material.class, Echo::new);
        FrozenPose.register();
    }

    /** Direction points along the rush. Zero leaves the pose unstretched. */
    public static void play(
            LivingEntity actor, float partial, Vec3 direction, ResourceLocation effect) {
        play(new Departure(actor, partial, direction), effect, actor.getPosition(partial));
    }

    private static void play(Departure at, ResourceLocation effect, Vec3 point) {
        Departure before = cue;
        cue = at;
        try {
            Fx.play(at.actor().level(), effect, point, 0, true, 1, null, Map.of());
        } finally {
            cue = before;
        }
    }

    static boolean run(Minecraft game, String line) {
        if (!line.startsWith("echo ")) return false;
        String[] parts = line.split(" ");
        ResourceLocation effect = ResourceLocation.parse(parts[1]);
        var player = game.player;
        if (parts.length == 3 && parts[2].equals("grid")) {
            var at = new Departure(player, 1, Vec3.ZERO);
            for (int i = 0; i < 20; i++) {
                play(at, effect, player.position().add((i % 5 - 2) * 2, 0, 2 + i / 5 * 2));
            }
        } else {
            play(player, 1, player.getLookAngle(), effect);
        }
        return true;
    }

    @Override
    public void draw(FxDraw at) {
        if (pose == null) return;
        float alpha = at.alpha * material.opacity().at(at.in);
        if (material.additive()) alpha *= at.added;
        if (alpha <= 0) return;
        Vec3 offset = at.at.at().subtract(at.eye);
        float length = material.length().at(at.in);
        float stretch = material.stretch().at(at.in) - 1;
        // Stretch only the component along the rush, about the waist.
        Matrix4f scale = new Matrix4f();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                scale.set(i, j, scale.get(i, j) + stretch * axis.get(i) * axis.get(j));
            }
        }
        for (int i = 0; i < material.copies(); i++) {
            float along = (float) i / Math.max(1, material.copies() - 1);
            Matrix4f model =
                    new Matrix4f()
                            .translation(offset.toVector3f())
                            .translate(
                                    axis.x * along * length,
                                    1 + axis.y * along * length,
                                    axis.z * along * length)
                            .mul(scale)
                            .translate(0, -1, 0);
            pose.draw(
                    model,
                    material.color().colorAt(at.in),
                    material.rim().colorAt(at.in),
                    material.width().at(at.in),
                    Math.clamp(alpha * (1 - 0.65F * along), 0, 1),
                    material.additive());
        }
    }

    @Override
    public void close() {
        if (pose != null) pose.close();
    }
}
