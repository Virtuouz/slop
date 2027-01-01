package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.client.pose.MoveCues;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Onlooker;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

/**
 * What everybody nearby does, as this player's game knows it. {@link MoveReceiver} fills it from
 * confirmed visits for the owner and everyone else; poses, trails and the camera only read. Only on
 * the game's main thread.
 */
public final class ClientRuns {
    private static final Map<Integer, Seen> RUNS = new HashMap<>();
    private static final List<Consumer<ContactMessage>> LISTENERS = new ArrayList<>();
    // Of those, the creatures. Their bodies go by the file here too.
    private static final Map<Integer, Onlooker> WATCHED = new HashMap<>();
    // How far the shown facing of a body still is from the server's.
    private static final Map<Integer, Vec2> FACING = new HashMap<>();

    /** So long after its end a run is dropped if no word of that ever comes. */
    private static final int FORGOTTEN = 60;

    private static long ticks;

    private ClientRuns() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!client.isPaused()) {
                ticks++;
                OwnMove.tick(client.player, ticks);
                RUNS.entrySet()
                        .removeIf(entry -> !go(client.level, entry.getKey(), entry.getValue()));
                FACING.keySet().retainAll(RUNS.keySet());
                WATCHED.keySet().retainAll(RUNS.keySet());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(() -> {
                    RUNS.clear();
                    FACING.clear();
                    WATCHED.clear();
                    OwnMove.forget();
                }));
        MoveReceiver.register();
        MoveView.provide(entity ->
                entity instanceof LivingEntity
                        ? Optional.ofNullable(RUNS.get(entity.getId()))
                        : Optional.empty());
    }

    /** The same turning and the same leaps as on the server. False if the body is gone. */
    private static boolean go(@Nullable ClientLevel level, int entity, Seen seen) {
        if (level == null || !(level.getEntity(entity) instanceof LivingEntity body)) {
            return false;
        }
        Onlooker watched = WATCHED.get(entity);
        if (watched != null) {
            if (!watched.restore(
                            MoveReceiver.latest(body),
                            id -> MoveData.plan(body.level().registryAccess(), id))
                    || ticks > watched.run().end() + FORGOTTEN) {
                return false;
            }
            stand(body, watched);
            return true;
        }
        Stand last = seen.stand();
        Stand next;
        if (OwnMove.is(entity)) {
            next = OwnMove.prediction().stand();
        } else if (ticks > seen.run().end() + FORGOTTEN) {
            return false;
        } else {
            next = Onlooker.player(seen.run(), last, body, ticks);
            // A full snapshot already put the facing right.
            if (MoveReceiver.latest(body) == null) next = faced(entity, next);
        }
        if (Travel.leapt(body, last)) {
            seen.leapt(next, ticks);
        } else {
            seen.moved(next, ticks);
        }
        return true;
    }

    /** Puts a creature where its move has it, instead of where the game would glide it to. */
    private static void stand(LivingEntity body, Onlooker watched) {
        Stand stand = watched.tick(ticks, Travel.stand(body));
        boolean jumped = watched.jumped();
        if (!body.isPassenger()) {
            body.setPos(stand.feet());
        }
        body.yBodyRot = (float) watched.drawnYaw();
        if (jumped) {
            body.setOldPosAndRot();
            body.yBodyRotO = body.yBodyRot;
        }
    }

    /** What the server says of a creature. False if this game doesn't know the move. */
    static boolean watch(LivingEntity body, RunMessage message) {
        int entity = body.getId();
        var registries = body.level().registryAccess();
        Optional<Onlooker> watched =
                Onlooker.told(
                        WATCHED.get(entity),
                        message,
                        id -> MoveData.plan(registries, id),
                        body.position(),
                        ticks);
        watched.ifPresent(one -> {
            WATCHED.put(entity, one);
            RUNS.put(entity, one.seen());
        });
        return watched.isPresent();
    }

    /** The look of others comes late, so their facing slips. What the server said last mends it. */
    private static Stand faced(int entity, Stand stand) {
        Vec2 off = FACING.get(entity);
        if (off == null) {
            return stand;
        }
        FACING.put(entity, off.scale(0.75F));
        return new Stand(stand.feet(), stand.yaw() + off.x * 0.25, stand.pitch() + off.y * 0.25);
    }

    /** Last server interval, independent of the local pose and clock. */
    public static SnapshotMessage.Protection protection(LivingEntity body) {
        var state = MoveReceiver.latest(body);
        return state == null ? SnapshotMessage.Protection.NONE : state.protection();
    }

    /** The clock that the runs here count by: the tick that ended last. */
    public static long now() {
        return ticks;
    }

    /** What an entity does, with a short past for trails. {@link Seen#now} is what is drawn. */
    @Nullable
    public static Seen of(int entity) {
        return RUNS.get(entity);
    }

    /**
     * What an entity does now, as the server says.
     *
     * @param stand where it stands and which way its blows go
     */
    public static void set(int entity, Run run, Stand stand) {
        Seen seen = RUNS.get(entity);
        if (seen == null) {
            RUNS.put(entity, new Seen(run, stand, ticks));
        } else {
            seen.follow(run);
            if (run.lock() == null && !OwnMove.is(entity)) {
                Stand here = seen.stand();
                FACING.put(
                        entity,
                        new Vec2(
                                (float) Mth.wrapDegrees(stand.yaw() - here.yaw()),
                                (float) (stand.pitch() - here.pitch())));
            }
        }
    }

    /** It does nothing any more. */
    public static void end(int entity) {
        MoveCues.end(entity);
        RUNS.remove(entity);
        FACING.remove(entity);
        WATCHED.remove(entity);
    }

    private static final List<Consumer<GroundMessage>> GROUND = new ArrayList<>();

    @Nullable
    public static Visit visit(LivingEntity body) {
        var latest = MoveReceiver.latest(body);
        return latest == null ? null : latest.header().visit();
    }

    public static void onGround(Consumer<GroundMessage> listener) {
        GROUND.add(listener);
    }

    static void ground(GroundMessage message) {
        GROUND.forEach(listener -> listener.accept(message));
    }

    /** Hears of every contact that the server confirms. */
    public static void onContact(Consumer<ContactMessage> listener) {
        LISTENERS.add(listener);
    }

    public static void met(ContactMessage message) {
        LISTENERS.forEach(listener -> listener.accept(message));
    }
}
