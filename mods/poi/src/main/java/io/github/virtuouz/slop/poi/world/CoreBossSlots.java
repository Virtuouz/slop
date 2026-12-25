package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.core.api.poi.BossSlots;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The only class that names classes of the Slop core, which this mod runs without. Nothing but
 * {@link #present} may be called unless it says so.
 */
final class CoreBossSlots {
    private CoreBossSlots() {}

    /** The core is there and new enough to have boss slots. */
    static boolean present() {
        return FabricLoader.getInstance()
                .getModContainer("slop_core")
                .map(core -> {
                    try {
                        return core.getMetadata().getVersion().compareTo(Version.parse("0.5.0-"))
                                >= 0;
                    } catch (VersionParsingException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .orElse(false);
    }

    /** Only touch the inner class after {@link #present}. */
    static final class Present {
        private Present() {}

        static boolean provided(ResourceLocation id) {
            return BossSlots.provided(id);
        }

        static BossAnswer fill(
                ResourceLocation id,
                ServerLevel level,
                BlockPos pos,
                Direction facing,
                BoundingBox room,
                ResourceLocation place) {
            return switch (BossSlots.fill(
                    new BossSlots.Slot(id, level, pos, facing, room, place))) {
                case FILLED -> BossAnswer.FILLED;
                case NOT_NOW -> BossAnswer.NOT_NOW;
                case DECLINED -> BossAnswer.DECLINED;
                case FAILED -> BossAnswer.FAILED;
            };
        }
    }
}
