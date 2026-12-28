package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Borrowed Face. While disguised it does what one player did a moment ago, mirrored. A block or
 * a roll is beyond it: it tries, and the skin slips.
 */
final class BorrowedFace extends Encounter {
    record Options(String look, int health, int damage, int delay, int patience) {}

    /** One tick of the player, as seen from where the figure stands. */
    private record Moment(
            Vec3 way,
            float pitch,
            boolean sneaks,
            boolean jumped,
            boolean swings,
            boolean defends) {}

    private static final Component NAME = Component.literal("the Borrowed Face");
    private static final double NEAREST = 11;
    private static final double CAUGHT = 4;
    private static final double FARTHEST = 72;
    private static final int SLIP = 46;
    private static final int WIND_UP = 17;
    private static final int LUNGE = 9;
    private static final int UNREACHED = 300;

    /** Any nearer and it would fill the whole view. */
    private static final double ROOM = 3;

    private static final double GRASP = 2.6;

    private final Options options;
    private final Deque<Moment> moments = new ArrayDeque<>();
    private final Set<UUID> fought = new HashSet<>();
    private ServerPlayer guest;
    private Figure figure;
    private Vec3 last;
    private boolean lastGround;
    private int tries;
    private int turned;
    private int greeted;
    private int alone;
    private int pause;
    private int dead;
    private Vec3 rush = Vec3.ZERO;

    private BorrowedFace(Options options) {
        this.options = options;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var f = new Fields(json, "look", "health", "damage", "delay_ticks", "patience_ticks");
        var options =
                new Options(
                        json.has("look") ? f.text("look") : "borrowed_face",
                        f.number("health", 1, 1000, 45),
                        f.number("damage", 0, 100, 8),
                        f.number("delay_ticks", 1, 100, 16),
                        f.number("patience_ticks", 100, 100000, 3600));
        return () -> new BorrowedFace(options);
    }

    @Override
    void begin() {
        guest = nearest(context.origin().getCenter());
        if (guest == null) finish(Set.of());
    }

    @Override
    void step() {
        if (!near(guest) || guest.hasDisconnected()) {
            leave();
            return;
        }
        if (figure == null) {
            appear();
            return;
        }
        if (figure.isDeadOrDying()) {
            if (dead++ == 0) sound(figure.position(), SoundEvents.ENDERMAN_DEATH, 1, 0.5);
            if (dead >= 20) finish(fought);
            return;
        }
        if (figure.isRemoved()) {
            finish(Set.of());
            return;
        }
        if (age % 20 == 0) context.follow(guest.blockPosition());
        switch (figure.state()) {
            case "wave", "copy", "sneak" -> pretend();
            case "slip" -> {
                figure.walk(back());
                if (figure.since() == SLIP - 14)
                    sound(figure.position(), SoundEvents.ENDERMAN_SCREAM, 0.8, 0.5);
                if (figure.since() >= SLIP) {
                    figure.look(options.look);
                    figure.state("stalk");
                    pause = 12;
                }
            }
            default -> hunt();
        }
    }

    private void leave() {
        vanish();
        finish(Set.of());
    }

    /** Beside the player's view, so that it is there when they look around. */
    private void appear() {
        if (++tries > 200) {
            finish(Set.of());
            return;
        }
        for (int i = 0; i < 4 && figure == null; i++) appearAt();
    }

    private void appearAt() {
        var random = guest.getRandom();
        double side = 55 + random.nextInt(60);
        double yaw = guest.getYRot() + (random.nextBoolean() ? side : -side);
        var at = guest.position().add(way(yaw).scale(18 + random.nextInt(11)));
        double y = ground(at.x, at.z);
        if (Double.isNaN(y) || Math.abs(y - guest.getY()) > 9) return;
        at = new Vec3(at.x, y, at.z);
        // Where the grass is high everywhere, half of it has to do.
        var through = tries < 100 ? ClipContext.Block.OUTLINE : ClipContext.Block.COLLIDER;
        if (!level.getFluidState(net.minecraft.core.BlockPos.containing(at).below()).isEmpty()
                || !sees(guest, at.add(0, 1.6, 0), through)
                || !sees(guest, at.add(0, 0.8, 0), through)) return;
        figure = new Figure(level, "disguised", NAME, options.health);
        figure.face(Faces.pick(guest));
        figure.struck = this::struck;
        figure.hurtSound = SoundEvents.ENDERMAN_HURT;
        add(figure, at, yaw(guest.position().subtract(at)));
        figure.setSilent(false);
        figure.state("wave");
        sound(at, SoundEvents.GRASS_STEP, 3, 0.8);
    }

    private void pretend() {
        var toward = guest.position().subtract(figure.position());
        double far = toward.horizontalDistance();
        boolean looks =
                guest.getLookAngle()
                                .dot(
                                        figure.getEyePosition()
                                                .subtract(guest.getEyePosition())
                                                .normalize())
                        > 0.55;
        if (looks) {
            turned = 0;
            greeted++;
        } else turned++;
        // Turning away from it for a while, or going, is all it takes.
        if (far > FARTHEST || turned > 200 || !looks && age > options.patience) {
            leave();
            return;
        }
        if (figure.state().equals("wave")) {
            figure.turn(yaw(toward));
            figure.lookAt(guest.getEyePosition());
            figure.walk(Vec3.ZERO);
            if (greeted % 13 == 1 && looks)
                sound(figure.position(), SoundEvents.GRASS_STEP, 2, 0.7);
            // It has waved at somebody who saw it.
            if (greeted > 70) figure.state("copy");
            remember(toward);
            return;
        }
        remember(toward);
        if (far < CAUGHT) {
            slip();
            return;
        }
        if (moments.size() <= options.delay) return;
        var then = moments.removeFirst();
        if (then.defends) {
            slip();
            return;
        }
        var facing = flat(toward);
        var beside = new Vec3(-facing.z, 0, facing.x);
        // The player's own steps, as a mirror would show them.
        var step = facing.scale(then.way.z).add(beside.scale(then.way.x));
        if (far < NEAREST) step = beside.scale(then.way.x).add(facing.scale(-0.24));
        if (then.jumped && figure.onGround()) {
            figure.setDeltaMovement(0, 0.42, 0);
            figure.setOnGround(false);
        }
        figure.state(then.sneaks ? "sneak" : "copy");
        figure.setPose(then.sneaks ? Pose.CROUCHING : Pose.STANDING);
        if (then.swings) figure.swing(InteractionHand.MAIN_HAND, true);
        figure.turn(yaw(toward));
        figure.setXRot(then.pitch);
        figure.walk(step);
    }

    private void remember(Vec3 toward) {
        var pos = guest.position();
        var way = last == null ? Vec3.ZERO : pos.subtract(last);
        if (way.lengthSqr() > 4) way = Vec3.ZERO; // teleported
        var facing = flat(toward);
        var beside = new Vec3(-facing.z, 0, facing.x);
        boolean jumped = lastGround && !guest.onGround() && way.y > 0.25;
        moments.addLast(
                new Moment(
                        new Vec3(way.dot(beside), 0, -way.dot(facing)),
                        guest.getXRot(),
                        guest.isCrouching(),
                        jumped,
                        guest.swinging && guest.swingTime == 0,
                        guest.isBlocking() || Rolling.is(guest)));
        while (moments.size() > options.delay + 1) moments.removeFirst();
        last = pos;
        lastGround = guest.onGround();
    }

    private void slip() {
        figure.setPose(Pose.STANDING);
        figure.state("slip");
        sound(figure.position(), SoundEvents.SLIME_SQUISH, 2, 0.5);
        sound(figure.position(), SoundEvents.ENDERMAN_STARE, 0.7, 0.5);
    }

    private boolean struck(ServerPlayer player, float amount) {
        fought.add(player.getUUID());
        if (Set.of("wave", "copy", "sneak").contains(figure.state())) slip();
        return true;
    }

    /** Bare, it knows one thing: to throw itself at them. */
    private void hunt() {
        var toward = guest.position().subtract(figure.position());
        double far = toward.horizontalDistance();
        int since = figure.since();
        alone = far > 40 ? alone + 1 : 0;
        if (alone > 160) {
            leave();
            return;
        }
        switch (figure.state()) {
            case "wind" -> {
                figure.walk(since < WIND_UP - 5 ? back() : Vec3.ZERO);
                // The last moments it no longer turns: now is the time to step aside.
                if (since < WIND_UP - 5) {
                    figure.turn(yaw(toward));
                    rush = flat(toward);
                }
                if (since >= WIND_UP) {
                    figure.state("lunge");
                    sound(figure.position(), SoundEvents.PHANTOM_BITE, 1.4, 0.6);
                }
            }
            case "lunge" -> {
                boolean caught = false;
                boolean parried = false;
                for (var player : players()) {
                    if (!within(player)) continue;
                    caught = true;
                    parried |= player.isBlocking();
                    boolean hit =
                            player.hurt(level.damageSources().mobAttack(figure), options.damage);
                    if (hit && !player.isBlocking()) {
                        player.push(rush.x * 0.5, 0.25, rush.z * 0.5);
                        player.hurtMarked = true;
                    }
                }
                // It gets hold of them at arm's length and stops there, never inside them.
                if (caught) {
                    figure.walk(Vec3.ZERO);
                    figure.state(parried ? "stagger" : "recover");
                    return;
                }
                figure.walk(rush.scale(0.85));
                if (since >= LUNGE) figure.state("recover");
            }
            case "recover", "stagger" -> {
                figure.walk(back());
                if (since >= (figure.state().equals("stagger") ? 50 : 26)) {
                    figure.state("stalk");
                    pause = 14;
                }
            }
            default -> {
                figure.turn(Mth.approachDegrees(figure.getYRot(), yaw(toward), 12));
                figure.lookAt(guest.getEyePosition());
                // From below or above it comes closer still, as it can't leap up a wall.
                boolean level = Math.abs(toward.y) < 2.5;
                figure.walk(far > (level ? 4.5 : 1) ? flat(toward).scale(0.2) : back());
                // Nobody has to wait on a pillar for it for ever.
                if (--pause < -UNREACHED) {
                    leave();
                    return;
                }
                if (pause <= 0 && far < 6.5 && level) {
                    figure.state("wind");
                    sound(figure.position(), SoundEvents.ENDERMAN_STARE, 0.6, 1.3);
                }
            }
        }
    }

    /** Ahead of it, at arm's length. Whoever steps aside in time is out of it. */
    private boolean within(ServerPlayer player) {
        var off = player.position().subtract(figure.position());
        double ahead = off.dot(rush);
        double aside = off.subtract(rush.scale(ahead)).horizontalDistance();
        return ahead > -0.4 && ahead < GRASP && aside < 1 && Math.abs(off.y) < 2;
    }

    /** A step back from whoever is too close, so that they see what they fight. */
    private Vec3 back() {
        var close = nearest(figure.position());
        if (close == null) return Vec3.ZERO;
        var off = figure.position().subtract(close.position());
        double missing = ROOM - off.horizontalDistance();
        if (missing <= 0 || Math.abs(off.y) > 3) return Vec3.ZERO;
        var way = off.horizontalDistance() < 0.1 ? rush.scale(-1) : flat(off);
        return way.scale(Math.min(missing, 0.25));
    }

    // For tests.
    @Nullable
    Figure figure() {
        return figure;
    }
}
