package io.github.virtuouz.slop.bosses.bolt;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Bolts from the sky, for any boss: {@link #call} one with a {@link BoltSpec}. */
public final class Bolts {
    private static EntityType<Bolt> type;

    private Bolts() {}

    public static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("bolt"),
                        EntityType.Builder.<Bolt>of(Bolt::new, MobCategory.MISC)
                                .sized(1, 1)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(8)
                                .updateInterval(20)
                                .build("bolt"));
    }

    public static EntityType<Bolt> type() {
        return type;
    }

    /**
     * Aims one at the highest block under the sky at a place, so that a roof keeps it off. The ring
     * shows at once. Null if there is no block there, or it isn't loaded. It spares its owner and
     * whoever is on its side.
     */
    @Nullable
    public static Bolt call(LivingEntity owner, Vec3 at, BoltSpec spec) {
        ServerLevel level = (ServerLevel) owner.level();
        Vec3 ground = ground(level, at);
        if (ground == null) {
            return null;
        }
        Bolt bolt = type.create(level);
        bolt.set(owner, spec);
        bolt.moveTo(ground.x, ground.y, ground.z, 0, 0);
        level.addFreshEntity(bolt);
        level.playSound(
                null,
                ground.x,
                ground.y,
                ground.z,
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE,
                1.5F,
                0.6F);
        return bolt;
    }

    @Nullable
    private static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos column = BlockPos.containing(at);
        if (!level.isLoaded(column)) {
            return null;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
        if (top <= level.getMinBuildHeight()) {
            return null;
        }
        BlockPos under = column.atY(top - 1);
        BlockState state = level.getBlockState(under);
        double height =
                state.getFluidState().isEmpty()
                        ? state.getCollisionShape(level, under).max(Direction.Axis.Y)
                        : 1;
        return new Vec3(at.x, under.getY() + height, at.z);
    }
}
