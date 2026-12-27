package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.client.look.PixelMesh;
import io.github.virtuouz.slop.core.client.look.Skin;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One weapon as a model: every pixel of its picture a box as thick as the picture says, in one
 * plain sprite tinted to the pixel's color.
 */
public final class WeaponModel implements BakedModel, BladeModel {
    // Where vanilla's tools are held, from the item's middle. Slop Combat turns weapons about it.
    private static final float GRIP = -0.28F;

    private final List<BakedQuad> quads;
    private final ItemTransforms transforms;
    private final TextureAtlasSprite sprite;
    private final BakedModel base;
    private final WeaponModel icon;
    private final Optional<Outline> outline;
    private final Optional<Edge> edge;

    @Override
    public Optional<Edge> edge() {
        return edge;
    }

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
            Optional<Outline> outline,
            Optional<Edge> edge) {
        this.quads = quads;
        this.transforms = transforms;
        this.sprite = sprite;
        this.base = base;
        this.icon = icon;
        this.outline = outline;
        this.edge = edge;
    }

    /**
     * {@code base} is the item's model file, which says how it sits in a hand and elsewhere.
     *
     * @param size what the weapon's size makes of its third-person hold, or empty for normal
     * @param first the same of the hold in the first person
     */
    static WeaponModel of(
            WeaponLook.Result look,
            String family,
            int form,
            Optional<ResourceLocation> paint,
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
                        PixelMesh.of(look.icon(), Skin.tinted(sprite)),
                        held,
                        sprite,
                        base,
                        null,
                        Optional.empty(),
                        Optional.empty());
        return new WeaponModel(
                PixelMesh.of(look.picture(), Skin.tinted(sprite)),
                held,
                sprite,
                base,
                icon,
                look.outline(),
                look.edge(family, form).map(line -> line.painted(paint)));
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
}
