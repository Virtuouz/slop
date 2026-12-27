package io.github.virtuouz.slop.vigils.client.fire;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.fire.Stance;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The keeper while it sits still. It becomes a part of the land, so that it costs nothing to look
 * at. While it moves nothing is here, and {@link FireRenderer} draws it.
 */
final class StandingKeeper implements UnbakedModel {
    static final ResourceLocation PICTURE = SlopVigils.id("block/campfire");
    private static final Material MATERIAL = new Material(InventoryMenu.BLOCK_ATLAS, PICTURE);
    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;

    private final BlockState state;

    private StandingKeeper(BlockState state) {
        this.state = state;
    }

    static void register() {
        ModelLoadingPlugin.register(plugin ->
                plugin.registerBlockStateResolver(
                        Vigil.BLOCK,
                        context -> {
                            for (BlockState state :
                                    Vigil.BLOCK.getStateDefinition().getPossibleStates()) {
                                context.setModel(state, new StandingKeeper(state));
                            }
                        }));
    }

    @Override
    public Collection<ResourceLocation> getDependencies() {
        return List.of();
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> models) {}

    @Override
    public BakedModel bake(
            ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState turned) {
        TextureAtlasSprite sprite = sprites.apply(MATERIAL);
        List<BakedQuad> quads = new ArrayList<>();
        if (!state.getValue(Vigil.MOVING)) {
            Stance stance = state.getValue(Vigil.STANCE);
            Matrix4f[] limbs = Keeper.get().limbs(stance, stance, 1);
            Matrix4f place =
                    new Matrix4f()
                            .translation(0.5F, 0, 0.5F)
                            .rotateY(FireRenderer.turn(state.getValue(Vigil.FACING)));
            for (Keeper.Face face : Keeper.get().faces) {
                Matrix4f limb = new Matrix4f(place).mul(limbs[face.limb()]);
                quads.add(quad(face, limb, face.colors()[stance.ordinal()], sprite));
            }
        }
        return new Baked(List.copyOf(quads), sprite);
    }

    private static BakedQuad quad(
            Keeper.Face face, Matrix4f limb, int[] colors, TextureAtlasSprite sprite) {
        int[] data = new int[32];
        Vector3f[] corners = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            float[] at = face.corners();
            corners[i] =
                    limb.transformPosition(new Vector3f(at[i * 3], at[i * 3 + 1], at[i * 3 + 2]));
            data[i * 8] = Float.floatToRawIntBits(corners[i].x);
            data[i * 8 + 1] = Float.floatToRawIntBits(corners[i].y);
            data[i * 8 + 2] = Float.floatToRawIntBits(corners[i].z);
            data[i * 8 + 3] = Noise.abgr(colors[i], 255);
            data[i * 8 + 4] = Float.floatToRawIntBits(sprite.getU(face.uv()[i * 2] / WIDTH));
            data[i * 8 + 5] = Float.floatToRawIntBits(sprite.getV(face.uv()[i * 2 + 1] / HEIGHT));
        }
        Vector3f out =
                new Vector3f(corners[1])
                        .sub(corners[0])
                        .cross(new Vector3f(corners[2]).sub(corners[0]));
        // The light is in the colors already, so the game doesn't shade it once more.
        return new BakedQuad(data, -1, Direction.getNearest(out.x, out.y, out.z), sprite, false);
    }

    private record Baked(List<BakedQuad> quads, TextureAtlasSprite sprite) implements BakedModel {
        @Override
        public List<BakedQuad> getQuads(
                @Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return side == null ? quads : List.of();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return sprite;
        }

        @Override
        public ItemTransforms getTransforms() {
            return ItemTransforms.NO_TRANSFORMS;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
