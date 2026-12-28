package io.github.virtuouz.slop.magic.impl.spell;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Whether nothing solid is above a place. Asked by the server and by the player's game. */
public final class OpenSky {
    private static final Predicate<BlockState> SOLID = Heightmap.Types.OCEAN_FLOOR.isOpaque();

    private OpenSky() {}

    /** Light alone would let teeth fall through a glass roof. Water is no roof. */
    public static boolean above(Level level, Vec3 at) {
        BlockPos feet = BlockPos.containing(at.add(0, 0.001, 0));
        if (!level.isLoaded(feet)) {
            return false;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ());
        int floor = (int) Math.ceil(at.y);
        // The map counts fluids, and there is none that knows only blocks in the player's game.
        while (top > floor && !SOLID.test(level.getBlockState(feet.atY(top - 1)))) {
            top--;
        }
        return top <= floor;
    }
}
