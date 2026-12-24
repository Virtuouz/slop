package io.github.virtuouz.slop.bosses.hole;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The way to draw a black hole. For example, for one that {@code viewer} sees from its side and
 * that collapses after 15 seconds:
 *
 * <pre>{@code
 * HoleLook look = HoleLook.DEFAULT.aimedAt(viewer.subtract(at), 8, 12);
 * BlackHole hole = BlackHoles.open(level, at, look, 20 * 15);
 * ...
 * hole.collapse(); // earlier
 * }</pre>
 *
 * Only players' games draw it. Whatever it does to players is up to whoever opens it.
 */
public final class BlackHoles {
    private static EntityType<BlackHole> type;

    private BlackHoles() {}

    public static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("black_hole"),
                        EntityType.Builder.<BlackHole>of(BlackHole::new, MobCategory.MISC)
                                .sized(0.5F, 0.5F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(32)
                                .updateInterval(2)
                                .build("black_hole"));
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> HoleCommand.register(dispatcher));
    }

    public static EntityType<BlackHole> type() {
        return type;
    }

    /**
     * Opens one with its middle here.
     *
     * @param ticks when it starts to collapse by itself, or 0 for never
     * @return null if the world didn't take it, which it doesn't where nothing is loaded
     */
    @Nullable
    public static BlackHole open(ServerLevel level, Vec3 at, HoleLook look, int ticks) {
        BlackHole hole = type.create(level);
        if (hole == null) {
            return null;
        }
        hole.setPos(at);
        hole.begin(look, ticks);
        return level.addFreshEntity(hole) ? hole : null;
    }
}
