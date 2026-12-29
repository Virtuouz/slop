package io.github.virtuouz.slop.events;

import com.mojang.math.Transformation;
import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** All scenery belongs to the run. Even the chest is only a picture. */
final class Camp {
    static final LastCamp.Look PLAIN =
            new LastCamp.Look(
                    Blocks.CAMPFIRE.defaultBlockState(),
                    BlockPos.ZERO,
                    Direction.SOUTH,
                    BlockPos.ZERO);
    private final Encounter.Context context;
    private final ServerLevel level;
    private final List<Entity> parts = new ArrayList<>();
    final BlockPos site;
    final Vec3 fire;
    final Vec3 pillow;
    final Direction foot;
    final Vec3 chest;
    private final boolean plain;
    private Display.BlockDisplay cover;
    private Display.BlockDisplay edge;

    Camp(Encounter.Context context, BlockPos site, LastCamp.Look look) {
        this.context = context;
        level = context.level();
        this.site = site;
        plain = look.fire().is(Blocks.CAMPFIRE);
        fire = site.getBottomCenter();
        var bed = look.bed().equals(BlockPos.ZERO) ? new BlockPos(-3, 0, 0) : look.bed();
        var box = look.chest().equals(BlockPos.ZERO) ? new BlockPos(-1, 0, -1) : look.chest();
        foot = look.bed().equals(BlockPos.ZERO) ? Direction.EAST : look.foot();
        if (bed.equals(box) || bed.relative(foot).equals(box)) {
            if (look.bed().equals(BlockPos.ZERO)) bed = new BlockPos(2, 0, 1);
            else box = new BlockPos(1, 0, -1);
        }
        pillow = site.offset(bed).getBottomCenter();
        chest = site.offset(box).getBottomCenter();
    }

    boolean clear() {
        for (var at : List.of(fire, pillow, pillow.relative(foot, 1), chest)) {
            var pos = BlockPos.containing(at);
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
                return false;
            var ground = level.getBlockState(pos.below());
            if (!ground.isFaceSturdy(level, pos.below(), Direction.UP)
                    || !ground.getFluidState().isEmpty()
                    || !level.isEmptyBlock(pos)
                    || !level.isEmptyBlock(pos.above())) return false;
        }
        return true;
    }

    boolean wild() {
        if (Wild.homeNear(level, site, Encounter.HOME + 4)) return false;
        // Don't sample every other block here. Even one marked wall is too close.
        int radius = Encounter.HOME + 4;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                var chunk =
                        level.getChunkSource()
                                .getChunkNow((site.getX() + x) >> 4, (site.getZ() + z) >> 4);
                if (chunk == null) return false;
                for (int y = -6; y <= 10; y++) {
                    pos.setWithOffset(site, x, y, z);
                    if (PlacedBlocks.isPlaced(chunk, pos)) return false;
                    if (Math.abs(x) <= 8
                            && Math.abs(z) <= 8
                            && chunk.getBlockState(pos).is(Blocks.DIRT_PATH)) return false;
                }
            }
        }
        return true;
    }

    void pitch(LastCamp.Look look, Entity lid) {
        var flame = block(look.fire(), fire.add(-.5, 0, -.5));
        flame.setBrightnessOverride(Brightness.FULL_BRIGHT);
        cloth(Blocks.BROWN_WOOL, -.46, 0, -.93, .92f, .12f, 2.41f);
        cloth(Blocks.LIGHT_GRAY_WOOL, -.39, .12, -.88, .78f, .14f, .65f);
        cover = cloth(Blocks.RED_WOOL, -.54, .12, .08, 1.08f, .52f, 1.4f);
        edge = cloth(Blocks.BROWN_WOOL, -.55, .12, .06, 1.1f, .56f, .15f);
        var box = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        box.setItemStack(new ItemStack(Items.CHEST));

        put(box, chest.add(0, .5, 0));
        put(lid, chest);
    }

    void fold(int ticks) {
        for (var layer : List.of(cover, edge)) {
            var scale =
                    layer.getBlockState().is(Blocks.RED_WOOL)
                            ? new Vector3f(1.08f, .07f, 1.4f)
                            : new Vector3f(1.1f, .13f, .15f);
            if (foot.getAxis() == Direction.Axis.X) scale.set(scale.z, scale.y, scale.x);
            layer.setTransformationInterpolationDuration(ticks);
            layer.setTransformationInterpolationDelay(0);
            layer.setTransformation(new Transformation(null, null, scale, null));
        }
    }

    private Display.BlockDisplay cloth(
            Block block, double x, double y, double z, float width, float height, float length) {
        var corner = pillow.relative(foot, z).relative(foot.getCounterClockWise(), x).add(0, y, 0);
        var opposite = corner.relative(foot, length).relative(foot.getCounterClockWise(), width);
        var layer =
                block(
                        block.defaultBlockState(),
                        new Vec3(
                                Math.min(corner.x, opposite.x),
                                corner.y,
                                Math.min(corner.z, opposite.z)));
        if (foot.getAxis() == Direction.Axis.X) {
            float swap = width;
            width = length;
            length = swap;
        }
        layer.setTransformation(
                new Transformation(null, null, new Vector3f(width, height, length), null));
        return layer;
    }

    private Display.BlockDisplay block(BlockState state, Vec3 at) {
        var part = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        part.setBlockState(state);

        put(part, at);
        return part;
    }

    private void put(Entity part, Vec3 at) {
        ((EventMob) part).slopEvents$own(context.run());
        part.setPos(at);
        if (!level.addFreshEntity(part)) throw new IllegalStateException("No room for camp");
        parts.add(part);
    }

    boolean intact() {
        return !parts.isEmpty() && parts.stream().noneMatch(Entity::isRemoved);
    }

    void burn(int age) {
        double y = fire.y + (plain ? .45 : .58);
        // A count of zero sends the upward velocity unchanged.
        if (age % (level.isDay() ? 5 : 14) == 0)
            level.sendParticles(
                    level.isDay()
                            ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE
                            : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    fire.x,
                    y + .55,
                    fire.z,
                    0,
                    .003,
                    .07,
                    0,
                    1);
        if (age % 2 == 0)
            level.sendParticles(
                    ParticleTypes.FLAME, fire.x, y, fire.z, plain ? 1 : 3, .08, .1, .08, .009);
        if (age % 17 == 0)
            level.sendParticles(
                    ParticleTypes.WHITE_SMOKE,
                    pillow.x,
                    pillow.y + .23,
                    pillow.z,
                    1,
                    .16,
                    .04,
                    .09,
                    .003);
    }

    void remove() {
        parts.forEach(Entity::discard);
        parts.clear();
    }
}
