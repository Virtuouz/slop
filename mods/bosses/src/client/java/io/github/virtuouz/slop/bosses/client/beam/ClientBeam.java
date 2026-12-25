package io.github.virtuouz.slop.bosses.client.beam;

import io.github.virtuouz.slop.bosses.beam.BeamClock;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import io.github.virtuouz.slop.bosses.beam.BeamMessages;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** A beam as a player's game has it. */
final class ClientBeam {
    // A following beam's warning is worked out anew at most this often.
    private static final int AGAIN_AFTER = 4;
    // While it charges also now and then: ground that has loaded since is then marked too. After
    // this many ticks, or as many as the last time took and half as many again.
    private static final int LOOK_AGAIN_AFTER = 20;

    final ClientLevel level;
    final BeamDefinition definition;
    final BeamClock clock;
    final BeamShape shape;
    final boolean following;
    int age;
    boolean hushed;
    boolean lined;
    boolean roared;

    /** The ground that will still be struck. */
    List<GroundPiece> warning = List.of();

    /** All ground that was or will be struck, by place, for the fire. */
    final Map<Long, GroundPiece> burning = new LinkedHashMap<>();

    /** For one out of the sky: where the ground it struck has cracked, by the same place. */
    final Map<Long, float[]> cracks = new HashMap<>();

    private BeamFootprint building;
    private List<GroundPiece> built = new ArrayList<>();
    // How many of those have their border, and where the work began.
    private int bordered;
    private Vec3 from = Vec3.ZERO;
    private int builtFor = -1;
    private int waited;
    private int took;
    private boolean first = true;

    ClientBeam(ClientLevel level, BeamDefinition definition, BeamMessages.Start message) {
        this.level = level;
        this.definition = definition;
        clock = BeamClock.of(definition);
        shape = new BeamShape(definition, message.start(), message.sky());
        shape.aim(0, message.aims());
        following = message.following();
        age = message.age();
        // Who comes late hears nothing of what is past.
        hushed = lined = roared = false;
    }

    /** What it aims at, between two ticks. */
    Vec3 aim(float partialTick) {
        float column = age + partialTick - clock.column();
        int tick = (int) Math.floor(column);
        return column <= 0
                ? shape.aimAt(0)
                : shape.aimAt(tick - 1).lerp(shape.aimAt(tick), column - tick);
    }

    /** For one out of the sky. */
    SkyLight light(float partialTick) {
        float now = age + partialTick;
        BeamPhase phase = clock.phase(now);
        int from =
                switch (phase) {
                    case CHARGE -> 0;
                    case SILENCE -> clock.silence();
                    case LINE -> clock.line();
                    case COLUMN -> clock.column();
                    case FADE -> clock.fade();
                    case FIRE -> clock.fire();
                };
        int to =
                switch (phase) {
                    case CHARGE -> clock.silence();
                    case SILENCE -> clock.line();
                    case LINE -> clock.column();
                    case COLUMN -> clock.fade();
                    case FADE -> clock.fire();
                    case FIRE -> from;
                };
        float share = to <= from ? 1 : (now - from) / (to - from);
        return new SkyLight(phase, (now - from) / 20, share, aim(partialTick));
    }

    BeamPhase phase(float partialTick) {
        return clock.phase(age + partialTick);
    }

    /** Whether the ground was worked out once already. */
    boolean warned() {
        return !first;
    }

    /** Works on the warning, and takes it up as it is made. */
    void ground(Vec3 near, long nanos) {
        waited++;
        if (building == null
                && (shape.changes() != builtFor
                        || waited >= Math.max(LOOK_AGAIN_AFTER, took * 5 / 2)
                                && age < clock.column())
                && age < clock.fade()
                && (builtFor < 0 || waited >= AGAIN_AFTER)) {
            builtFor = shape.changes();
            waited = 0;
            building =
                    new BeamFootprint(
                            level,
                            definition.effect().cover(),
                            shape.from(age - clock.column()),
                            near);
            built = new ArrayList<>();
            bordered = 0;
            from = near;
        }
        if (building == null) {
            return;
        }
        building.work(nanos);
        for (int i = built.size(); i < building.cells().size(); i++) {
            GroundPiece piece = GroundPiece.of(building.cells().get(i));
            built.add(piece);
            burning.putIfAbsent(piece.key(), piece);
        }
        // The border beside shelter, as soon as all around a piece is known: it shows the way.
        double known = building.reached() - 2;
        while (bordered < built.size() && away(built.get(bordered)) < known) {
            built.set(bordered, built.get(bordered).beside(building.sheltered()));
            bordered++;
        }
        // The first warning grows from the player outward; a later one replaces the old whole.
        if (first) {
            warning = built;
        }
        if (building.done()) {
            warning = built;
            first = false;
            building = null;
            took = waited;
        }
    }

    private double away(GroundPiece piece) {
        var cell = piece.cell();
        return Math.hypot(cell.x() + 0.5 - from.x, cell.z() + 0.5 - from.z);
    }
}
