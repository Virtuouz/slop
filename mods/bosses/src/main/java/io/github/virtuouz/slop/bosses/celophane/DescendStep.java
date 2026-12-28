package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * She comes down out of the sky to her place, unhurt. The scene's clock stands until she is there.
 *
 * @param spot her place, east and south of the scene's origin, on the island's own ground
 * @param height how far above it she appears, in blocks
 */
record DescendStep(String name, Vec3 spot, double height, double seconds) implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("celophane_descend");
    static final MapCodec<DescendStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.STRING.fieldOf("name").forGetter(DescendStep::name),
                                    Vec3.CODEC.fieldOf("spot").forGetter(DescendStep::spot),
                                    Codec.doubleRange(0, 128)
                                            .fieldOf("height")
                                            .forGetter(DescendStep::height),
                                    Codec.doubleRange(0.05, 60)
                                            .fieldOf("seconds")
                                            .forGetter(DescendStep::seconds))
                            .apply(i, DescendStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean mayHold() {
        return true;
    }

    /** A closed gate keeps the whole scene from starting, as for any entrance. */
    @Override
    public Optional<ResourceLocation> gate() {
        return Optional.of(Gates.spawnGate(Bosses.type("celophane")));
    }

    @Override
    public boolean run(StepContext context) {
        Progress state = new Progress(context);
        if (!state.placed()) {
            return place(context);
        }
        if (!(context.placed(name).orElse(null) instanceof Boss boss)) {
            // Unloaded: it waits for her. Removed ends the scene by itself.
            return context.gone(name);
        }
        int total = (int) Math.round(seconds * 20);
        int done = context.skipping() ? total : state.ticks() + 1;
        state.ticks(done);
        float share = Math.min(1, done / (float) total);
        // Fast out of the hole and slowly onto the ground.
        double above = height * Math.pow(1 - share, 2);
        boss.setPos(boss.getX(), state.ground() + above, boss.getZ());
        return done >= total;
    }

    private boolean place(StepContext context) {
        ServerLevel level = context.level();
        Vec3 at = context.origin().add(spot.x, 0, spot.z);
        BlockPos column = BlockPos.containing(at);
        if (!level.isPositionEntityTicking(column)) {
            return false;
        }
        double ground = ground(level, column, context.origin().y);
        Boss boss = Bosses.type("celophane").create(level);
        // Facing the middle of the island.
        float yaw = (float) (Mth.atan2(spot.x, -spot.z) * Mth.RAD_TO_DEG);
        boss.moveTo(at.x, ground, at.z, yaw, 0);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
        // Takes this as its place, then appears above it.
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(column), MobSpawnType.EVENT, null);
        boss.awaitArrival();
        boss.setPos(at.x, context.skipping() ? ground : ground + height, at.z);
        boss.setPersistenceRequired();
        if (level.addFreshEntity(boss)) {
            context.place(name, boss, StepContext.Keep.FINISHED);
            context.data().putDouble("ground", ground);
        }
        return false;
    }

    /** The top of the end stone nobody placed, so that no tower of a player's lifts her. */
    private static double ground(ServerLevel level, BlockPos column, double fallback) {
        BlockPos.MutableBlockPos pos = column.mutable();
        for (int y = 127; y >= level.getMinBuildHeight(); y--) {
            pos.setY(y);
            if (level.getBlockState(pos).is(Blocks.END_STONE)
                    && !PlacedBlocks.isPlaced(level, pos)) {
                return y + 1;
            }
        }
        return fallback;
    }

    private record Progress(StepContext context) {
        boolean placed() {
            return context.data().contains("ground");
        }

        double ground() {
            return context.data().getDouble("ground");
        }

        int ticks() {
            return context.data().getInt("ticks");
        }

        void ticks(int ticks) {
            context.data().putInt("ticks", ticks);
        }
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.add(name)
                ? Optional.empty()
                : Optional.of("the name \"" + name + "\" is used twice");
    }
}
