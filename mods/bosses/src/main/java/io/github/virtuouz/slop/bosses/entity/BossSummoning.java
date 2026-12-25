package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How a boss is summoned, by the command and by its spawn egg alike. */
public final class BossSummoning {
    private BossSummoning() {}

    /**
     * A boss standing at this place and ready to be added to the world, turned towards one who
     * looks this way.
     */
    @Nullable
    public static Boss prepare(ServerLevel level, EntityType<Boss> type, Vec3 at, float viewerYaw) {
        Boss boss = type.create(level);
        if (boss != null) {
            boss.moveTo(at.x, at.y, at.z, viewerYaw + 180, 0);
            boss.setYBodyRot(boss.getYRot());
            boss.setYHeadRot(boss.getYRot());
            boss.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(boss.blockPosition()),
                    MobSpawnType.COMMAND,
                    null);
        }
        return boss;
    }

    /** Adds it, and returns a warning if the ground will show what reaches under its feet. */
    @Nullable
    public static Component release(ServerLevel level, Boss boss) {
        level.addFreshEntity(boss);
        return Footing.firm(level, boss.position(), boss.kind().footing() * boss.getScale())
                ? null
                : Component.translatableWithFallback(
                        "commands.slop_bosses.footing",
                        "The ground there isn't solid all round, so what reaches under its feet"
                                + " will show");
    }
}
