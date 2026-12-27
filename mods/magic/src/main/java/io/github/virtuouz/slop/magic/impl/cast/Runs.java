package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.Standing;
import io.github.virtuouz.slop.magic.impl.Parts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

/** All that spells have left running, on the whole server. */
public final class Runs {
    private static List<Run> running = new ArrayList<>();
    private static final List<Run> STANDING = new ArrayList<>();

    private Runs() {}

    private static final class Run {
        final Cast cast;
        final Running what;
        boolean over;

        Run(Cast cast, Running what) {
            this.cast = cast;
            this.what = what;
        }

        boolean goesOn() {
            ServerPlayer caster = cast.caster();
            return !over
                    && caster.isAlive()
                    && !caster.isRemoved()
                    && caster.serverLevel() == cast.level()
                    && guarded(cast, what::tick);
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Parts.SPELLS.server(server -> tick()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            running.clear();
            STANDING.clear();
        });
    }

    public static void start(Cast cast, Running what) {
        Run run = new Run(cast, what);
        if (what instanceof Standing) {
            makeRoom(cast);
            STANDING.add(run);
        }
        running.add(run);
    }

    /** One of each spell, and not too many in all. */
    private static void makeRoom(Cast cast) {
        List<Run> own =
                STANDING.stream()
                        .filter(run -> !run.over)
                        .filter(run -> run.cast.caster() == cast.caster())
                        .toList();
        long left = own.size();
        for (Run run : own) {
            if (run.cast.spell().equals(cast.spell()) || left >= Standing.MOST) {
                run.over = true;
                left--;
            }
        }
    }

    private static void tick() {
        // What starts something new meanwhile adds it to the new list.
        List<Run> now = running;
        running = new ArrayList<>();
        for (Run run : now) {
            if (run.goesOn()) {
                running.add(run);
                continue;
            }
            run.over = true;
            STANDING.remove(run);
            guarded(
                    run.cast,
                    () -> {
                        run.what.end();
                        return true;
                    });
        }
    }

    /** For {@code /slopmagic} and tests: how many of a player's spells run on. */
    public static int count(ServerPlayer player) {
        return (int) running.stream().filter(run -> run.cast.caster() == player).count();
    }

    /** One broken action of some mod ends its spell, not the server. */
    static boolean guarded(Cast cast, java.util.function.BooleanSupplier call) {
        try {
            return call.getAsBoolean();
        } catch (RuntimeException | LinkageError e) {
            SlopMagic.LOGGER.error("The spell {} failed and was ended", cast.spell(), e);
            return false;
        }
    }
}
