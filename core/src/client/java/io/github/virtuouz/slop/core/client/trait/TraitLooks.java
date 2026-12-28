package io.github.virtuouz.slop.core.client.trait;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.impl.trait.TraitMessage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Shows what players' metals have built up. On a weapon light runs up its edge: a streak from the
 * guard to the tip, step by step, and what is stored as beads that drift along all of it. What is
 * lost breaks off, what is released flares up. On armor, motes rise from the body.
 */
public final class TraitLooks {
    private static final int CELLS = 24;
    // The edge is known from halfway up the blade. It goes on toward the grip, by this part of
    // that.
    private static final float DOWN = 0.7F;
    // How far in from the edge the light lies, so that it is on the blade.
    private static final float IN = 0.04F;
    private static final float WIDE = 0.028F;
    // Just outside of the blade, as pictures are a pixel thick.
    private static final float DEEP = 0.049F;
    private static final float LOST = 12;
    private static final float RELEASED = 9;
    private static final float GROWS = 5;

    // The upper half of the edge of a sword of the game, in its picture.
    private static final BladeModel.Edge SWORD =
            new BladeModel.Edge(0.17F, 0.07F, 0.5F, 0.4F, "", 0);

    private static final Map<Integer, List<Light>> LIGHTS = new HashMap<>();

    private TraitLooks() {}

    /** One trait as it is drawn. */
    private static final class Light {
        TraitMessage.Shown shown;
        // What it grows from, and since when.
        float from;
        double since;
        // The last thing that happened, and how full it was then.
        TraitMessage.Event event = TraitMessage.Event.NONE;
        float was;
        double at;

        Light(TraitMessage.Shown shown, double now) {
            this.shown = shown;
            since = now;
        }

        boolean same(TraitMessage.Shown other) {
            return shown.color() == other.color()
                    && shown.weapon() == other.weapon()
                    && shown.stored() == other.stored();
        }

        float level(double now) {
            float to = shown.level() / (float) TraitMessage.MOST;
            return Mth.lerp((float) Math.clamp((now - since) / GROWS, 0, 1), from, to);
        }

        boolean over(double now) {
            return shown.level() == 0 && now - at > LOST && now - since > GROWS;
        }
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                TraitMessage.TYPE, (message, context) -> take(message, time(context.client(), 0)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> LIGHTS.clear());
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            // One's own is made anew in another dimension, and nothing tells of it again.
            if (entity != Minecraft.getInstance().player) {
                LIGHTS.remove(entity.getId());
            }
        });
        ClientTickEvents.END_WORLD_TICK.register(TraitLooks::tick);
    }

    private static double time(Minecraft client, float partial) {
        return client.level == null ? 0 : client.level.getGameTime() + (double) partial;
    }

    private static void take(TraitMessage message, double now) {
        List<Light> lights = LIGHTS.computeIfAbsent(message.entity(), id -> new ArrayList<>());
        List<TraitMessage.Shown> left = new ArrayList<>(message.traits());
        for (Light light : lights) {
            TraitMessage.Shown next = null;
            for (TraitMessage.Shown shown : left) {
                if (light.same(shown)) {
                    next = shown;
                    break;
                }
            }
            left.remove(next);
            if (next == null) {
                TraitMessage.Shown was = light.shown;
                next =
                        new TraitMessage.Shown(
                                was.color(),
                                was.weapon(),
                                was.stored(),
                                0,
                                TraitMessage.Event.NONE);
            }
            change(light, next, now);
        }
        for (TraitMessage.Shown shown : left) {
            Light light = new Light(shown, now);
            change(light, shown, now);
            lights.add(light);
        }
        lights.removeIf(light -> light.over(now));
        if (lights.isEmpty()) {
            LIGHTS.remove(message.entity());
        }
    }

    private static void change(Light light, TraitMessage.Shown next, double now) {
        float level = light.level(now);
        if (next.event() != TraitMessage.Event.NONE) {
            light.event = next.event();
            light.was = Math.max(level, 1F / TraitMessage.MOST);
            light.at = now;
            // What bursts is gone at once.
            level = 0;
        }
        light.from = level;
        light.since = now;
        light.shown = next;
    }

    private static void tick(ClientLevel level) {
        double now = level.getGameTime();
        if (LIGHTS.isEmpty() || level.getGameTime() % 3 != 0) {
            return;
        }
        LIGHTS.values()
                .removeIf(lights -> {
                    lights.removeIf(light -> light.over(now));
                    return lights.isEmpty();
                });
        Minecraft client = Minecraft.getInstance();
        LIGHTS.forEach((id, lights) -> {
            Entity body = level.getEntity(id);
            boolean own = body == client.player && client.options.getCameraType().isFirstPerson();
            if (body == null || own || body.isInvisible()) {
                return;
            }
            for (Light light : lights) {
                if (!light.shown.weapon() && level.random.nextFloat() < light.level(now)) {
                    double turn = level.random.nextDouble() * Math.PI * 2;
                    double wide = body.getBbWidth() * 0.55;
                    level.addParticle(
                            new DustParticleOptions(color(light.shown.color()), 0.6F),
                            body.getX() + Math.cos(turn) * wide,
                            body.getY()
                                    + body.getBbHeight() * (0.3 + 0.4 * level.random.nextDouble()),
                            body.getZ() + Math.sin(turn) * wide,
                            0,
                            0.03,
                            0);
                }
            }
        });
    }

    private static Vector3f color(int color) {
        return new Vector3f(
                (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
    }

    /** After a held item was drawn, with the pose it was drawn in. */
    public static void draw(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers) {
        List<Light> lights = LIGHTS.isEmpty() ? null : LIGHTS.get(holder.getId());
        if (lights == null || stack.isEmpty() || !(holder instanceof Player player)) {
            return;
        }
        boolean main = left == (player.getMainArm() == HumanoidArm.LEFT);
        if (!main && !DualWield.paired(player)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        double now = time(client, client.getTimer().getGameTimeDeltaPartialTick(false));
        BakedModel model =
                client.getItemRenderer().getModel(stack, holder.level(), holder, holder.getId());
        Optional<BladeModel.Edge> edge =
                model instanceof BladeModel blade ? blade.edge() : Optional.empty();
        poses.pushPose();
        model.getTransforms().getTransform(context).apply(left, poses);
        Matrix4f pose = poses.last().pose();
        VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
        int row = 0;
        for (Light light : lights) {
            if (light.shown.weapon()) {
                draw(light, edge.orElse(SWORD), row++, now, pose, buffer);
            }
        }
        poses.popPose();
    }

    private static void draw(
            Light light,
            BladeModel.Edge edge,
            int row,
            double now,
            Matrix4f pose,
            VertexConsumer buffer) {
        float level = light.level(now);
        double since = now - light.at;
        boolean lost = light.event == TraitMessage.Event.LOST && since < LOST;
        boolean released = light.event == TraitMessage.Event.RELEASED && since < RELEASED;
        Vector3f color = color(light.shown.color());
        for (int cell = 0; cell < CELLS; cell++) {
            float along = (cell + 0.5F) / CELLS;
            if (light.shown.stored() ? level > 0 : along <= level) {
                float bright;
                float wide;
                if (light.shown.stored()) {
                    // Beads on their way to the tip, closer and brighter the more there is.
                    double bead = Mth.frac(along * 3 - now * 0.06);
                    bright = level * (0.25F + 0.75F * (float) Math.pow(1 - bead, 2));
                    wide = 0.6F + 0.9F * bright;
                } else {
                    // A slow shimmer, and the newest step the brightest.
                    double wave = Math.sin(now * 0.45 - along * 9);
                    boolean head = along > level - 1.5F / CELLS;
                    bright = head ? 1 : 0.7F + 0.2F * (float) wave;
                    wide = 0.7F + 0.5F * level;
                }
                cell(pose, buffer, edge, along, row, 0, wide, color, bright, head(bright));
            }
            if (lost && along <= light.was) {
                float part = (float) (since / LOST);
                // Each piece flies off in its own way, the same in every frame.
                float far = 0.35F * part * (0.4F + Mth.frac(cell * 0.618F));
                cell(
                        pose,
                        buffer,
                        edge,
                        along,
                        row,
                        cell % 2 == 0 ? far : -far,
                        1 - 0.5F * part,
                        color,
                        1 - part,
                        0.5F * (1 - part));
            }
            if (released) {
                float part = (float) (since / RELEASED);
                cell(
                        pose,
                        buffer,
                        edge,
                        along,
                        row,
                        0,
                        1 + 3 * part,
                        color,
                        1 - part,
                        0.8F * (1 - part));
            }
        }
    }

    private static float head(float bright) {
        // Never quite the metal's own color, which would hardly show on a blade of it.
        return bright >= 1 ? 0.7F : 0.25F;
    }

    /**
     * A small piece of light on the edge.
     *
     * @param off how far beside the edge
     * @param white how much of it is white
     */
    private static void cell(
            Matrix4f pose,
            VertexConsumer buffer,
            BladeModel.Edge edge,
            float along,
            int row,
            float off,
            float wide,
            Vector3f color,
            float bright,
            float white) {
        float dx = (edge.tipX() - edge.x()) * (1 + DOWN);
        float dy = (edge.tipY() - edge.y()) * (1 + DOWN);
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 0.01F || bright <= 0.01F) {
            return;
        }
        float ux = dx / length;
        float uy = dy / length;
        // Across, toward the back of the blade. Several metals lie beside each other.
        float side = off + IN + row * WIDE * 1.6F;
        float x = edge.tipX() - dx * (1 - along) - uy * side;
        float y = edge.tipY() - dy * (1 - along) + ux * side;
        float half = length / CELLS * 0.42F;
        float across = WIDE * wide;
        float[][] corners = {
            {x - ux * half - uy * across, y - uy * half + ux * across},
            {x + ux * half - uy * across, y + uy * half + ux * across},
            {x + ux * half + uy * across, y + uy * half - ux * across},
            {x - ux * half + uy * across, y - uy * half - ux * across}
        };
        float r = Mth.lerp(white, color.x, 1);
        float g = Mth.lerp(white, color.y, 1);
        float b = Mth.lerp(white, color.z, 1);
        for (int face = -1; face <= 1; face += 2) {
            for (int i = 0; i < 4; i++) {
                float[] corner = corners[face < 0 ? i : 3 - i];
                buffer.addVertex(pose, corner[0], corner[1], face * DEEP)
                        .setColor(r, g, b, Math.min(1, bright));
            }
        }
    }
}
