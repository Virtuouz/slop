package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.Inputs;
import java.util.HashMap;
import java.util.Map;

/**
 * One effect as a player's game shows it: how old it is, how strong, what its values are, and
 * whether it is going. Knows nothing of drawing, so that all of this can be tested.
 */
public final class Playing {
    /** A holder that has not shown up after so many ticks never will. */
    public static final int WAIT = 40;

    /** With flashes turned down nothing gets brighter faster than this, in ticks. */
    public static final float SOFT_RISE = 6;

    private final FxFile file;
    private float age;
    private float ageBefore;
    private float ended = Float.NaN;
    private float strength;
    private float strengthBefore;
    private float strengthWanted;
    private final Map<String, float[]> values = new HashMap<>();
    private boolean gone;
    private int waited;
    private boolean frozen;

    /**
     * @param age ticks it has been there already, for a player who comes late
     */
    public Playing(FxFile file, float age, float strength, Map<String, Float> set) {
        this.file = file;
        this.age = ageBefore = Math.max(0, age);
        this.strength = strengthBefore = strengthWanted = strength;
        // Now, before, wanted. Who comes late sees what is, not how it got there.
        file.values()
                .forEach((name, value) -> {
                    float now = set.getOrDefault(name, value.from());
                    values.put(name, new float[] {now, now, now});
                });
    }

    public FxFile file() {
        return file;
    }

    /** The same effect after its file was read again. */
    public Playing reread(FxFile again) {
        Map<String, Float> set = new HashMap<>();
        values.forEach((name, own) -> set.put(name, own[2]));
        Playing next = new Playing(again, age, strengthWanted, set);
        next.ended = ended;
        next.frozen = frozen;
        next.gone = gone;
        return next;
    }

    /** The server changed it. Values the file doesn't know are left out. */
    public void change(float strength, Map<String, Float> set) {
        strengthWanted = strength;
        set.forEach((name, value) -> {
            float[] own = values.get(name);
            if (own != null) {
                own[2] = value;
            }
        });
    }

    /** Softly: it goes as its file says. */
    public void end() {
        if (Float.isNaN(ended)) {
            ended = age;
        }
    }

    /** At once. */
    public void stop() {
        gone = true;
    }

    /**
     * The holder is no longer there. If it died the effect goes softly where it was last, otherwise
     * at once.
     */
    public void holderGone(boolean died) {
        if (died) {
            frozen = true;
            end();
        } else {
            stop();
        }
    }

    /** Whether it stays where it was last, since nothing holds it any more. */
    public boolean frozen() {
        return frozen;
    }

    /** The holder is not there yet. False once it has waited long enough: then it is over. */
    public boolean waitForHolder() {
        if (++waited > WAIT) {
            gone = true;
        }
        return !gone;
    }

    /**
     * One tick on.
     *
     * @param soft whether the player has turned flashes down
     */
    public void tick(boolean soft) {
        ageBefore = age;
        age++;
        strengthBefore = strength;
        strength =
                towards(
                        strength,
                        strengthWanted,
                        soft && strengthWanted > strength ? SOFT_RISE : 2);
        file.values()
                .forEach((name, value) -> {
                    float[] own = values.get(name);
                    own[1] = own[0];
                    float ticks = own[2] > own[0] ? value.rise() : value.fall();
                    if (soft && own[2] > own[0]) {
                        ticks = Math.max(ticks, SOFT_RISE);
                    }
                    // A whole step of 1 takes so many ticks.
                    own[0] = towards(own[0], own[2], ticks);
                });
    }

    private static float towards(float now, float wanted, float ticks) {
        float step = ticks <= 0 ? Float.MAX_VALUE : 1 / ticks;
        return now < wanted ? Math.min(wanted, now + step) : Math.max(wanted, now - step);
    }

    public boolean over() {
        return gone || file.life().over(age, ended);
    }

    public float age(float partialTick) {
        return ageBefore + (age - ageBefore) * partialTick;
    }

    /** How much of it is there, with its strength: what every layer is multiplied by. */
    public float level(float partialTick) {
        return file.life().level(age(partialTick), ended)
                * (strengthBefore + (strength - strengthBefore) * partialTick);
    }

    public float value(String name, float partialTick) {
        float[] own = values.get(name);
        return own == null ? 0 : own[1] + (own[0] - own[1]) * partialTick;
    }

    /**
     * What its numbers can follow.
     *
     * @param rest the inputs that come from the world: time, distance, day and the holder's
     */
    public Inputs inputs(float partialTick, Inputs rest) {
        return name ->
                switch (name) {
                    case "age" -> age(partialTick);
                    case "start" -> file.life().coming(age(partialTick));
                    case "end" -> file.life().going(age(partialTick), ended);
                    case "life" -> file.life().level(age(partialTick), ended);
                    case "left" -> file.life().left(age(partialTick));
                    case "strength" -> strengthBefore + (strength - strengthBefore) * partialTick;
                    default -> values.containsKey(name) ? value(name, partialTick) : rest.get(name);
                };
    }
}
