package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * A weak state that only tests have. It sits in the engine's package to reach it. A test sets the
 * fields to make its choices, and reads back what happened.
 */
public final class TestExposure {
    /** What the state does, and what it saw. */
    public int ticks = 100;

    public String control = "HELD";
    public boolean basics;
    public double basicSpeed = 1;
    public double multiplier = 1.75;
    public boolean protection;
    public boolean aggro = true;

    /** It breaks once it has taken this much. */
    public float breaksAfter = Float.MAX_VALUE;

    /** Where a steered one walks, or null. */
    public Vec3 walkTo;

    public final List<String> endings = new ArrayList<>();
    public final List<Float> hits = new ArrayList<>();
    public int begun;
    public int age;
    public int endedAt;
    public Display.BlockDisplay placed;

    private TestExposure() {}

    /** Gives this mob the test state instead of its title's. */
    public static TestExposure give(Mob mob) {
        TestExposure test = new TestExposure();
        mob.setAttached(MoveSet.STAND_IN, () -> test.new State());
        return test;
    }

    /** Takes this mob's state away, as if its title had none. */
    public static void none(Mob mob) {
        mob.setAttached(MoveSet.STAND_IN, () -> null);
    }

    /** As if it had used this many special moves since its last state. */
    public static void movesDone(Mob mob, int count) {
        MoveSet.countMoves(mob, count);
    }

    /** How many special moves it has counted since its last state. */
    public static int movesDone(Mob mob) {
        return MoveSet.movesDone(mob);
    }

    /** Where the enderman boss thinks the noise it follows is, or null. */
    public static Vec3 heard(Mob mob) {
        return MoveSet.exposure(mob, VoidHeraldMoves.Sightless.class).heard();
    }

    /** As {@link Attack#expose} does. */
    public static void ask(Mob mob) {
        MoveSet.askForExposure(mob);
    }

    private final class State extends Exposure {
        @Override
        boolean followsAggro() {
            return aggro;
        }

        @Override
        Control control() {
            return Control.valueOf(control);
        }

        @Override
        int length() {
            return ticks;
        }

        @Override
        boolean mayUseBasics() {
            return basics;
        }

        @Override
        double basicSpeed() {
            return basicSpeed;
        }

        @Override
        double damageMultiplier(DamageSource source) {
            return multiplier;
        }

        @Override
        boolean keepsProtection() {
            return protection;
        }

        @Override
        void begin() {
            begun++;
            loop("test_loop");
            glow(0.25F);
            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level());
            display.setPos(mob.position());
            placed = place(display);
        }

        @Override
        void tick(int now) {
            age = now;
            if (walkTo != null) {
                mob.getNavigation().moveTo(walkTo.x, walkTo.y, walkTo.z, 1);
            }
        }

        @Override
        void hurt(DamageSource source, float lost) {
            hits.add(lost);
            if (taken() >= breaksAfter) {
                breakOpen();
            }
        }

        @Override
        void end(Ending ending) {
            endings.add(ending.name());
            endedAt = age;
        }
    }
}
