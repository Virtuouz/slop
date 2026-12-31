package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Writes down beside a {@link Film} where the player's joints and weapons really were in every
 * frame, and when the server hurt somebody. It reads what is drawn, after all posing, so it doesn't
 * matter what made the pose: keys, a whole clip or the worked-out swings. {@code
 * testbed/film/combat_measure.py} reads it.
 *
 * <p>A line for each frame: {@code t} in ticks since the film began, {@code at} where the player
 * stands, {@code look} which way they look in degrees, {@code body} with places in the world,
 * {@code own} with those of one's own view (x to the right, y up and z back from the eyes), and the
 * {@code targets}. All in blocks.
 */
public final class Trace {
    private static final Queue<JsonObject> HURT = new ConcurrentLinkedQueue<>();
    private static final List<String> LINES = new ArrayList<>();
    @Nullable private static File file;
    @Nullable private static CombatTrace events;
    private static JsonObject body = new JsonObject();
    private static JsonObject own = new JsonObject();
    private static volatile double now = -1;
    private static final Queue<String> TICKS = new ConcurrentLinkedQueue<>();
    private static int serverStart;

    static void tick(String side, int tick, LivingEntity player) {
        JsonObject line = new JsonObject();
        line.addProperty("side", side);
        line.addProperty("tick", tick);
        line.add("at", array(player.position()));
        line.addProperty("look", round(player.getYRot()));
        line.addProperty("player", player.getId());
        if (player.level().isClientSide()) {
            var seen = ClientRuns.of(player.getId());
            if (seen != null) {
                spans(line, seen.run(), ClientRuns.now());
                line.addProperty("node", seen.run().node());
                line.addProperty("age", ClientRuns.now() - seen.run().start());
            }
        } else {
            if (player instanceof ServerPlayer serverPlayer) {
                // Keep full precision for comparing travel. A legacy swing advances its clock
                // even on a miss, when there is no damage event to mark it.
                var position = new JsonArray();
                position.add(player.getX());
                position.add(player.getY());
                position.add(player.getZ());
                line.add("exact", position);
                double free = Swings.freeAt(serverPlayer) - serverStart;
                if (free >= 0) line.addProperty("freeAt", free);
                if (free > 0) line.addProperty("swingFreeAt", round(free));
            }
            Engine.of(player)
                    .ifPresent(run -> {
                        spans(line, run, player.getServer().getTickCount());
                        line.addProperty("node", run.node());
                        line.addProperty("age", player.getServer().getTickCount() - run.start());
                    });
        }

        TICKS.add(line.toString());
    }

    // Keep intended beats separate from measured contacts in events.jsonl.
    private static void spans(JsonObject line, Run run, double now) {
        var spans = new JsonArray();
        for (var blow : run.part().blows()) {
            if (blow.contact().isEmpty() || run.time(blow.at().end()) <= run.start()) continue;
            var span = new JsonObject();
            span.addProperty("id", blow.id());
            span.addProperty("from", run.time(blow.at().first()) - run.start());
            span.addProperty("until", run.time(blow.at().end()) - run.start());
            span.addProperty("mark", run.time(blow.contact().get()) - run.start());
            span.addProperty(
                    "live", now >= run.time(blow.at().first()) && now < run.time(blow.at().end()));
            span.addProperty("damage", blow.damage());
            blow.sound().ifPresent(sound -> span.addProperty("sound", sound.toString()));
            blow.cue().ifPresent(cue -> span.addProperty("cue", cue.toString()));
            spans.add(span);
        }
        if (!spans.isEmpty()) line.add("spans", spans);
    }

    private Trace() {}

    private static String schedule;
    private static JsonObject recording;
    private static boolean firstFrame;

    static void register(String script) {
        schedule = script;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (now >= 0) {
                for (var player : server.getPlayerList().getPlayers()) {
                    tick("server", server.getTickCount() - serverStart, player);
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, asked, taken, blocked) -> {
            if (now >= 0 && entity instanceof Mob) {
                JsonObject hurt = new JsonObject();
                hurt.addProperty("hurt", entity.getId());
                hurt.addProperty("t", round(now));
                hurt.addProperty("serverTick", entity.getServer().getTickCount() - serverStart);
                if (source.getEntity() instanceof LivingEntity attacker) {
                    Engine.of(attacker)
                            .ifPresent(run -> {
                                hurt.addProperty("node", run.node());
                                hurt.addProperty(
                                        "age", entity.getServer().getTickCount() - run.start());
                            });
                }
                hurt.addProperty("damage", taken);
                HURT.add(hurt);
            }
        });
    }

    static void start(File to, String name, String camera, int samples) {
        var game = Minecraft.getInstance();
        var player = game.player;
        recording =
                Recording.start("render", camera, game.level.tickRateManager().tickrate(), samples);
        recording.addProperty("take", name);
        recording.addProperty("network", "integrated");
        recording.addProperty("inputs", schedule);
        recording.addProperty(
                "packs", game.getResourcePackRepository().getSelectedIds().toString());
        recording.addProperty(
                "main",
                BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString());
        recording.addProperty(
                "off", BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem()).toString());
        var pair = DualWielding.of(player);
        var found =
                pair.map(DualWielding.Pair::weapon)
                        .or(() -> Movesets.of(player.registryAccess(), player.getMainHandItem()));
        recording.addProperty("profile", found.map(f -> f.id().toString()).orElse("none"));
        recording.addProperty(
                "route",
                Weapon.of(player)
                        .map(w -> w.moves().toString())
                        .orElse(found.isPresent() ? "legacy" : "none"));
        var attributes = new JsonObject();
        attributes.addProperty(
                "speed",
                pair.map(DualWielding.Pair::speed)
                        .orElseGet(() -> player.getAttributeValue(Attributes.ATTACK_SPEED)));
        attributes.addProperty(
                "reach", player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
        attributes.addProperty("damage", player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        recording.add("attributes", attributes);
        if (events != null) events.close();
        events = new CombatTrace(65536);
        file = to;
        LINES.clear();
        HURT.clear();
        TICKS.clear();
        firstFrame = true;
        serverStart = Minecraft.getInstance().getSingleplayerServer().getTickCount();
        now = 0;
        body = new JsonObject();
        own = new JsonObject();
    }

    static void stop() {
        now = -1;
        if (file != null) {
            try {
                if (events != null) {
                    events.close();
                    events.write(file.toPath().resolveSibling("events.jsonl"));
                    events = null;
                }
                Files.writeString(
                        file.toPath().resolveSibling("recording.json"), recording.toString());
                var ticks = new ArrayList<>(TICKS);
                if (!ticks.isEmpty()) {
                    var first =
                            com.google.gson.JsonParser.parseString(ticks.getFirst())
                                    .getAsJsonObject();
                    first.add("recording", recording);
                    ticks.set(0, first.toString());
                }
                Files.write(file.toPath().resolveSibling("ticks.jsonl"), ticks);
                Files.write(
                        file.toPath(),
                        LINES,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            file = null;
        }
    }

    private static boolean isMe(LivingEntity entity) {
        return file != null && entity == Minecraft.getInstance().player;
    }

    /** The player's model as it is about to be drawn. */
    public static void body(LivingEntity entity, Object drawn, PoseStack poseStack) {
        if (!isMe(entity) || !(drawn instanceof PlayerModel<?> model)) {
            return;
        }
        Matrix4f pose = poseStack.last().pose();
        point("crown", pose, model.head, 0, -8, 0);
        point("neck", pose, model.body, 0, 0, 0);
        limb("right", pose, model.rightArm, -1, model.rightLeg);
        limb("left", pose, model.leftArm, 1, model.leftLeg);
    }

    private static void limb(String side, Matrix4f pose, ModelPart arm, int out, ModelPart leg) {
        point(side + "_shoulder", pose, arm, 0, 0, 0);
        point(side + "_elbow", pose, arm, out, 4, 0);
        point(side + "_fist", pose, arm, out, 9, 0);
        point(side + "_hip", pose, leg, 0, 0, 0);
        point(side + "_knee", pose, leg, 0, 6, 0);
        // The corners of the sole: a foot may stand on any of them.
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? -2 : 2;
            point(side + "_sole" + i, pose, leg, x, 12, i < 2 ? -2 : 2);
        }
    }

    private static void point(
            String name, Matrix4f pose, ModelPart part, float x, float y, float z) {
        PoseStack stack = new PoseStack();
        stack.mulPose(pose);
        part.translateAndRotate(stack);
        Vector3f at = Bending.of(part).move(new Vector3f(x, y, z)).div(16);
        body.add(name, world(stack.last().pose().transformPosition(at)));
    }

    /** The own view's hands are drawn turned as the camera is. This takes that back. */
    private static Vector3f seen(Vector3f at) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().rotation().transformInverse(at);
    }

    private static JsonArray world(Vector3f at) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return array(at.x + eye.x, at.y + eye.y, at.z + eye.z);
    }

    /** An item as it is about to be drawn in a hand. */
    public static void item(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poseStack) {
        if (!isMe(entity) || stack.isEmpty()) {
            return;
        }
        var model =
                Minecraft.getInstance()
                        .getItemRenderer()
                        .getModel(stack, entity.level(), entity, entity.getId());
        PoseStack at = new PoseStack();
        at.mulPose(poseStack.last().pose());
        model.getTransforms().getTransform(context).apply(left, at);
        // As the poses count it too: a picture's weapon runs from the lower left to the upper
        // right.
        Vector3f grip = new Vector3f(-0.28F, -0.28F, 0);
        Vector3f tip = new Vector3f(0.5F, 0.5F, 0);
        var outline = model instanceof BladeModel blade ? blade.outline() : null;
        if (outline != null && outline.isPresent()) {
            var shape = outline.get();
            float along = shape.length() / (float) Math.sqrt(2);
            grip.set(shape.gripX(), shape.gripY(), 0);
            tip.set(grip).add(along, along, 0);
        }
        at.last().pose().transformPosition(grip);
        at.last().pose().transformPosition(tip);
        String side = left ? "left" : "right";
        if (context.firstPerson()) {
            seen(grip);
            seen(tip);
            own.add(side + "_grip", array(grip.x, grip.y, grip.z));
            own.add(side + "_tip", array(tip.x, tip.y, tip.z));
        } else {
            body.add(side + "_grip", world(grip));
            body.add(side + "_tip", world(tip));
        }
    }

    /** An arm of one's own view. */
    public static void ownArm(OwnArm arm, HumanoidArm side, PoseStack poseStack) {
        if (file != null) {
            String name = side == HumanoidArm.LEFT ? "left" : "right";
            Matrix4f pose = poseStack.last().pose();
            Vector3f fist = seen(pose.transformPosition(new Vector3f(arm.fist())));
            Vector3f along = seen(pose.transformDirection(new Vector3f(arm.forearm())));
            own.add(name + "_fist", array(fist.x, fist.y, fist.z));
            own.add(name + "_forearm", array(along.x, along.y, along.z));
        }
    }

    /** All of a frame has been drawn. */
    static void frame(Minecraft game, double time, int pictures) {
        now = time;
        if (file == null || game.player == null || game.level == null) {
            return;
        }
        for (JsonObject hurt = HURT.poll(); hurt != null; hurt = HURT.poll()) {
            LINES.add(hurt.toString());
        }
        float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
        JsonObject line = new JsonObject();
        line.addProperty("t", round(time));
        if (firstFrame) {
            line.add("recording", recording);
            firstFrame = false;
        }
        line.addProperty("pictures", pictures);
        if (Film.clipTicks) {
            var seen = ClientRuns.of(game.player.getId());
            if (seen != null) {
                var run = seen.run();
                double nowAtFrame = ClientRuns.now() - 1 + partial;
                line.addProperty("node", run.node());
                line.addProperty("clipTick", round(run.part().from() + run.tick(nowAtFrame)));
            }
        }
        line.add("at", array(game.player.getPosition(partial)));
        line.addProperty("look", round(game.player.getViewYRot(partial)));
        if (body.size() > 0) {
            line.add("body", body);
        }
        if (own.size() > 0) {
            line.add("own", own);
        }
        JsonArray targets = new JsonArray();
        for (var entity : game.level.entitiesForRendering()) {
            if (entity instanceof Mob mob) {
                JsonObject target = new JsonObject();
                target.addProperty("id", mob.getId());
                target.add("at", array(mob.getPosition(partial)));
                target.addProperty("width", round(mob.getBbWidth()));
                target.addProperty("height", round(mob.getBbHeight()));
                target.addProperty("red", mob.hurtTime);
                targets.add(target);
            }
        }
        line.add("targets", targets);
        LINES.add(line.toString());
        body = new JsonObject();
        own = new JsonObject();
    }

    private static JsonArray array(Vec3 at) {
        return array(at.x, at.y, at.z);
    }

    private static JsonArray array(double... numbers) {
        JsonArray array = new JsonArray();
        for (double number : numbers) {
            array.add(round(number));
        }
        return array;
    }

    private static double round(double number) {
        return Math.round(number * 1E5) / 1E5;
    }
}
