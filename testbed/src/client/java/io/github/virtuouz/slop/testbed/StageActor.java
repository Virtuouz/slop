package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.MoveCues;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class StageActor {
    private final Scene.Actor script;
    private final LivingEntity body;
    private final List<Stroke> strokes = new ArrayList<>();
    private final long origin;
    private int next;
    private final List<Integer> starts = new ArrayList<>();

    LivingEntity body() {
        return body;
    }

    void record(StageAudit audit, int frame, double time, int saved) {
        Run requested = next == 0 ? null : strokes.get(next - 1).run;
        if (requested != null && requested.end() < origin + Math.floor(time)) requested = null;
        audit.record(body, script, frame, time, saved, mark(time), requested, starts);
    }

    private record Stroke(Run run, boolean planted, float yaw) {}

    StageActor(ClientLevel level, Scene.Actor script, long seed, int id, long origin) {
        this.script = script;
        this.origin = origin;
        UUID uuid =
                UUID.nameUUIDFromBytes(
                        (seed + ":" + script.name()).getBytes(StandardCharsets.UTF_8));
        if (script.type().equals("player")) {
            body =
                    new RemotePlayer(level, new GameProfile(uuid, script.name())) {
                        @Override
                        public PlayerSkin getSkin() {
                            if (script.skin() == null) return super.getSkin();
                            return new PlayerSkin(
                                    ResourceLocation.parse(script.skin()),
                                    null,
                                    null,
                                    null,
                                    script.slim() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE,
                                    true);
                        }
                    };
        } else {
            EntityType<?> type =
                    BuiltInRegistries.ENTITY_TYPE
                            .getOptional(ResourceLocation.parse(script.type()))
                            .orElseThrow();
            if (!(type.create(level) instanceof Mob mob))
                throw new IllegalArgumentException(script.type());
            mob.setNoAi(true);
            mob.setUUID(uuid);
            body = mob;
        }
        body.setId(id);
        body.getRandom().setSeed(seed ^ uuid.getLeastSignificantBits());
        body.setNoGravity(true);
        body.noPhysics = true;
        body.setSilent(true);
        if (script.gear() != null)
            script.gear()
                    .forEach((slot, item) -> {
                        try {
                            var result =
                                    new ItemParser(level.registryAccess())
                                            .parse(new StringReader(item));
                            body.setItemSlot(
                                    EquipmentSlot.byName(slot),
                                    new ItemStack(result.item(), 1, result.components()));
                        } catch (CommandSyntaxException e) {
                            throw new IllegalArgumentException(item, e);
                        }
                    });
        for (Scene.Action a : script.actions()) {
            if (!a.op().equals("move") && !a.op().equals("hold")) continue;
            var move = ResourceLocation.parse(a.move());
            var plan =
                    MoveData.plan(level.registryAccess(), move)
                            .orElseThrow(() -> new IllegalArgumentException(a.move()));
            var ask = new Ask(move, 1.6, 1, 1, false, Set.of(), Steering.NONE);
            Run run =
                    new Run(
                            strokes.size() + 1,
                            plan,
                            ask,
                            a.node(),
                            -1,
                            StepWay.NONE,
                            origin + a.t(),
                            0,
                            0,
                            a.timing(plan.node(a.node()).ticks()),
                            null,
                            false,
                            1,
                            false);
            strokes.add(new Stroke(run, a.planted(), yaw(a.t())));
        }
        place(0);
        body.setOldPosAndRot();
        body.yBodyRotO = body.yHeadRotO = body.getYRot();
        level.addEntity(body);
    }

    private float yaw(double t) {
        double angle = script.yaw();
        for (var a : script.actions())
            if (a.op().equals("turn")) angle += a.degrees() * a.progress(t);
        return (float) angle;
    }

    private Vec3 mark(double tick) {
        Vec3 feet = Scene.point(script.at());
        for (var a : script.actions()) {
            if (a.t() > tick) break;
            feet = feet.add(a.travel(tick));
        }
        for (int i = 0; i < strokes.size(); i++) {
            Stroke stroke = strokes.get(i);
            Run run = stroke.run;
            if (run.start() > origin + tick) break;
            if (stroke.planted) continue;
            double until = Math.min(origin + tick, run.end());
            if (i + 1 < strokes.size()) until = Math.min(until, strokes.get(i + 1).run.start());
            feet =
                    feet.add(
                            run.stepped(until)
                                    .subtract(run.stepped(run.start()))
                                    .yRot((float) -Math.toRadians(stroke.yaw)));
        }
        return feet;
    }

    private void place(int tick) {
        body.setPos(mark(tick));
        body.setDeltaMovement(Vec3.ZERO);
        body.setOnGround(true);
        body.setYRot(yaw(tick));
        body.yBodyRot = body.yHeadRot = body.getYRot();
        body.setXRot(0);
    }

    // Hurt tint has no partial tick interpolation. Sample it at the frame, not the next foot mark.
    void flash(double time) {
        body.hurtTime = 0;
        for (var a : script.actions()) {
            if (a.t() > time) break;
            if (!a.op().equals("hit") && !a.op().equals("stagger")) continue;
            double duration = a.duration() == 0 ? 5 : a.duration();
            if (time < a.t() + duration) body.hurtTime = 1;
        }
    }

    // Just before ClientRuns advances. Its trail history and the pose see the same feet.
    void tick(int tick) {
        place(tick);
        double distance = Math.hypot(body.getX() - body.xo, body.getZ() - body.zo);
        body.walkAnimation.update((float) Math.min(1, distance * 4), 0.5f);
        while (next < strokes.size() && strokes.get(next).run.start() <= origin + tick) {
            Run run = strokes.get(next++).run;
            if (Stage.audit() != null) starts.add(next);
            ClientRuns.set(body.getId(), run, Travel.stand(body));
            if (body instanceof RemotePlayer player) {
                var actor = new TraceEvent.Actor(body.getUUID(), 1);
                var visit = new TraceEvent.Visit(actor, 1, next, next);
                MoveCues.show(
                        player, ClientRuns.of(body.getId()), new MoveHeader(visit, 0, "v1", 0, 0));
            }
        }
        if (next > 0
                && strokes.get(next - 1).run.end() < origin + tick - 1
                && ClientRuns.of(body.getId()) != null) ClientRuns.end(body.getId());
    }

    void remove() {
        ClientRuns.end(body.getId());
        body.discard();
    }
}
