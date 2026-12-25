package io.github.virtuouz.slop.bosses.client.beam;

import io.github.virtuouz.slop.bosses.beam.BeamClock;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import io.github.virtuouz.slop.bosses.beam.BeamMessages;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamShape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** A beam as a player's game has it. */
final class ClientBeam {
    // A following beam's warning is worked out anew at most this often.
    private static final int AGAIN_AFTER = 4;
    // While it charges also now and then: ground that has loaded since is then marked too.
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

    private BeamFootprint building;
    private List<GroundPiece> built = new ArrayList<>();
    private int builtFor = -1;
    private int waited;
    private boolean first = true;

    ClientBeam(ClientLevel level, BeamDefinition definition, BeamMessages.Start message) {
        this.level = level;
        this.definition = definition;
        clock = BeamClock.of(definition);
        shape = new BeamShape(definition, message.start());
        shape.aim(0, message.aims());
        following = message.following();
        age = message.age();
        // Who comes late hears nothing of what is past.
        hushed = lined = roared = false;
    }

    BeamPhase phase(float partialTick) {
        return clock.phase(age + partialTick);
    }

    /** Works on the warning, and takes it up as it is made. */
    void ground(Vec3 near, long nanos) {
        waited++;
        if (building == null
                && (shape.changes() != builtFor
                        || waited >= LOOK_AGAIN_AFTER && age < clock.column())
                && age < clock.fade()
                && (builtFor < 0 || waited >= AGAIN_AFTER)) {
            builtFor = shape.changes();
            waited = 0;
            building =
                    new BeamFootprint(
                            level,
                            definition.effect().cover(),
                            shape.start(),
                            shape.from(age - clock.column()),
                            near);
            built = new ArrayList<>();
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
        // The first warning grows from the player outward; a later one replaces the old whole.
        if (first) {
            warning = built;
        }
        if (building.done()) {
            var sheltered = building.sheltered();
            built.replaceAll(piece -> piece.beside(sheltered));
            warning = built;
            first = false;
            building = null;
        }
    }
}
