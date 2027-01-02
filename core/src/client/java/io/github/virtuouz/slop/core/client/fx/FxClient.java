package io.github.virtuouz.slop.core.client.fx;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.fx.Attach;
import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.Inputs;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import io.github.virtuouz.slop.core.impl.fx.BuiltInKinds;
import io.github.virtuouz.slop.core.impl.fx.BurstPlan;
import io.github.virtuouz.slop.core.impl.fx.FirePlan;
import io.github.virtuouz.slop.core.impl.fx.FlamePlan;
import io.github.virtuouz.slop.core.impl.fx.FxMessage;
import io.github.virtuouz.slop.core.impl.fx.MarkPlan;
import io.github.virtuouz.slop.core.impl.fx.Playing;
import io.github.virtuouz.slop.core.impl.fx.RingPlan;
import io.github.virtuouz.slop.core.impl.fx.RoundPlan;
import io.github.virtuouz.slop.core.impl.fx.RubblePlan;
import io.github.virtuouz.slop.core.impl.fx.SparksPlan;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * The effects this player sees. The server says which play ({@link FxMessage}); here they are kept,
 * aged and drawn after the mobs, the farthest first. Nothing here touches the game's rules.
 */
public final class FxClient {
    /** The nearest so many may be drawn with everything. */
    public static final int FULL = 8;

    /** The nearest so many may be drawn better than plainly. */
    public static final int LESS = 24;

    /** Beyond so many the farthest are left out, unless they warn. */
    public static final int MOST = 64;

    private static final Map<Integer, Live> LIVE = new LinkedHashMap<>();
    private static int ticks;

    private FxClient() {}

    /** One layer that is drawn in this picture. */
    private record Piece(
            Live live, int layer, FxDraw d, Frame at, @Nullable Frame far, double distance) {}

    /** One effect and what it hangs on. */
    private static final class Live {
        final int number;
        final ResourceLocation id;
        final ClientLevel world;
        FxMessage.Target first;
        boolean local;
        boolean once;
        @Nullable final FxMessage.Target second;
        Playing playing;
        FxLayer[] layers;
        boolean[] broken;
        StressScenes.Holder sample;
        boolean seen;
        boolean dying;
        // Where each attachment was last, for when the holder is gone or its turning is late.
        final Map<Attach, Frame> last = new HashMap<>();
        final Map<Attach, Quaternionf[]> late = new HashMap<>();
        float day;
        double distance;
        int level;
        boolean rubble;
        Set<String> firstBones = Set.of();
        Set<String> secondBones = Set.of();

        Live(FxMessage message, FxFile file, ClientLevel world) {
            number = message.number();
            id = message.effect();
            this.world = world;
            first = message.first();
            second = message.second();
            playing = new Playing(file, message.age(), message.strength(), message.values());
            begin(file);
        }

        void begin(FxFile file) {
            rubble = false;
            layers = new FxLayer[file.layers().size()];
            broken = new boolean[layers.length];
            firstBones = new HashSet<>();
            secondBones = new HashSet<>();
            for (int i = 0; i < layers.length; i++) {
                FxFile.Layer layer = file.layers().get(i);
                layers[i] = FxLayers.begin(layer.plan());
                rubble |= layers[i] instanceof RubbleLayer;
                wantBones(layer.at());
                wantBones(layer.far());
            }
            want();
        }

        private void wantBones(@Nullable Attach attachment) {
            for (Attach a = attachment; a != null; a = a.otherwise()) {
                if (!a.bone().isEmpty()) {
                    (a.second() ? secondBones : firstBones).add(a.bone());
                }
            }
        }

        void want() {
            if (!first.isPlace()) {
                FxBones.want(first.entity(), firstBones);
            }
            if (second != null && !second.isPlace()) {
                FxBones.want(second.entity(), secondBones);
            }
        }

        void close() {
            for (FxLayer layer : layers) {
                if (layer != null) {
                    layer.close();
                }
            }
        }

        @Nullable
        Entity holder(FxMessage.Target target) {
            return target.isPlace() || playing.frozen() ? null : world.getEntity(target.entity());
        }
    }

    public static void register() {
        Fx.provide(FxClient::local);
        FxStress.register();
        BuiltInKinds.register();
        FxLayers.register(BurstPlan.class, BurstLayer::new);
        FxLayers.register(MarkPlan.class, MarkLayer::new);
        FxLayers.register(RubblePlan.class, RubbleLayer::new);
        FxLayers.register(RoundPlan.class, RoundLayer::new);
        FxLayers.register(RingPlan.class, RingLayer::new);
        FxLayers.register(FirePlan.class, FireLayer::new);
        FxLayers.register(FlamePlan.class, FlameSheetLayer::new);
        FxLayers.register(SparksPlan.class, SparksLayer::new);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new FxFiles());
        ClientPlayNetworking.registerGlobalReceiver(
                FxMessage.TYPE, (message, context) -> receive(message, context.client().level));
        // A local disconnect can arrive on Netty. VSync and textures belong to the render thread.
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(FxClient::clear));
        ClientTickEvents.END_CLIENT_TICK.register(FxClient::tick);
        WorldRenderEvents.START.register(context -> {
            FxStress.frame(context);
            FxBones.nextPicture();
            FlamePictures.nextPicture();
            FireLayer.nextPicture();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(FxClient::draw);
    }

    /** A cosmetic effect on this client only. Use on the client thread. */
    private static final class Local implements Fx.Local {
        private final Live live;

        private Local(Live live) {
            this.live = live;
        }

        @Override
        public void move(Vec3 at, float yaw) {
            live.first = new FxMessage.Target(live.first.entity(), at, yaw);
        }

        @Override
        public void stop() {
            live.playing.stop();
        }

        @Override
        public boolean playing() {
            return LIVE.get(live.number) == live && !live.playing.over();
        }
    }

    /**
     * Play at a world point with the ordinary detail budget. A one-shot with indefinite hold
     * releases after its entrance. Otherwise the caller must stop it when the attachment ends.
     */
    @Nullable
    private static Local local(
            Level level,
            ResourceLocation id,
            Vec3 at,
            float yaw,
            boolean once,
            float strength,
            @Nullable BlockState surface,
            Map<String, Float> values) {
        if (!(level instanceof ClientLevel world)) return null;
        if (!(strength > 0) || !Float.isFinite(strength)) return null;
        FxFile file = FxFiles.get(id);
        if (file == null) return null;
        int number = -1;
        while (LIVE.containsKey(number)) {
            if (number == -MOST) return null;
            number--;
        }
        var target = FxMessage.Target.spot(at, yaw, surface);
        var message =
                new FxMessage(
                        FxMessage.BEGIN, number, id, target, null, 0, strength, values, false);
        Live live = new Live(message, file, world);
        live.local = true;
        live.once = once;
        LIVE.put(number, live);
        return new Local(live);
    }

    static void addSample(ClientLevel world, FxFile file, StressScenes.Holder holder) {
        int number = -1 - LIVE.size();
        while (LIVE.containsKey(number)) number--;
        var target = new FxMessage.Target(-1, holder.origin().at(), 0);
        var message =
                new FxMessage(
                        FxMessage.BEGIN,
                        number,
                        ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "stress"),
                        target,
                        null,
                        0,
                        1,
                        Map.of(),
                        false);
        Live live = new Live(message, file, world);
        live.sample = holder;
        LIVE.put(number, live);
    }

    static void removeSamples() {
        LIVE.values()
                .removeIf(live -> {
                    if (live.sample == null) return false;
                    live.close();
                    return true;
                });
    }

    /** How many are playing. */
    public static int count() {
        return LIVE.size();
    }

    private static void clear() {
        FxStress.cancel();
        LIVE.values().forEach(Live::close);
        LIVE.clear();
        FxBones.clear();
    }

    private static void receive(FxMessage message, @Nullable ClientLevel world) {
        if (world == null) {
            return;
        }
        Live live = LIVE.get(message.number());
        switch (message.what()) {
            case FxMessage.BEGIN -> {
                // Told twice, as when coming near again: it goes on as it was.
                if (live != null && live.world == world) {
                    live.playing.change(message.strength(), message.values());
                    return;
                }
                FxFile file = FxFiles.get(message.effect());
                if (file != null) {
                    if (live != null) {
                        live.close();
                    }
                    LIVE.put(message.number(), new Live(message, file, world));
                }
            }
            case FxMessage.CHANGE -> {
                if (live != null) {
                    live.playing.change(message.strength(), message.values());
                }
            }
            default -> {
                if (live != null) {
                    if (message.softly()) {
                        live.playing.end();
                    } else {
                        live.playing.stop();
                    }
                }
            }
        }
    }

    /** The files were read again: what plays goes on with the new ones. */
    static void filesChanged() {
        FxStress.cancel();
        Iterator<Live> all = LIVE.values().iterator();
        while (all.hasNext()) {
            Live live = all.next();
            live.close();
            FxFile file = FxFiles.get(live.id);
            if (file == null) {
                all.remove();
            } else {
                live.playing = live.playing.reread(file);
                live.begin(file);
            }
        }
    }

    private static boolean soft() {
        return Minecraft.getInstance().options.hideLightningFlash().get();
    }

    private static void tick(Minecraft game) {
        FxStress.check(game);
        if (game.level == null) {
            if (!LIVE.isEmpty()) {
                clear();
            }
            return;
        }
        if (game.isPaused()) {
            return;
        }
        long cpu = FxStress.cpuTime();
        long began = System.nanoTime();
        ticks++;
        boolean soft = soft();
        Vec3 eye = game.gameRenderer.getMainCamera().getPosition();
        // Asked anew each tick, so that nothing is asked for an effect that is over.
        FxBones.forgetWanted();
        Iterator<Live> all = LIVE.values().iterator();
        while (all.hasNext()) {
            Live live = all.next();
            live.want();
            if (live.world != game.level) {
                live.playing.stop();
            } else {
                hold(live);
            }
            if (!live.playing.over() && (live.seen || live.first.isPlace())) {
                live.playing.tick(soft);
                var life = live.playing.file().life();
                if (live.once && life.hold() < 0 && live.playing.age(1) >= life.start() + 1)
                    live.playing.end();
                Frame place = frame(live, Attach.PLAIN, 1);
                live.day = day(live.world, place.at());
                FxDraw d = context(live, eye, 1);
                d.level = live.level;
                for (int i = 0; i < live.layers.length; i++) {
                    if (live.layers[i] != null && !live.broken[i]) {
                        FxFile.Layer layer = live.playing.file().layers().get(i);
                        late(live, layer.at());
                        d.at = frame(live, layer.at(), 1);
                        d.to = layer.far() == null ? null : frame(live, layer.far(), 1);
                        try {
                            d.ground = layer.at().ground();
                            if (drop(d, layer, live.layers[i])) live.layers[i].tick(d);
                        } catch (RuntimeException failed) {
                            broke(live, i, failed);
                        }
                    }
                }
            }
            if (live.playing.over()) {
                live.close();
                all.remove();
            }
        }
        FxStress.spent(cpu);
        FxStats.tickNanos += System.nanoTime() - began;
        FxStats.ticks++;
    }

    /** Looks whether what it hangs on is still there. */
    private static void hold(Live live) {
        if (live.playing.frozen()) {
            return;
        }
        for (FxMessage.Target target : new FxMessage.Target[] {live.first, live.second}) {
            if (target == null || target.isPlace()) {
                continue;
            }
            Entity holder = live.world.getEntity(target.entity());
            if (holder == null) {
                if (live.seen) {
                    live.playing.holderGone(live.dying);
                } else {
                    live.playing.waitForHolder();
                }
                return;
            }
            if (target == live.first) {
                live.dying = holder instanceof LivingEntity living && living.isDeadOrDying();
            }
        }
        live.seen = true;
    }

    private static void broke(Live live, int layer, RuntimeException failed) {
        if (live.sample != null) FxStress.failed();
        live.broken[layer] = true;
        SlopCore.LOGGER.error("Effect {}: layer {} failed and is left out", live.id, layer, failed);
    }

    /** By day added light soon goes white. */
    private static float day(ClientLevel world, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        int sky = world.getBrightness(LightLayer.SKY, pos) - world.getSkyDarken();
        int light = Math.max(sky, world.getBrightness(LightLayer.BLOCK, pos));
        return Mth.clamp((light - 4) / 11F, 0, 1);
    }

    /** The turning that follows late moves one tick on. */
    private static void late(Live live, Attach attach) {
        for (Attach a = attach; a != null; a = a.otherwise()) {
            if (a.late() > 0) {
                Frame now = exact(live, a, 1);
                if (now != null) {
                    Quaternionf[] own =
                            live.late.computeIfAbsent(
                                    a,
                                    k ->
                                            new Quaternionf[] {
                                                new Quaternionf(now.turn()),
                                                new Quaternionf(now.turn())
                                            });
                    own[1].set(own[0]);
                    own[0].slerp(now.turn(), Math.min(1, 1.6F / a.late()));
                    return;
                }
            }
        }
    }

    /** Where an attachment is, or null if its bone can't be found. Without what is late. */
    @Nullable
    private static Frame exact(Live live, Attach attach, float partialTick) {
        FxMessage.Target target = attach.second() && live.second != null ? live.second : live.first;
        Entity holder = live.holder(target);
        if (holder == null) {
            if (!target.isPlace()) {
                return null;
            }
            if (live.sample != null)
                return live.sample
                        .pose(ticks + partialTick)
                        .moved(attach.offset(), attach.turn(), 1);
            return Frame.of(target.place(), target.yaw()).moved(attach.offset(), attach.turn(), 1);
        }
        float scale = holder instanceof LivingEntity living ? living.getScale() : 1;
        if (!attach.bone().isEmpty()) {
            Frame bone = FxBones.get(holder, attach.bone(), partialTick);
            return bone == null ? null : bone.moved(attach.offset(), attach.turn(), scale);
        }
        Vec3 at = holder.getPosition(partialTick);
        float yaw =
                holder instanceof LivingEntity living
                        ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                        : holder.getViewYRot(partialTick);
        at =
                switch (attach.part()) {
                    case FEET -> at;
                    case MIDDLE -> at.add(0, holder.getBbHeight() / 2, 0);
                    case EYES -> at.add(0, holder.getEyeHeight(), 0);
                };
        return Frame.of(at, yaw).moved(attach.offset(), attach.turn(), scale);
    }

    private static Frame frame(Live live, Attach attach, float partialTick) {
        for (Attach a = attach; a != null; a = a.otherwise()) {
            Frame frame = exact(live, a, partialTick);
            if (frame != null) {
                Quaternionf[] own = live.late.get(a);
                if (own != null) {
                    // The offset was turned exactly; only what hangs there turns late.
                    frame =
                            new Frame(
                                    frame.at(), new Quaternionf(own[1]).slerp(own[0], partialTick));
                }
                live.last.put(attach, frame);
                return frame;
            }
        }
        Frame last = live.last.get(attach);
        if (last != null) {
            return last;
        }
        // No bone and nothing else: the holder's feet.
        Frame feet = attach == Attach.PLAIN ? null : exact(live, Attach.PLAIN, partialTick);
        return feet != null ? feet : Frame.of(live.first.place(), live.first.yaw());
    }

    private static FxDraw context(Live live, Vec3 eye, float partialTick) {
        FxDraw d = new FxDraw();
        d.world = live.world;
        d.number = live.number;
        d.surface = live.first.surface();
        d.eye = eye;
        d.partialTick = partialTick;
        d.time = ticks + partialTick;
        Entity holder = live.holder(live.first);
        Inputs rest =
                name ->
                        switch (name) {
                            case "time" -> d.time;
                            case "distance" -> (float) live.distance;
                            case "day" -> live.day;
                            case "health" ->
                                    holder instanceof LivingEntity living
                                            ? living.getHealth()
                                                    / Math.max(1, living.getMaxHealth())
                                            : 1;
                            case "speed" ->
                                    holder == null
                                            ? 0
                                            : (float)
                                                    Math.hypot(
                                                            holder.getX() - holder.xo,
                                                            holder.getZ() - holder.zo);
                            case "hurt" ->
                                    holder instanceof LivingEntity living && living.hurtDuration > 0
                                            ? living.hurtTime / (float) living.hurtDuration
                                            : 0;
                            default -> 0;
                        };
        d.in = live.playing.inputs(partialTick, rest);
        d.alpha = live.playing.level(partialTick);
        d.added = soft() ? 0.5F : 1;
        return d;
    }

    private static boolean drop(FxDraw d, FxFile.Layer layer, FxLayer renderer) {
        if (d.ground && !renderer.projectsGround()) {
            d.at = Ground.drop(d.world, d.at);
            if (d.at == null) return false;
        }
        if (layer.far() != null && layer.far().ground()) {
            d.to = Ground.drop(d.world, d.to);
            if (d.to == null) return false;
        }
        return true;
    }

    private static void draw(WorldRenderContext context) {
        if (LIVE.isEmpty() || context.consumers() == null) {
            return;
        }
        long cpu = FxStress.cpuTime();
        long began = System.nanoTime();
        Minecraft game = Minecraft.getInstance();
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false);
        Vec3 eye = context.camera().getPosition();
        List<Live> shown = new ArrayList<>();
        for (Live live : LIVE.values()) {
            if (live.playing.over()
                    || live.world != context.world()
                    || !live.seen && !live.first.isPlace()) {
                continue;
            }
            live.distance = frame(live, Attach.PLAIN, partialTick).at().distanceTo(eye);
            FxFile file = live.playing.file();
            if (live.distance <= file.range() * (!live.local && file.warning() ? 2 : 1)) {
                shown.add(live);
            }
        }
        shown.sort((a, b) -> Double.compare(a.distance, b.distance));
        ParticleStatus amount = FxStress.detail(game.options.particles().get());
        int plainer =
                (amount == ParticleStatus.DECREASED ? 1 : amount == ParticleStatus.MINIMAL ? 2 : 0)
                        + (SceneSkies.shaderPack() ? 1 : 0);
        int vertices = 0;
        int craters = 0;
        for (int i = 0; i < Math.min(MOST, shown.size()); i++) {
            Live live = shown.get(i);
            if (live.rubble && !live.playing.file().warning()) craters++;
        }
        // Layer by layer, the farthest first, so that the nearer paints over it: a halo before her
        // flames seen from the front, behind them seen from behind.
        List<Piece> pieces = new ArrayList<>();
        for (int n = shown.size() - 1; n >= 0; n--) {
            Live live = shown.get(n);
            FxFile file = live.playing.file();
            if (n >= MOST && (live.local || !file.warning())) {
                continue;
            }
            int byDistance =
                    live.distance > file.detail()[1] ? 2 : live.distance > file.detail()[0] ? 1 : 0;
            int byCount = n < FULL ? 0 : n < LESS ? 1 : 2;
            // Only the nearest crater needs all the bevels and split branches.
            if (live.rubble && !file.warning()) byCount = --craters == 0 ? 0 : craters < 3 ? 1 : 2;
            live.level = Math.min(FxFile.PLAIN, Math.max(byDistance, byCount) + plainer);
            FxDraw d = context(live, eye, partialTick);
            d.buffers = context.consumers();
            d.width = 1 / context.projectionMatrix().m00();
            d.height = 1 / context.projectionMatrix().m11();
            d.level = live.level;
            for (int i = 0; i < live.layers.length; i++) {
                FxFile.Layer layer = file.layers().get(i);
                if (live.layers[i] == null || live.broken[i] || layer.until() < live.level) {
                    continue;
                }
                Frame at = frame(live, layer.at(), partialTick);
                Frame far = layer.far() == null ? null : frame(live, layer.far(), partialTick);
                pieces.add(new Piece(live, i, d, at, far, at.at().distanceToSqr(eye)));
            }
        }
        List<Piece> marks = new ArrayList<>();
        for (Piece piece : pieces) {
            if (piece.live.layers[piece.layer] instanceof GroundMark mark
                    && (mark instanceof RubbleLayer || !piece.live.playing.file().warning())
                    && mark.active(piece.d)) marks.add(piece);
        }
        int limit = 48 >> Math.min(2, plainer);
        marks.sort((a, b) -> {
            int age = Float.compare(a.d.in.get("age"), b.d.in.get("age"));
            return age != 0 ? age : Double.compare(a.distance, b.distance);
        });
        // Prefer near impacts within the same tick. Expired slabs never pop back in.
        int remaining = 96 >> Math.min(2, plainer);
        for (Piece piece : marks) {
            if (piece.live.layers[piece.layer] instanceof RubbleLayer rubble)
                remaining = rubble.reserve(piece.d, remaining);
        }
        if (marks.size() >= limit) {
            // At capacity the oldest starts closing, leaving room for the next impact.
            for (int i = limit - 1; i < marks.size(); i++) {
                Piece old = marks.get(i);
                GroundMark mark = (GroundMark) old.live.layers[old.layer];
                mark.retire(old.d, i >= limit);
            }
        }
        // Same place keeps file order. Warnings go over ordinary effects.
        pieces.sort((a, b) -> {
            int warning =
                    Boolean.compare(
                            a.live.playing.file().warning(), b.live.playing.file().warning());
            if (warning != 0) return warning;
            // Keep repeated ground layers together to avoid flushing the atlas per impact.
            if (!a.live.playing.file().warning()) {
                int group = Boolean.compare(a.live.rubble, b.live.rubble);
                if (group != 0) return group;
                if (a.live.rubble && a.layer != b.layer) return Integer.compare(a.layer, b.layer);
            }
            return Double.compare(b.distance, a.distance);
        });
        for (Piece piece : pieces) {
            FxDraw d = piece.d;
            d.at = piece.at;
            d.to = piece.far;
            d.layer = piece.layer;
            int before = d.vertices;
            try {
                FxFile.Layer layer = piece.live.playing.file().layers().get(piece.layer);
                d.ground = layer.at().ground();
                FxLayer renderer = piece.live.layers[piece.layer];
                if (drop(d, layer, renderer)) renderer.draw(d);
            } catch (RuntimeException failed) {
                broke(piece.live, piece.layer, failed);
            }
            vertices += d.vertices - before;
        }
        FxStress.spent(cpu);
        FxStats.drawNanos += System.nanoTime() - began;
        FxStats.vertices += vertices;
        FxStats.pictures++;
        FxStats.drawn += shown.size();
        FxStats.most = Math.max(FxStats.most, shown.size());
    }
}
