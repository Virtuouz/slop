package io.github.virtuouz.slop.magic.client;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.client.paint.BoneFence;
import io.github.virtuouz.slop.magic.client.paint.CorpseCandle;
import io.github.virtuouz.slop.magic.client.paint.LongLook;
import io.github.virtuouz.slop.magic.client.paint.ManyHands;
import io.github.virtuouz.slop.magic.client.paint.ShedSkin;
import io.github.virtuouz.slop.magic.client.paint.StaffLight;
import io.github.virtuouz.slop.magic.client.paint.Teeth;
import io.github.virtuouz.slop.magic.client.paint.Wand;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Client painters for the names in a spell's file. */
public final class SpellPainters {
    private static final Map<ResourceLocation, Painter> PAINTERS = new HashMap<>();
    private static final Map<ResourceLocation, WandPainter> WANDS = new HashMap<>();
    private static final SpellPainters SCENE = new SpellPainters();
    private final LinkedHashMap<Integer, Seen> drawings = new LinkedHashMap<>();

    // Messages may arrive just before a world tick. Start the clock on the first frame,
    // or a fast bolt can vanish before anybody has seen it.
    private static final class Seen {
        final SpellShape.View view;
        double since;
        Vec3 previousEnd;
        boolean drawn, collapsed, continued;

        Seen(SpellShape.View view, long now) {
            this.view = view;
            since = now;
        }

        double elapsed(double now) {
            if (!drawn) {
                drawn = true;
                since = now;
            }
            return continued
                    ? Math.max(-view.shape().age(), now - since)
                    : Math.max(0, now - since);
        }
    }

    private ClientLevel level;

    private SpellPainters() {}

    public static boolean lit(Entity actor) {
        if (SCENE.drawings.isEmpty() || ClientSettings.get().reducedEffects()) return false;
        for (Seen s : SCENE.drawings.values()) {
            var shape = s.view.shape();
            String key = shape.painter().getPath();
            if (key.equals("palm") && shape.target() == actor.getId()) return true;
            if (!(key.equals("staff_beam") && shape.age() >= 12 || key.equals("blast"))) continue;
            Vec3 d = shape.way(), v = actor.getBoundingBox().getCenter().subtract(shape.at());
            if (v.distanceToSqr(d.scale(Math.clamp(v.dot(d) / Math.max(.001, d.lengthSqr()), 0, 1)))
                    < 2.25) return true;
        }
        return false;
    }

    public static float twist(Entity actor, float partial) {
        for (Seen s : SCENE.drawings.values()) {
            var shape = s.view.shape();
            if (shape.target() == actor.getId() && shape.painter().equals(id("splinters"))) {
                double t = (actor.level().getGameTime() - s.since + partial) / 8.;
                return (float) (Math.sin(Math.PI * Math.clamp(t, 0, 1)) * 43 * shape.health());
            }
        }
        return 0;
    }

    private static void reflection(ClientLevel level, SpellShape shape) {
        if (ClientSettings.get().reducedEffects()) return;
        switch (shape.painter().getPath()) {
            case "staff_beam":
                if (shape.age() == 21 && shape.way().lengthSqr() < 24 * 24 - .001)
                    Fx.play(
                            level,
                            id("rupture"),
                            shape.at().add(shape.way()),
                            0,
                            true,
                            1,
                            null,
                            Map.of());
                if (shape.age() < 12 || shape.age() % 2 != 0) return;
                break;
            case "blast":
                break;
            case "recoil":
                Fx.play(
                        level,
                        id("skid"),
                        shape.at(),
                        (float) Math.toDegrees(Math.atan2(-shape.way().x, shape.way().z)),
                        true,
                        1,
                        null,
                        Map.of());
                return;
            case "arrival":
                Fx.play(level, id("shock"), shape.at(), 0, true, 1, null, Map.of());
                return;
            default:
                return;
        }
        int steps = Math.clamp((int) Math.ceil(shape.way().length() / 1.75), 1, 14);
        for (int i = 0; i < steps; i++)
            Fx.play(
                    level,
                    id("path_light"),
                    shape.at().add(shape.way().scale((i + .5) / steps)),
                    0,
                    true,
                    1,
                    null,
                    Map.of());
    }

    @FunctionalInterface
    public interface Painter {
        void draw(Facets brush, Frame frame);
    }

    @FunctionalInterface
    public interface WandPainter {
        void draw(Facets brush, Frame frame, Vec3 tip, boolean firstPerson);
    }

    /** An ornament that follows the wand even during swings. */
    public static void registerWand(ResourceLocation name, WandPainter painter) {
        if (WANDS.putIfAbsent(name, painter) != null) {
            throw new IllegalStateException("Duplicate wand painter " + name);
        }
    }

    /** Call once during client startup. */
    public static void register(ResourceLocation name, Painter painter) {
        if (PAINTERS.putIfAbsent(name, painter) != null)
            throw new IllegalStateException("Duplicate spell painter " + name);
    }

    /** Age and time left include the part of a tick between frames. */
    public record Frame(
            SpellShape.View view,
            Camera camera,
            ClientLevel world,
            float partial,
            double age,
            double left,
            boolean simple,
            boolean quiet) {
        public SpellShape shape() {
            return view.shape();
        }

        public int color() {
            return view.color();
        }

        /** A spell may replace the painter's sheet in its data. */
        public void paint(Facets brush, String fallback) {
            ResourceLocation sheet = view.texture().orElseGet(() -> id(fallback));
            brush.texture(sheet.withPath(path -> "textures/spell/" + path + ".png"), 32, 64);
        }

        public boolean simpleStaff() {
            return simple || ClientSettings.get().reducedEffects();
        }

        public int binding() {
            return switch (view.side()) {
                case OWN -> 0xfff4ce;
                case FRIEND -> 0x26fff0;
                case FOE -> 0xff273d;
            };
        }

        @Nullable
        public Entity target() {
            return shape().target() == 0 ? null : world.getEntity(shape().target());
        }

        public Vec3 at() {
            Entity target = target();
            return target == null ? shape().at() : target.getPosition(partial);
        }

        public boolean firstPerson() {
            return !camera.isDetached() && camera.getEntity() == target();
        }
    }

    public static boolean gathering(LivingEntity actor) {
        return ForceStaff.isForceStaff(actor.getMainHandItem())
                && SCENE.drawings.values().stream()
                        .anyMatch(s ->
                                s.view.owner() == actor.getId()
                                        && (s.view.shape().painter().equals(id("palm"))
                                                || s.view.shape().painter().equals(id("doom_throw"))
                                                || s.view.shape().painter().equals(id("blast"))));
    }

    static void start() {
        register(id("bite"), Teeth::bite);
        register(id("rain"), Teeth::rain);
        register(id("candle"), CorpseCandle::draw);
        register(id("burst"), CorpseCandle::burst);
        register(id("beam"), LongLook::draw);
        register(id("ribs"), BoneFence::draw);
        register(id("hide"), ShedSkin::draw);
        register(id("hands"), ManyHands::grip);
        register(id("summon"), ManyHands::summon);
        register(id("warning"), ManyHands::ring);

        registerWand(id("tongue"), Wand::tongue);
        register(id("fireball"), Wand::fireball);
        register(id("spirits"), Wand::spirits);
        register(id("ring"), Wand::ring);
        register(id("flare"), Wand::flare);
        register(id("bolt"), Wand::bolt);
        register(id("splinters"), StaffLight::splinters);
        register(id("staff_beam"), StaffLight::beam);
        register(id("recoil"), StaffLight::pressure);
        register(id("arrival"), StaffLight::blink);
        register(id("departure"), StaffLight::blink);
        register(id("collapse"), StaffLight::collapse);
        register(id("doom_throw"), StaffLight::toss);
        register(id("small_doom"), StaffLight::doom);
        register(id("blast"), StaffLight::blast);
        register(id("blast_hit"), StaffLight::impact);
        register(id("palm"), StaffLight::palm);
        register(id("prison"), StaffLight::bubble);
        register(id("counter"), StaffLight::counter);
        register(id("bubble"), StaffLight::bubble);
        register(id("bubble_break"), StaffLight::bubble);
        register(id("fang"), Wand::bolt);
        register(id("spike"), Wand::flight);
        register(id("nail"), Wand::pinned);
        register(id("embedded"), Wand::embedded);

        ClientPlayNetworking.registerGlobalReceiver(
                SpellShape.View.TYPE,
                (view, context) -> SCENE.receive(context.client().level, view));
        ClientTickEvents.END_CLIENT_TICK.register(game -> SCENE.expire(game.level));
        WorldRenderEvents.AFTER_ENTITIES.register(SCENE::draw);
    }

    private void expire(ClientLevel world) {
        if (level != world) {
            drawings.clear();
            level = world;
        }
        if (world != null)
            drawings.values()
                    .removeIf(seen ->
                            world.getGameTime() - seen.since
                                    >= 1
                                            + Math.min(
                                                    seen.view
                                                                    .shape()
                                                                    .painter()
                                                                    .equals(id("collapse"))
                                                            ? 26
                                                            : 20,
                                                    seen.view.shape().left()));
    }

    private void receive(ClientLevel world, SpellShape.View view) {
        if (world == null) return;
        if (world != level) expire(world);
        StaffView.receive(view);
        StaffBody.receive(view);
        reflection(world, view.shape());
        int number = view.shape().number();
        if (view.shape().left() <= 0) drawings.remove(number);
        else {
            if (drawings.size() >= 512 && !drawings.containsKey(number)) drawings.pollFirstEntry();
            var next = new Seen(view, world.getGameTime());
            var previous = drawings.put(number, next);
            if (previous != null && previous.drawn && previous.view.owner() == view.owner()) {
                var before = previous.view.shape();
                var after = view.shape();
                int advance = after.age() - before.age();
                double expected = previous.since + advance;
                if (before.painter().equals(after.painter())
                        && advance >= 0
                        && Math.abs(expected - next.since) < 1.5) {
                    next.since = expected;
                    next.drawn = true;
                    next.continued = true;
                    if (after.painter().equals(id("staff_beam")))
                        next.previousEnd = before.at().add(before.way());
                }
            }
        }
    }

    private void draw(WorldRenderContext context) {
        if (drawings.isEmpty() || context.world() != level) return;

        float part = context.tickCounter().getGameTimeDeltaPartialTick(true);
        for (Seen seen : drawings.values()) {
            Painter painter = PAINTERS.get(seen.view.shape().painter());
            if (painter != null) {
                Frame frame = frame(seen, context.camera(), part);
                if (!seen.collapsed
                        && frame.shape().painter().equals(id("counter"))
                        && frame.age() >= 2) {
                    seen.collapsed = true;
                    Vec3 n = frame.shape().way();
                    if (!frame.simpleStaff())
                        Fx.play(
                                level,
                                id(frame.shape().hits() == 0 ? "shell_dust" : "skid"),
                                frame.shape().hits() == 0
                                        ? frame.shape().at()
                                        : frame.shape().at().add(n.multiply(1, 0, 1)),
                                (float) Math.toDegrees(Math.atan2(-n.x, n.z)),
                                true,
                                1,
                                null,
                                Map.of());
                }
                if (!seen.collapsed
                        && frame.age() < 8
                        && frame.shape().painter().equals(id("prison"))) {
                    seen.collapsed = true;
                    Fx.play(level, id("cell_floor"), frame.at(), 0, true, 1, null, Map.of());
                }
                if (!seen.collapsed
                        && frame.age() >= 10
                        && frame.shape().painter().equals(id("collapse"))) {
                    seen.collapsed = true;
                    var at = frame.at();
                    if (!frame.simpleStaff())
                        Fx.play(level, id("implosion"), at, 0, true, 1, null, Map.of());
                    level.playLocalSound(
                            at.x,
                            at.y,
                            at.z,
                            net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                            net.minecraft.sounds.SoundSource.PLAYERS,
                            .8f,
                            .65f,
                            false);
                }
                if (frame.left() > 0) painter.draw(new Facets(context), frame);
            }
        }
    }

    /** The state on the wand needs its actual pose, including the player's swing. */
    @Nullable
    public static Frame onWand(Entity holder) {
        Seen seen = SCENE.drawings.get(-holder.getId());
        if (seen == null
                || holder.level() != SCENE.level
                || !WANDS.containsKey(seen.view.shape().painter())) return null;
        Minecraft game = Minecraft.getInstance();
        Frame frame =
                SCENE.frame(
                        seen,
                        game.gameRenderer.getMainCamera(),
                        game.getTimer().getGameTimeDeltaPartialTick(true));
        return frame.left() > 0 ? frame : null;
    }

    public static void drawWand(Facets brush, Frame frame, Vec3 tip, boolean firstPerson) {
        WANDS.get(frame.shape().painter()).draw(brush, frame, tip, firstPerson);
    }

    private Frame frame(Seen seen, Camera camera, float part) {
        var options = Minecraft.getInstance().options;
        boolean quiet = options.hideLightningFlash().get();
        boolean reduced = options.particles().get() != ParticleStatus.ALL;
        SpellShape shape = seen.view.shape();
        double elapsed = seen.elapsed(level.getGameTime() + (double) part);
        boolean simple =
                quiet || reduced || camera.getPosition().distanceToSqr(shape.at()) > 24 * 24;
        var view = seen.view;
        if (seen.previousEnd != null) {
            Vec3 end =
                    seen.previousEnd.lerp(shape.at().add(shape.way()), Math.clamp(elapsed, 0, 1));
            shape =
                    new SpellShape(
                            shape.number(),
                            shape.painter(),
                            shape.at(),
                            end.subtract(shape.at()),
                            shape.target(),
                            shape.width(),
                            shape.height(),
                            shape.health(),
                            shape.hits(),
                            shape.age(),
                            shape.left());
            view =
                    new SpellShape.View(
                            shape, view.owner(), view.color(), view.side(), view.texture());
        }
        return new Frame(
                view,
                camera,
                level,
                part,
                shape.age() + elapsed,
                shape.left() - elapsed,
                simple,
                quiet);
    }
}
