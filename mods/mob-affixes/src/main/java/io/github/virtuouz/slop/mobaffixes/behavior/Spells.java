package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.Parts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/**
 * Things a move leaves behind that go on without it, such as a {@link Bolt} or a {@link Zone}. They
 * aren't entities and aren't saved. They end when their caster dies, unloads or changes dimension.
 */
final class Spells {
    interface Spell {
        /** One game tick. Returns false when it is over. */
        boolean tick();
    }

    private record Cast(Mob caster, ServerLevel level, Spell spell) {}

    private static final List<Cast> ACTIVE = new ArrayList<>();

    private Spells() {}

    static void register() {
        ServerTickEvents.END_WORLD_TICK.register(Parts.SPELLS.world(Spells::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
    }

    /** Its first tick is the next one. */
    static void cast(Mob caster, Spell spell) {
        ACTIVE.add(new Cast(caster, (ServerLevel) caster.level(), spell));
    }

    private static void tick(ServerLevel level) {
        for (Cast cast : new ArrayList<>(ACTIVE)) {
            if (cast.level != level) {
                continue;
            }
            Mob caster = cast.caster;
            boolean gone = !caster.isAlive() || caster.isRemoved() || caster.level() != level;
            if (gone || !cast.spell.tick()) {
                ACTIVE.remove(cast);
            }
        }
    }
}
