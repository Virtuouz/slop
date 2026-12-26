package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.weapons.impl.look.Picture;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One weapon as a model: every pixel of its picture a box as thick as the picture says, in one
 * plain sprite tinted to the pixel's color.
 */
public final class WeaponModel implements BakedModel, BladeModel {
    /** One that shines in the dark. */
    public static final class GlowingQuad extends BakedQuad {
        private GlowingQuad(int[] data, int color, Direction side, TextureAtlasSprite sprite) {
            super(data, color, side, sprite, true);
        }
    }

    // Where vanilla's tools are held, from the item's middle. Slop Combat turns weapons about it.
    private static final float GRIP = -0.28F;

    private final List<BakedQuad> quads;
    private final ItemTransforms transforms;
    private final TextureAtlasSprite sprite;
    private final BakedModel base;
    private final WeaponModel icon;
    private final Optional<Outline> outline;

    @Override
    public Optional<Outline> outline() {
        return outline;
    }

    private WeaponModel(
            List<BakedQuad> quads,
            ItemTransforms transforms,
            TextureAtlasSprite sprite,
            BakedModel base,
            WeaponModel icon,
            Optional<Outline> outline) {
        this.quads = quads;
        this.transforms = transforms;
        this.sprite = sprite;
        this.base = base;
        this.icon = icon;
        this.outline = outline;
    }

    /**
     * {@code base} is the item's model file, which says how it sits in a hand and elsewhere.
     *
     * @param size what the weapon's size makes of its third-person hold, or empty for normal
     * @param first the same of the hold in the first person
     */
    static WeaponModel of(
            WeaponLook.Result look,
            OptionalDouble size,
            float first,
            BakedModel base,
            TextureAtlasSprite sprite) {
        ItemTransforms from = base.getTransforms();
        // How far the drawn grip is from where hands hold.
        Vector3f delta =
                new Vector3f(
                        GRIP - (float) (look.gripX() / look.picture().size() - 0.5),
                        GRIP - (float) (0.5 - look.gripY() / look.picture().size()),
                        0);
        float third = (float) size.orElse(1);
        ItemTransforms held =
                new ItemTransforms(
                        held(from.thirdPersonLeftHand, delta, third, true),
                        held(from.thirdPersonRightHand, delta, third, false),
                        held(from.firstPersonLeftHand, delta, first, true),
                        held(from.firstPersonRightHand, delta, first, false),
                        from.head,
                        from.gui,
                        from.ground,
                        from.fixed);
        WeaponModel icon =
                new WeaponModel(
                        quads(look.icon(), sprite), held, sprite, base, null, Optional.empty());
        return new WeaponModel(
                quads(look.picture(), sprite), held, sprite, base, icon, look.outline());
    }

    /** For the smallest inventory size. */
    public BakedModel icon() {
        return icon == null ? this : icon;
    }

    /** Moves the grip into the hand and grows the weapon about it. */
    private static ItemTransform held(
            ItemTransform transform, Vector3f delta, float scale, boolean left) {
        // The game mirrors a left hand's transform as it applies it.
        float mirror = left ? -1 : 1;
        Quaternionf turn =
                new Quaternionf()
                        .rotationXYZ(
                                (float) Math.toRadians(transform.rotation.x),
                                (float) Math.toRadians(transform.rotation.y * mirror),
                                (float) Math.toRadians(transform.rotation.z * mirror));
        Vector3f shift =
                new Vector3f(GRIP, GRIP, 0)
                        .mul(1 - scale)
                        .add(new Vector3f(delta).mul(scale))
                        .mul(transform.scale)
                        .rotate(turn);
        return new ItemTransform(
                new Vector3f(transform.rotation),
                new Vector3f(transform.translation).add(shift.x * mirror, shift.y, shift.z),
                new Vector3f(transform.scale).mul(scale));
    }

    private static List<BakedQuad> quads(Picture picture, TextureAtlasSprite sprite) {
        Mesh mesh = new Mesh(picture, sprite);
        mesh.faces();
        mesh.sides();
        return List.copyOf(mesh.quads);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? quads : List.of();
    }

    @Override
    public boolean useAmbientOcclusion() {
        return false;
    }

    @Override
    public boolean isGui3d() {
        return false;
    }

    @Override
    public boolean usesBlockLight() {
        return false;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return base.getParticleIcon();
    }

    @Override
    public ItemTransforms getTransforms() {
        return transforms;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    /** Builds the quads, joining neighbors of one color and thickness. */
    private static final class Mesh {
        private final Picture picture;
        private final TextureAtlasSprite sprite;
        private final int size;
        private final List<BakedQuad> quads = new ArrayList<>();

        private Mesh(Picture picture, TextureAtlasSprite sprite) {
            this.picture = picture;
            this.sprite = sprite;
            size = picture.size();
        }

        private int depth(int x, int y) {
            return x < 0 || y < 0 || x >= size || y >= size ? 0 : picture.depths()[y * size + x];
        }

        private boolean same(int x, int y, int otherX, int otherY) {
            int one = y * size + x;
            int other = otherY * size + otherX;
            return depth(otherX, otherY) == depth(x, y)
                    && picture.colors()[other] == picture.colors()[one]
                    && picture.glow()[other] == picture.glow()[one];
        }

        /** Front and back, as rectangles. */
        private void faces() {
            boolean[] done = new boolean[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    if (depth(x, y) == 0 || done[y * size + x]) {
                        continue;
                    }
                    int width = 1;
                    while (x + width < size
                            && !done[y * size + x + width]
                            && same(x, y, x + width, y)) {
                        width++;
                    }
                    int height = 1;
                    while (y + height < size && row(done, x, y, width, y + height)) {
                        height++;
                    }
                    for (int j = y; j < y + height; j++) {
                        for (int i = x; i < x + width; i++) {
                            done[j * size + i] = true;
                        }
                    }
                    quad(Direction.SOUTH, x, y, width, height);
                    quad(Direction.NORTH, x, y, width, height);
                }
            }
        }

        private boolean row(boolean[] done, int x, int y, int width, int at) {
            for (int i = x; i < x + width; i++) {
                if (done[at * size + i] || !same(x, y, i, at)) {
                    return false;
                }
            }
            return true;
        }

        /** The edges wherever the neighbor is thinner, as strips. */
        private void sides() {
            for (Direction side :
                    new Direction[] {
                        Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN
                    }) {
                boolean upright = side.getAxis() == Direction.Axis.X;
                for (int line = 0; line < size; line++) {
                    int start = 0;
                    while (start < size) {
                        int x = upright ? line : start;
                        int y = upright ? start : line;
                        if (!open(x, y, side)) {
                            start++;
                            continue;
                        }
                        int length = 1;
                        while (start + length < size) {
                            int nextX = upright ? line : start + length;
                            int nextY = upright ? start + length : line;
                            if (!open(nextX, nextY, side) || !same(x, y, nextX, nextY)) {
                                break;
                            }
                            length++;
                        }
                        quad(side, x, y, upright ? 1 : length, upright ? length : 1);
                        start += length;
                    }
                }
            }
        }

        /** Kept off the sprite's edges, as vanilla's items are, so that no neighbor bleeds in. */
        private float inside(float across) {
            return Mth.lerp(sprite.uvShrinkRatio(), across, 0.5F);
        }

        private boolean open(int x, int y, Direction side) {
            // The picture's rows run down, the model's y up.
            return depth(x, y) > depth(x + side.getStepX(), y - side.getStepY());
        }

        private void quad(Direction side, int x, int y, int width, int height) {
            float x0 = (float) x / size;
            float x1 = (float) (x + width) / size;
            float y1 = 1 - (float) y / size;
            float y0 = 1 - (float) (y + height) / size;
            float z0 = 0.5F - depth(x, y) / (2.0F * Math.max(32, size));
            float z1 = 0.5F + depth(x, y) / (2.0F * Math.max(32, size));
            float[] corners =
                    switch (side) {
                        case SOUTH -> new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
                        case NORTH -> new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
                        case WEST -> new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
                        case EAST -> new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
                        case UP -> new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
                        case DOWN -> new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
                    };
            // Position, color, texture, light and normal for each corner.
            boolean glow = picture.glow()[y * size + x];
            int[] data = new int[4 * 8];
            for (int i = 0; i < 4; i++) {
                for (int axis = 0; axis < 3; axis++) {
                    data[i * 8 + axis] = Float.floatToRawIntBits(corners[i * 3 + axis]);
                }
                data[i * 8 + 3] = -1;
                // The game doesn't read this, some render mods do. ItemRendererMixin is for the
                // game.
                data[i * 8 + 6] = glow ? LightTexture.FULL_BRIGHT : 0;
                // Where the corner is in the picture. The sprite is white all over, so this only
                // places the enchantment glint: one sweep across the weapon, as across vanilla's.
                data[i * 8 + 4] = Float.floatToRawIntBits(sprite.getU(inside(corners[i * 3])));
                data[i * 8 + 5] =
                        Float.floatToRawIntBits(sprite.getV(inside(1 - corners[i * 3 + 1])));
            }
            // The tint index is the color itself, so one white sprite draws every weapon.
            int color = picture.colors()[y * size + x] & 0xFFFFFF;
            quads.add(
                    glow
                            ? new GlowingQuad(data, color, side, sprite)
                            : new BakedQuad(data, color, side, sprite, true));
        }
    }
}
