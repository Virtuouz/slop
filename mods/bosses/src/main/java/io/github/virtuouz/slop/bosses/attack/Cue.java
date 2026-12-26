package io.github.virtuouz.slop.bosses.attack;

import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One blow and all that goes before it, made with {@link Attack#cue}. Everything is counted back
 * from the tick in which it hits: the mark and its sound by the length of the warning, and the clip
 * by where its moment is. So nobody has to keep two times in step.
 */
public final class Cue {
    private final Attack<?> attack;
    private final int hit;
    private final int made;
    private int warning;
    @Nullable private Clip clip;
    private int clipFrom;
    private boolean played;
    private boolean marked;
    private Runnable onMark = () -> {};
    private Runnable onHit = () -> {};

    Cue(Attack<?> attack, int hit, int made) {
        this.attack = attack;
        this.hit = hit;
        this.made = made;
        clipFrom = made;
    }

    /** The mark shows so many ticks before the hit, but not before now. */
    public Cue warned(int ticks) {
        warning = ticks;
        return this;
    }

    /** What shows where it will hit. Called when it appears, so that it can aim until then. */
    public Cue mark(Runnable show) {
        onMark = then(onMark, show);
        return this;
    }

    /** A sound that comes with the mark. */
    public Cue sound(Supplier<Vec3> at, SoundEvent sound, float volume, float pitch) {
        return mark(() -> attack.sound(at.get(), sound, volume, pitch));
    }

    /** Its moment falls on the hit, or on the mark if it is {@link Clip#onMark}. */
    public Cue clip(Clip played) {
        clip = played;
        return this;
    }

    /** The same, but it can't begin before this tick, because another clip goes on until then. */
    public Cue clip(Clip played, int from) {
        clipFrom = Math.max(made, from);
        return clip(played);
    }

    public Cue hit(Runnable blow) {
        onHit = then(onHit, blow);
        return this;
    }

    private static Runnable then(Runnable first, Runnable second) {
        return () -> {
            first.run();
            second.run();
        };
    }

    /** When the clip is over. */
    public int clipEnd() {
        if (clip == null) {
            return hit;
        }
        Clip.Fit fit = fit();
        return clipFrom + fit.delay() + clip.ticksAt(fit.pace());
    }

    private Clip.Fit fit() {
        return clip.fit((clip.byMark() ? markTick() : hit) - clipFrom);
    }

    public int markTick() {
        return Math.max(made, hit - warning);
    }

    public int hitTick() {
        return hit;
    }

    /** What of it is due by this tick, unless the attack is over. Returns whether that was all. */
    boolean run(int tick) {
        if (clip != null && !played && tick >= clipFrom) {
            Clip.Fit fit = fit();
            if (tick >= clipFrom + fit.delay()) {
                played = true;
                attack.play(clip, fit.pace());
            }
        }
        if (!marked && tick >= markTick() && !attack.isOver()) {
            marked = true;
            onMark.run();
        }
        if (tick >= hit && !attack.isOver()) {
            onHit.run();
        }
        return tick >= hit;
    }
}
