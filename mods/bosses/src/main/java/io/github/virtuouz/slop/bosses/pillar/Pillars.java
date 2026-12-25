package io.github.virtuouz.slop.bosses.pillar;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The ground attack of pillars, for any boss: {@link #call} one with a {@link PillarSpec}. */
public final class Pillars {
    // How far above and below a place the ground is looked for.
    private static final int ABOVE = 3;
    private static final int BELOW = 10;

    private static EntityType<Pillar> type;

    private Pillars() {}

    public static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("pillar"),
                        EntityType.Builder.<Pillar>of(Pillar::new, MobCategory.MISC)
                                .sized(2, 6)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(8)
                                .updateInterval(1)
                                .build("pillar"));
    }

    public static EntityType<Pillar> type() {
        return type;
    }

    /**
     * Calls one out of the ground at or under a place: its circle shows at once. Null if there is
     * no ground there, or nothing is loaded. It spares its owner and whoever is on its side.
     */
    @Nullable
    public static Pillar call(LivingEntity owner, Vec3 at, PillarSpec spec) {
        ServerLevel level = (ServerLevel) owner.level();
        Vec3 ground = ground(level, at);
        if (ground == null) {
            return null;
        }
        Pillar pillar = type.create(level);
        pillar.set(owner, spec);
        pillar.moveTo(ground.x, ground.y, ground.z, 0, 0);
        level.addFreshEntity(pillar);
        level.playSound(
                null,
                ground.x,
                ground.y,
                ground.z,
                SoundEvents.RESPAWN_ANCHOR_CHARGE,
                SoundSource.HOSTILE,
                0.7F,
                0.6F);
        return pillar;
    }

    /** The top of the ground under a place, also of a fluid, or null. */
    @Nullable
    public static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        if (!level.isLoaded(pos)) {
            return null;
        }
        int lowest = pos.getY() - BELOW;
        pos.setY(pos.getY() + ABOVE);
        // Downwards to the first place that is open with something under it.
        for (; pos.getY() > lowest; pos.move(0, -1, 0)) {
            if (open(level, pos)) {
                BlockPos under = pos.below();
                BlockState state = level.getBlockState(under);
                if (!open(level, under) || !state.getFluidState().isEmpty()) {
                    double top =
                            state.getFluidState().isEmpty()
                                    ? state.getCollisionShape(level, under)
                                            .max(net.minecraft.core.Direction.Axis.Y)
                                    : 1;
                    return new Vec3(at.x, under.getY() + top, at.z);
                }
            }
        }
        return null;
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }
}
