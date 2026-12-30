package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Step;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.StepMotion;
import io.github.virtuouz.slop.combat.impl.Steps;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An attack's step in the player's own game. As in a roll it is ordinary movement with walls,
 * stairs and falls, only with its speed set. The server is asked with the swing itself.
 */
public final class ClientSteps {
    /** A step may start this long after the ground was left, such as on the way down stairs. */
    private static final int GROUND_GRACE = 2;

    // In water and lava, wading, a step is sluggish, as a roll is.
    private static final double IN_LIQUID = 0.6;

    // What of a walking speed is left after each tick on common ground, and what the keys add.
    private static final double KEPT = 0.546;
    private static final double PER_SPEED = 0.98 / (1 - KEPT);

    // Holding this much toward the step is holding its way, also with a second key.
    private static final double TOWARD = 0.6;

    @Nullable private static ClientSteps running;
    private static int air;

    private final LocalPlayer player;
    private final Step step;
    private final StepMotion.Window window;
    private final Vec3 way;
    // The swing's ticks so far.
    private int tick;
    @Nullable private StepMotion motion;
    private double ground;

    private ClientSteps(LocalPlayer player, Step step, StepMotion.Window window, float yRot) {
        this.player = player;
        this.step = step;
        this.window = window;
        way = step.goes().in(yRot);
    }

    /** Once a tick, after the player's movement. */
    static void tick(LocalPlayer player) {
        air = player.onGround() ? 0 : air + 1;
        if (running != null && (running.player != player || !Steps.may(player))) {
            running = null;
        }
        if (moves(player) && running.step.dash()) {
            // The picture rocks to the steps of walking, and there are none.
            player.bob = Math.min(player.bob, player.oBob * 0.5F);
        }
    }

    /**
     * A swing begins, and with it its step, if it has one.
     *
     * @param attack what the player made of it
     * @param length how long it takes, in ticks
     */
    static void begin(LocalPlayer player, Attack attack, double length) {
        running = null;
        if (attack.step().isEmpty() || air > GROUND_GRACE || !Steps.may(player)) {
            return;
        }
        Step step = attack.step().get();
        var window = StepMotion.Window.of(step, attack.hitTick(length), length);
        running = new ClientSteps(player, step, window, player.getYRot());
    }

    /**
     * The swing turned out to be another one, which began some ticks ago. What is over of its step
     * is left out.
     */
    static void correct(LocalPlayer player, Attack attack, double length, int ago) {
        begin(player, attack, length);
        if (running != null) {
            running.tick = ago;
        }
    }

    static boolean carrying() {
        return running != null && running.motion != null;
    }

    /** The step ends here. The speed it has runs out by itself. */
    static void stop() {
        running = null;
    }

    /** Whether a step carries this player right now. */
    public static boolean moves(Object entity) {
        return running != null
                && running.player == entity
                && running.tick >= running.window.first();
    }

    /**
     * Before the player's movement in each tick: sets the speed the step has now.
     *
     * @param input what the movement keys ask for
     * @return the part of that which is left to them
     */
    public static Vec3 move(Object entity, Vec3 input) {
        if (running == null || running.player != entity) {
            return input;
        }
        ClientSteps now = running;
        boolean carries = moves(entity) && now.step();
        now.tick++;
        if (now.tick >= now.window.first() + now.window.ticks()) {
            running = null;
        }
        return carries ? Vec3.ZERO : input;
    }

    private boolean step() {
        Vec3 walking = walking();
        if (motion == null) {
            if (air > GROUND_GRACE) {
                stop();
                return false;
            }
            ground = player.getY();
            // What the body would do now if nothing carried it.
            Vec3 speed = player.getDeltaMovement().multiply(1, 0, 1);
            Vec3 before = speed.add(walking.scale(1 - KEPT));
            double distance = step.distance() * ClientRolls.slowness(player);
            motion = new StepMotion(way, distance, window.ticks(), before, walking);
            if (step.jump() > 0 && player.onGround()) {
                player.setDeltaMovement(speed.add(0, StepMotion.lift(step.jump()), 0));
            }
        }
        if (player.onGround()) {
            ground = player.getY();
        }
        Vec3 move = motion.at(tick - window.first(), walking);
        if (player.isInWater() || player.isInLava()) {
            move = move.scale(IN_LIQUID);
        }
        boolean held = walking.dot(way) > TOWARD * walking.length() && walking.length() > 0;
        if (!held || player.isShiftKeyDown()) {
            move = Steps.stayUp(player, move, ground - player.maxUpStep());
        }
        move = Steps.stopBeforeOthers(player, move);
        player.setDeltaMovement(move.x, player.getDeltaMovement().y, move.z);
        return true;
    }

    /** The speed the player would walk at with the keys held now, in blocks a tick. */
    private Vec3 walking() {
        Vec3 keys =
                StepWay.direction(
                        player.input.forwardImpulse, player.input.leftImpulse, player.getYRot());
        double length = keys.length();
        return keys.scale(player.getSpeed() * PER_SPEED / Math.max(1, length));
    }
}
