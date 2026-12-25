package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.client.render.WornParts.Aura;
import io.github.virtuouz.slop.bosses.client.render.WornParts.Part;
import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * Draws the boxes of a model with {@link WornParts}: those of the state it is in, box by box while
 * it changes from one to the other, with the pieces that come off it on the way.
 *
 * <p>In a second pass, of what has light of its own, the light of a change comes up along each box:
 * that of an instrument that wakes, and that which shows through where the surface breaks.
 */
final class WornRenderer {
    // How much of a change it takes for one box to go through its own.
    private static final float BREAK = 0.12F;
    private static final float WAKE = 0.35F;
    private static final float FLIGHT = 0.3F;
    private static final float COME_APART = 0.35F;
    // The way everything goes that comes off him, and how far, in blocks at the model's own size.
    private static final Vector3f AWAY = new Vector3f(-0.79F, 0.61F, 0.1F);
    private static final float AWAY_FAR = 4.5F;
    // While an instrument is awake it is drawn this much larger, and breathes, and all the rest of
    // him is this much darker: it has to be told at a glance on a body full of color.
    private static final float LARGER = 0.09F;
    private static final float BREATH = 0.025F;
    private static final float DIMMED = 0.42F;

    /** How far each instrument of one boss is awake, which goes up and down over a moment. */
    private static final class Levels {
        private final float[] at = new float[Instrument.values().length];
        private float when;
    }

    /** A glow to draw once the boxes are done. */
    record Shine(Vector3f at, Aura aura, float strength) {}

    private final LookRenderer<?> renderer;
    private final WornParts parts;
    private final Map<Entity, Levels> levels = new WeakHashMap<>();
    private final List<Shine> shines = new ArrayList<>();

    private float wear;
    private float scattered;
    private float time;
    private float[] awake = new float[Instrument.values().length];
    // How far the instrument that is most awake is.
    private float mostAwake;
    private boolean lightPass;

    // Of the box that is drawn now, if its light comes up along it.
    private boolean fades;
    private Part part;
    private float reached;
    private float span;

    WornRenderer(LookRenderer<?> renderer, WornParts parts) {
        this.renderer = renderer;
        this.parts = parts;
    }

    void begin(Entity entity, float partialTick) {
        if (!(entity instanceof Animated shown)) {
            return;
        }
        time = entity.tickCount + partialTick;
        wear = shown.wear(partialTick);
        scattered = shown.scattered(partialTick);
        Levels own = levels.get(entity);
        boolean first = own == null;
        if (first) {
            own = new Levels();
            levels.put(entity, own);
        }
        float passed = Math.max(0, time - own.when);
        own.when = time;
        for (int i = 0; i < own.at.length; i++) {
            boolean wakes = (shown.awake() >> i & 1) != 0;
            float step = wakes ? passed / Bula.WAKE_TICKS : -passed / Bula.SLEEP_TICKS;
            own.at[i] = first ? wakes ? 1 : 0 : Math.clamp(own.at[i] + step, 0, 1);
        }
        awake = own.at;
        mostAwake = 0;
        for (float level : awake) {
            mostAwake = Math.max(mostAwake, level);
        }
    }

    void light(boolean pass) {
        lightPass = pass;
        shines.clear();
    }

    List<Shine> shines() {
        return shines;
    }

    boolean fades() {
        return fades;
    }

    void draw(
            PoseStack pose,
            GeoBone bone,
            VertexConsumer buffer,
            int light,
            int overlay,
            int color) {
        if (bone.isHidden()) {
            return;
        }
        int instrument = parts.instrument(bone.getName());
        float woken = instrument < 0 ? 0 : awake[instrument];
        // The one who is freed doesn't come apart with him.
        boolean stays = bone.getName().startsWith("spirit");
        int shade = lightPass ? color : darker(color, DIMMED * (mostAwake - woken));
        Aura aura = instrument < 0 ? null : parts.aura(bone.getName());
        pose.pushPose();
        if (aura != null && woken > 0) {
            grow(pose, aura.middle(), instrument, woken);
        }
        for (Part each : parts.parts(bone)) {
            if (lightPass && !each.lit()) {
                continue;
            }
            float gone = stays ? 0 : gone(each);
            if (gone >= 1 || !shown(each, woken)) {
                continue;
            }
            pose.pushPose();
            move(pose, each, instrument, woken);
            if (gone > 0) {
                scatter(pose, each, gone);
            }
            part = each;
            renderer.renderCube(pose, each.cube(), buffer, light, overlay, shade);
            pose.popPose();
            fades = false;
        }
        if (lightPass && woken > 0 && scattered <= 0 && aura != null) {
            Vector3f at = pose.last().pose().transformPosition(aura.middle(), new Vector3f());
            float pulse = 0.88F + 0.12F * breath(instrument);
            // It flares up as it wakes, and settles.
            float flare = 0.8F * Mth.sin(Mth.PI * woken);
            shines.add(new Shine(at, aura, Math.min(1.7F, Mth.sqrt(woken) * pulse + flare)));
        }
        pose.popPose();
    }

    private float breath(int instrument) {
        return Mth.sin(time * 0.22F + instrument);
    }

    private void grow(PoseStack pose, Vector3f middle, int instrument, float woken) {
        float size =
                1
                        + LARGER * woken * (1 + 0.7F * Mth.sin(Mth.PI * woken))
                        + BREATH * woken * breath(instrument);
        pose.translate(middle.x, middle.y, middle.z);
        pose.scale(size, size, size);
        pose.translate(-middle.x, -middle.y, -middle.z);
    }

    private static int darker(int color, float by) {
        if (by <= 0) {
            return color;
        }
        int left = Math.round(255 * (1 - by));
        return FastColor.ARGB32.multiply(color, FastColor.ARGB32.color(255, left, left, left));
    }

    /** How far the box has broken: 0 whole, 1 done. */
    private float broken(float from) {
        return Math.clamp((wear * (1 + BREAK) - from) / BREAK, 0, 1);
    }

    /** Whether the box is there now, and in this pass how much of its light. */
    private boolean shown(Part each, float woken) {
        boolean done = broken(Math.max(each.from(), each.to())) >= 1;
        boolean begun = broken(Math.min(each.from(), each.to())) > 0;
        return switch (each.kind()) {
            case ALWAYS -> true;
            case FIRST -> !done;
            // Its light comes up over the first state's box, which it then takes the place of.
            case SECOND -> done || begun && lightPass && fade(wear * (1 + BREAK), BREAK);
            case FLAKE -> begun;
            case AWAKE_FIRST -> woken > 0 && !done && lightPass && wakes(woken);
            case AWAKE_SECOND -> woken > 0 && done && lightPass && wakes(woken);
        };
    }

    private boolean wakes(float woken) {
        return fade(woken * (1 + WAKE), WAKE);
    }

    private boolean fade(float at, float over) {
        fades = true;
        reached = at;
        span = over;
        return true;
    }

    /** To where the box is while it goes from one place to the other. */
    private void move(PoseStack pose, Part each, int instrument, float woken) {
        if (each.off() == null) {
            return;
        }
        float left =
                switch (each.kind()) {
                    case SECOND, FLAKE ->
                            instrument >= 0 && each.kind() == WornParts.Kind.SECOND
                                    ? woken
                                    : 1 - flown(each);
                    default -> woken;
                };
        // It hangs in the air, never quite still.
        float sway = each.kind() == WornParts.Kind.FLAKE ? 1 - left : 0;
        float eased = left * left * (3 - 2 * left);
        Vector3f middle = each.middle();
        float phase = each.far() * 40 + each.from() * 90;
        pose.translate(
                each.off().x * eased + middle.x + 0.05F * sway * Mth.sin(time * 0.031F + phase),
                each.off().y * eased + middle.y + 0.09F * sway * Mth.sin(time * 0.043F + phase * 2),
                each.off().z * eased + middle.z);
        pose.mulPose(new Quaternionf().slerp(each.turn(), eased));
        if (sway > 0) {
            pose.mulPose(new Quaternionf().rotateY(0.25F * sway * Mth.sin(time * 0.027F + phase)));
        }
        pose.translate(-middle.x, -middle.y, -middle.z);
    }

    private float flown(Part each) {
        return Math.clamp((wear * (1 + FLIGHT) - each.from()) / FLIGHT, 0, 1);
    }

    /** The outer parts of him go first, those by the globe last. */
    private float gone(Part each) {
        return scattered <= 0
                ? 0
                : Math.clamp((scattered * (1 + COME_APART) - 1 + each.far()) / COME_APART, 0, 1);
    }

    private static void scatter(PoseStack pose, Part each, float gone) {
        Vector3f middle = each.middle();
        float phase = each.far() * 77 + middle.x * 3 + middle.y * 5;
        float far = AWAY_FAR * gone * gone * (0.6F + 0.4F * Mth.sin(phase));
        pose.translate(
                middle.x + AWAY.x * far,
                middle.y + AWAY.y * far + 0.3F * gone * Mth.sin(phase * 3),
                middle.z + AWAY.z * far + 0.8F * gone * gone * Mth.cos(phase * 2));
        pose.mulPose(
                new Quaternionf()
                        .rotateAxis(gone * gone * 3, Mth.sin(phase), Mth.cos(phase), 0.5F));
        float size = 1 - gone * gone;
        pose.scale(size, size, size);
        pose.translate(-middle.x, -middle.y, -middle.z);
    }

    /** A face whose light comes up from one end of its box to the other. */
    void fadeIn(
            GeoQuad quad,
            Matrix4f pose,
            Vector3f normal,
            VertexConsumer buffer,
            int light,
            int overlay) {
        Vector3f at = new Vector3f();
        float height = Math.max(1.0E-4F, part.high() - part.low());
        for (GeoVertex vertex : quad.vertices()) {
            float up = (vertex.position().y - part.low()) / height;
            float when = Mth.lerp(up, part.from(), part.to());
            float strength = Math.clamp((reached - when) / span, 0, 1);
            pose.transformPosition(vertex.position(), at);
            buffer.addVertex(
                    at.x,
                    at.y,
                    at.z,
                    FastColor.ARGB32.color(Math.round(strength * 255), 255, 255, 255),
                    vertex.texU(),
                    vertex.texV(),
                    overlay,
                    light,
                    normal.x,
                    normal.y,
                    normal.z);
        }
    }
}
