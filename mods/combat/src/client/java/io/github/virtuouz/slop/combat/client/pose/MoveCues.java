package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.effect.HeadCues;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.SupportBake;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Support.Cue;
import io.github.virtuouz.slop.combat.impl.move.Support.Trigger;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.core.api.fx.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One set of cosmetic cues per confirmed visit. Corrections do not replay a cue. */
public final class MoveCues {
    private static final Map<Integer, MoveCues> ACTIVE = new HashMap<>();

    private final Player player;
    private final Seen seen;
    private final Visit visit;
    private final Clip clip;
    private final Support.Art art;
    private final Fx.Local[] attached;
    private long fired;
    @Nullable private final HammerEffects hammer;
    @Nullable private final ScytheEffects scythe;

    private MoveCues(Player player, Seen seen, Visit visit, Clip clip, Support.Art art) {
        this.player = player;
        this.seen = seen;
        this.visit = visit;
        this.clip = clip;
        this.art = art;
        attached = new Fx.Local[art.cues().size()];
        Run run = seen.run();
        // A late observer may join a span, but must not see old flashes.
        double first = run.part().from() + run.tick(run.start());
        double recent = run.part().from() + run.tick(ClientRuns.now() - 1);
        scythe =
                HeadCues.scythe(run) ? new ScytheEffects(player, seen, ClientRuns.now() - 1) : null;
        hammer =
                HeadCues.active(run) ? new HammerEffects(player, seen, ClientRuns.now() - 1) : null;
        for (int i = 0; i < attached.length; i++) {
            Cue cue = art.cues().get(i);
            if (cue.tick() < first
                    || (cue.until().isEmpty()
                            && cue.tick() < recent
                            && cue.trigger() == Trigger.TIME)) fired |= 1L << i;
        }
    }

    static void register() {
        HeadCues.register();
        ClientRuns.onGround(MoveCues::ground);
        ClientRuns.onContact(MoveCues::contact);
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(ACTIVE::clear));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.isPaused() || ACTIVE.isEmpty()) return;
            ACTIVE.values()
                    .removeIf(cues -> {
                        if (client.level != cues.player.level()
                                || !cues.player.isAlive()
                                || ClientRuns.of(cues.player.getId()) != cues.seen) {
                            cues.stop();
                            return true;
                        }
                        cues.frame(0);
                        return false;
                    });
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            for (MoveCues cues : ACTIVE.values())
                if (cues.scythe != null) cues.scythe.draw(context);
        });
        WorldRenderEvents.START.register(context -> {
            if (ACTIVE.isEmpty()) return;
            float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
            for (MoveCues cues : ACTIVE.values()) cues.frame(partial);
        });
    }

    public static void show(Player player, Seen seen, MoveHeader header) {
        Visit visit = header.visit();
        int id = player.getId();
        MoveCues previous = ACTIVE.get(id);
        if (previous != null && previous.visit.equals(visit)) return;
        end(id);
        Run run = seen.run();
        var profile = run.plan().profile();
        // A snapshot with an entry offset can have a shortened plan without its profile.
        if (profile.rules().isEmpty() && !header.revision().equals("v1"))
            profile =
                    MoveData.plan(player.level().registryAccess(), seen.move())
                            .map(Plan::profile)
                            .orElse(profile);
        if (profile.rules().isEmpty()) return;
        Clip clip = Clips.get(run.part().clip());
        Support support = clip == null ? null : ThirdPerson.support(run, clip, profile);
        if (support != null
                && (!support.art().cues().isEmpty()
                        || HeadCues.active(run)
                        || HeadCues.scythe(run)))
            ACTIVE.put(id, new MoveCues(player, seen, visit, clip, support.art()));
    }

    public static void end(int id) {
        MoveCues old = ACTIVE.remove(id);
        if (old != null) old.stop();
    }

    private void stop() {
        for (var effect : attached) if (effect != null) effect.stop();
    }

    private static void contact(ContactMessage message) {
        var hit = message.contact();
        Seen seen = ClientRuns.of(hit.attacker());
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null || seen == null || seen.action() != hit.action()) return;
        Run run = seen.run();
        for (var blow : run.part().blows()) {
            if (!blow.id().equals(hit.blow())) continue;
            if (message.hurt()
                    && hit.side() == Graph.Side.MAIN
                    && world.getEntity(hit.attacker()) instanceof Player player)
                MovePoses.pin(
                        player, run, run.start() + hit.time(), -1, message.visit().orElse(null));
            if (message.hurt() && blow.sound().isPresent()) {
                Vec3 at = hit.place();
                world.playLocalSound(
                        at.x,
                        at.y,
                        at.z,
                        SoundEvent.createVariableRangeEvent(blow.sound().get()),
                        SoundSource.PLAYERS,
                        1,
                        1,
                        false);
            }
            if (blow.cue().isPresent())
                play(
                        world,
                        blow.cue().get(),
                        hit.place(),
                        seen,
                        true,
                        ClientSettings.get().sparks(),
                        null);
            MoveCues cues = ACTIVE.get(hit.attacker());
            if (message.hurt()
                    && cues != null
                    && message.visit().orElse(cues.visit).equals(cues.visit)) {
                if (cues.scythe != null)
                    cues.scythe.hit(run.start() + hit.time(), hit.place(), blow, hit.victim());
                if (cues.hammer != null)
                    cues.hammer.hit(run.start() + hit.time(), hit.place(), blow);
                cues.fire(Trigger.HIT, run.start() + hit.time(), null);
            }
            return;
        }
    }

    /** Flush the last tick only on ordinary completion. Cancellations skip future cues. */
    public static void finish(int entity) {
        MoveCues cues = ACTIVE.get(entity);
        if (cues != null) cues.fire(Trigger.TIME, cues.seen.run().end(), null);
    }

    private static void ground(GroundMessage message) {
        GroundContact hit = message.contact();
        if (hit.strength() <= 0 || (hit.blow().isEmpty() && hit.impact() < 2)) return;
        int id = hit.attacker();
        MoveCues cues = ACTIVE.get(id);
        if (cues != null && cues.visit.equals(message.visit())) {
            cues.fire(Trigger.GROUND, cues.seen.run().time(hit.phase()), hit);
        }
        Seen seen = ClientRuns.of(id);
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null
                || seen == null
                || hit.blow().isEmpty()
                || seen.action() != message.visit().action()) return;
        if (hit.side() == Graph.Side.MAIN && world.getEntity(id) instanceof Player player)
            MovePoses.pin(
                    player,
                    seen.run(),
                    seen.run().time(hit.phase()),
                    hit.impact(),
                    message.visit());
        if (hit.normal() == net.minecraft.core.Direction.UP
                && world.getEntity(id) instanceof Player wielder
                && (wielder == Minecraft.getInstance().player
                        || ClientSettings.get().otherEffects())) {
            var stack =
                    hit.side() == Graph.Side.MAIN
                            ? wielder.getMainHandItem()
                            : wielder.getOffhandItem();
            if (Movesets.of(world.registryAccess(), stack)
                    .filter(kind -> kind.id().getPath().equals("sword"))
                    .isPresent())
                play(
                        world,
                        ResourceLocation.parse("slop_combat:sword/cut"),
                        hit.place(),
                        seen,
                        true,
                        ClientSettings.get().sparks(),
                        hit);
        }
        for (var blow : seen.run().part().blows()) {
            if (blow.id().equals(hit.blow()) && blow.cue().isPresent()) {
                play(
                        world,
                        blow.cue().get(),
                        hit.place(),
                        seen,
                        true,
                        ClientSettings.get().sparks(),
                        hit);
                return;
            }
        }
    }

    @Nullable
    private static Fx.Local play(
            ClientLevel world,
            ResourceLocation file,
            Vec3 point,
            Seen seen,
            boolean once,
            double scale,
            @Nullable GroundContact ground) {
        if (scale <= 0) return null;
        float yaw = (float) seen.stand().yaw();
        if (ground == null)
            return Fx.play(world, file, point, yaw, once, (float) scale, null, Map.of());
        var normal = ground.normal();
        return Fx.play(
                world,
                file,
                point,
                yaw,
                once,
                (float) (scale * ground.strength()),
                ground.state(),
                Map.of(
                        "impact",
                        (float) ground.impact(),
                        "normal_x",
                        (float) normal.getStepX(),
                        "normal_y",
                        (float) normal.getStepY(),
                        "normal_z",
                        (float) normal.getStepZ()));
    }

    private void frame(float partial) {
        Run run = seen.run();
        double now = MovePoses.time(MovePoses.state(player), partial);
        if (now < run.start()) return;
        fire(Trigger.TIME, now, null);
        if (scythe != null) scythe.frame(now);
        if (hammer != null) hammer.frame(now, partial);
        double tick = run.part().from() + run.tick(now);
        for (int i = 0; i < attached.length; i++) {
            var effect = attached[i];
            if (effect == null) continue;
            Cue cue = art.cues().get(i);
            if (!effect.playing() || tick >= cue.until().orElseThrow() || now >= run.end()) {
                effect.stop();
                attached[i] = null;
            } else if (!cue.at().equals("ground")) {
                effect.move(point(cue, now), (float) seen.stand().yaw());
            }
        }
    }

    private void fire(Trigger event, double time, @Nullable GroundContact ground) {
        Run run = seen.run();
        double tick = ground == null ? run.part().from() + run.tick(time) : ground.clip();
        for (int i = 0; i < attached.length; i++) {
            Cue cue = art.cues().get(i);
            if ((fired & (1L << i)) != 0 || !cue.accepts(event, tick)) continue;
            fired |= 1L << i;
            double at = event == Trigger.TIME ? run.time(cue.tick() - run.part().from()) : time;
            boolean once = cue.until().isEmpty();
            double setting =
                    event == Trigger.TIME
                            ? ClientSettings.get().trail()
                            : ClientSettings.get().sparks();
            Vec3 origin =
                    ground != null && cue.at().equals("ground") ? ground.place() : point(cue, at);
            var effect =
                    play(
                            (ClientLevel) player.level(),
                            cue.file(),
                            origin,
                            seen,
                            once,
                            setting * cue.strength(),
                            ground);
            if (!once) attached[i] = effect;
        }
    }

    private Vec3 point(Cue cue, double time) {
        Run run = seen.run();
        var stand = seen.stand(time);
        if (stand == null) stand = seen.stand();
        if (cue.at().equals("feet")) return stand.feet();
        if (cue.at().equals("main") || cue.at().equals("off")) {
            Graph.Side hand = cue.at().equals("main") ? Graph.Side.MAIN : Graph.Side.OFF;
            double tick = run.part().from() + run.tick(time);
            var socket = art.sockets().get(hand);
            if (socket == null) {
                var p = SupportBake.fist(clip, hand, tick);
                if (run.ask().mirrored()) p.x = -p.x;
                if (run.dodge() != null)
                    run.rotation(time).transform(p.sub(0, .9, 0)).add(0, .9, 0);
                return stand.world(p, run.part().tilt(), run.plan().graph().shoulders());
            }
            var offset = socket.offset().at(tick).place();
            return run.world(socket.track(), new Vec3(offset.x, offset.y, offset.z), stand, time);
        }
        boolean grip = cue.at().equals("grip");
        var section = art.solid().get(grip || cue.at().equals("tip") ? "blade" : cue.at());
        var side = section.track().equals("off") ? Graph.Side.OFF : Graph.Side.MAIN;
        Vec3 fixed =
                grip
                        ? Vec3.ZERO
                        : vector(section.start())
                                .lerp(vector(section.end()), cue.point())
                                .scale(run.ask().length(side));
        return run.world(section.track(), fixed, stand, time);
    }

    private static Vec3 vector(List<Double> p) {
        return new Vec3(p.get(0), p.get(1), p.get(2));
    }
}
