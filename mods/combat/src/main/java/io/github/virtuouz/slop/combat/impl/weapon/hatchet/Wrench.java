package io.github.virtuouz.slop.combat.impl.weapon.hatchet;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.world.entity.Mob;

public final class Wrench implements ModInitializer {
    public static boolean bite(Mob mob) {
        if (io.github.virtuouz.slop.core.api.combat.Immovable.is(mob)) return false;
        io.github.virtuouz.slop.combat.impl.move.engine.Engine.stop(mob);
        mob.setAttached(PiecePath.UNTIL, mob.level().getGameTime() + 13);
        PiecePath.interrupt(mob);
        return true;
    }

    @Override
    public void onInitialize() {
        // Register the synchronized types on both sides before the first tracking packet.
        java.util.Objects.requireNonNull(PiecePath.PATH);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((body, source, loss) ->
                !(source.getDirectEntity() instanceof Mob mob
                        && source.getEntity() == mob
                        && PiecePath.checked(mob)));
    }
}
