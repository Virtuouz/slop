package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A harmless, repeating heavy wind-up. The release keeps the paid action and its hit ledger. */
public record Charge(double walk, List<Level> levels) {
    public record Level(double after, String node, Vec3 velocity) {
        private static final Codec<Level> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.field("after", 0, Double.MAX_VALUE)
                                                        .fieldOf("after")
                                                        .forGetter(Level::after),
                                                Codecs.NAME.fieldOf("node").forGetter(Level::node),
                                                Momentum.Settings.VECTOR
                                                        .fieldOf("velocity")
                                                        .forGetter(Level::velocity))
                                        .apply(b, Level::new),
                        l ->
                                Double.isFinite(l.velocity.length())
                                        ? null
                                        : "invalid charge velocity");
    }

    public static final Codec<Charge> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            Codecs.field("walk", 0, 1)
                                                    .fieldOf("walk")
                                                    .forGetter(Charge::walk),
                                            Level.CODEC
                                                    .listOf()
                                                    .fieldOf("levels")
                                                    .forGetter(Charge::levels))
                                    .apply(b, Charge::new),
                    Charge::problem);

    private String problem() {
        if (levels.isEmpty() || levels.getFirst().after != 0)
            return "charge levels must start at zero";
        double prior = -1;
        for (Level level : levels) {
            if (level.after <= prior) return "charge levels must increase";
            prior = level.after;
        }
        return null;
    }

    public Level level(double elapsed) {
        for (Level level : levels.reversed()) if (elapsed >= level.after) return level;
        return levels.getFirst();
    }

    public Run advance(Run run, double at, boolean release) {
        String next = release ? level(run.before() + (at - run.start())).node : run.node();
        var part = run.plan().node(next);
        // A package has one lowering take. Stay at its loaded end for longer holds.
        double offset =
                !release && run.plan().graph().charges().containsKey(next)
                        ? Math.max(0, part.ticks() - 1)
                        : 0;
        return run.linked(run.plan(), run.ask(), next, at, part.from() + offset, true);
    }

    /** Authored velocity stored by the spin, independent of the phase where the key went up. */
    Momentum stored(Run run, double at) {
        Vec3 v = level(run.before() + (at - run.start())).velocity;
        return new Momentum(run.ask().mirrored() ? v.multiply(-1, 1, 1) : v, Vec3.ZERO);
    }
}
