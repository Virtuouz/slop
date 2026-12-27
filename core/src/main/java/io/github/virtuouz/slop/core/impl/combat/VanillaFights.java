package io.github.virtuouz.slop.core.impl.combat;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.phys.Vec3;

/**
 * The fights of the game's own two bosses. It doesn't note who fights them, so everybody who is
 * near enough does.
 */
public final class VanillaFights {
    // As far as the dragon's bar is seen, from the middle of the island.
    private static final double ISLAND = 192;
    private static final double WITHER = 48;

    private static final Set<LivingEntity> BOSSES = new LinkedHashSet<>();

    private VanillaFights() {}

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof WitherBoss || entity instanceof EnderDragon) {
                BOSSES.add((LivingEntity) entity);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> BOSSES.remove(entity));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BOSSES.clear());
        BossFights.from(VanillaFights::tell);
    }

    private static void tell(ServerLevel level, Consumer<BossFights.Running> fights) {
        for (LivingEntity boss : BOSSES) {
            if (boss.level() != level || !boss.isAlive()) {
                continue;
            }
            boolean dragon = boss instanceof EnderDragon;
            Vec3 at =
                    boss instanceof EnderDragon one && one.getDragonFight() != null
                            ? Vec3.atBottomCenterOf(one.getFightOrigin())
                            : boss.position();
            double range = dragon ? ISLAND : WITHER;
            List<ServerPlayer> near =
                    level.getPlayers(player ->
                            !player.isSpectator()
                                    && player.isAlive()
                                    && player.position().distanceToSqr(at) <= range * range);
            fights.accept(new BossFights.Running(at, range, near));
        }
    }
}
