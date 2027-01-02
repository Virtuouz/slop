package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** A repeated fall key keeps the wait in the ordinary, replicated clip clock. */
public record AirPhase(double fall, double landing) {
    static final Codec<AirPhase> CODEC =
            RecordCodecBuilder.create(b ->
                    b.group(
                                    Codecs.tick("fall").forGetter(AirPhase::fall),
                                    Codecs.tick("landing").forGetter(AirPhase::landing))
                            .apply(b, AirPhase::new));

    public static final int LIMIT = 60;

    private double launch(Run run) {
        var arc = run.ballistic();
        return arc == null ? run.start() : run.time(arc.launch().tick());
    }

    public boolean waiting(Run run) {
        return run.time(landing) > launch(run) + LIMIT;
    }

    /** The estimate sets the pace only. The last interval stays closed until contact. */
    public Run waitForGround(Run run, double estimate) {
        Timing base = run.timing();
        double from = launch(run) - run.start();
        // A late jump attack has room for the closing half turn only.
        double skip = run.ballistic() == null && estimate < 4 ? landing * .5 : 0;
        double begin = skip > 0 ? base.real(skip) : from;
        double drawn = base.real(fall);
        double hold = Math.min(from + LIMIT - 1, Math.max(from + .5, estimate - 1));
        var file = new ArrayList<Double>();
        var real = new ArrayList<Double>();
        if (skip > 0) {
            file.add(skip);
            real.add(0.0);
        }
        for (int i = 0; i < base.file().size() && base.file().get(i) < fall; i++) {
            if (skip > 0 && base.file().get(i) <= skip) continue;
            double t = base.real().get(i);
            file.add(base.file().get(i));
            real.add(t <= from ? t : from + (t - begin) * (hold - from) / (drawn - begin));
        }
        file.add(fall);
        real.add(hold);
        file.add(fall);
        real.add(from + LIMIT);
        return finish(run, file, real, from + LIMIT + 1);
    }

    /** null means the move missed. Preserve every sample up to this last interval. */
    public @Nullable Run advance(Run run, double previous, double now, boolean supported) {
        if (!waiting(run) || now <= launch(run)) return run;
        if (!supported || now > launch(run) + LIMIT) return now >= launch(run) + LIMIT ? null : run;
        Timing clock = run.timing();
        double cut = previous - run.start();
        var file = new ArrayList<Double>();
        var real = new ArrayList<Double>();
        for (int i = 0; i < clock.real().size() && clock.real().get(i) < cut; i++) {
            file.add(clock.file().get(i));
            real.add(clock.real().get(i));
        }
        file.add(clock.file(cut));
        real.add(cut);
        return finish(run, file, real, now - run.start());
    }

    private Run finish(Run run, ArrayList<Double> file, ArrayList<Double> real, double at) {
        Timing clock = run.timing();
        file.add(landing);
        real.add(at);
        double offset = at - clock.real(landing);
        for (int i = 0; i < clock.file().size(); i++) {
            if (clock.file().get(i) <= landing) continue;
            file.add(clock.file().get(i));
            real.add(clock.real().get(i) + offset);
        }
        return run.retimed(new Timing(List.copyOf(file), List.copyOf(real)));
    }
}
