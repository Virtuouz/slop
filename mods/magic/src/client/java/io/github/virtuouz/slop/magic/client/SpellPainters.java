package io.github.virtuouz.slop.magic.client;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.client.paint.BoneFence;
import io.github.virtuouz.slop.magic.client.paint.CorpseCandle;
import io.github.virtuouz.slop.magic.client.paint.LongLook;
import io.github.virtuouz.slop.magic.client.paint.ManyHands;
import io.github.virtuouz.slop.magic.client.paint.ShedSkin;
import io.github.virtuouz.slop.magic.client.paint.Teeth;
import io.github.virtuouz.slop.magic.client.paint.Wand;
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
        boolean drawn;

        Seen(SpellShape.View view, long now) {
            this.view = view;
            since = now;
        }

        double elapsed(double now) {
            if (!drawn) {
                drawn = true;
                since = now;
            }
            return Math.max(0, now - since);
        }
    }

    private ClientLevel level;

    private SpellPainters() {}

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
                                    >= 1 + Math.min(20, seen.view.shape().left()));
    }

    private void receive(ClientLevel world, SpellShape.View view) {
        if (world == null) return;
        if (world != level) expire(world);
        int number = view.shape().number();
        if (view.shape().left() <= 0) drawings.remove(number);
        else {
            if (drawings.size() >= 512 && !drawings.containsKey(number)) drawings.pollFirstEntry();
            drawings.put(number, new Seen(view, world.getGameTime()));
        }
    }

    private void draw(WorldRenderContext context) {
        if (drawings.isEmpty() || context.world() != level) return;

        float part = context.tickCounter().getGameTimeDeltaPartialTick(true);
        for (Seen seen : drawings.values()) {
            Painter painter = PAINTERS.get(seen.view.shape().painter());
            if (painter != null) {
                Frame frame = frame(seen, context.camera(), part);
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
        return new Frame(
                seen.view,
                camera,
                level,
                part,
                shape.age() + elapsed,
                shape.left() - elapsed,
                simple,
                quiet);
    }
}
