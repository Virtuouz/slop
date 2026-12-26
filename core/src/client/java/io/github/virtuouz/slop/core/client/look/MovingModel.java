package io.github.virtuouz.slop.core.client.look;

import java.util.List;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** An item of which a part moves. Everything but its shape is as in its model file. */
final class MovingModel extends ForwardingBakedModel {
    private final MovingQuads quads;

    MovingModel(BakedModel model, MovingQuads quads) {
        super(model);
        this.quads = quads;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? quads.at(LookClock.millis()) : List.of();
    }

    @Override
    public ItemOverrides getOverrides() {
        // Those of the model would lead back to it, without what moves.
        return ItemOverrides.EMPTY;
    }
}
