// A SKETCH for #873, see docs/weapon-models-3d.md. Not in a source set, never compiled, not wired
// in. It shows the next agent where a weapon's real model would sit beside WeaponLook.
package io.github.virtuouz.slop.weapons.impl.look;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * One part (a head or a handle) as boxes with a texture. Units are texels, y along the weapon from
 * the joint at 0, x across, z through. Read from {@code weapon_models/<item>/[<family>/]<part>}:
 * {@code .geo.json} (the boxes, as the bosses' files have them), {@code .png}, optional
 * {@code _glowmask.png}, and {@code .json} (this record's facts).
 *
 * <p>Found by the rules WeaponLook finds a picture by: the weapon's own folder before {@code part/},
 * the family's folder before the plain one, the part's pack.
 */
public record WeaponGeometry(
        int textureWidth, int textureHeight, List<Box> boxes, Facts facts, ResourceLocation texture) {

    /**
     * @param from the lowest corner. The file has Bedrock's x, which is ours negated.
     * @param u where its box UV begins: sides in a row of height size.y under top and bottom
     * @param firstForm the plainest form that shows it, from the bone's name ({@code f35_} is 3 to 5)
     */
    public record Box(Vector3f from, Vector3f size, int u, int v, int firstForm, int lastForm) {
        boolean shown(int form) {
            return form >= firstForm && form <= lastForm;
        }
    }

    /** A line of points through a part and how far around it reaches, for Slop Combat. */
    public record Section(List<Vector3f> points, float radius) {
        static final Codec<Section> CODEC =
                RecordCodecBuilder.create(
                        b ->
                                b.group(
                                                VEC.listOf()
                                                        .fieldOf("points")
                                                        .forGetter(Section::points),
                                                Codec.FLOAT
                                                        .fieldOf("radius")
                                                        .forGetter(Section::radius))
                                        .apply(b, Section::new));
    }

    /**
     * @param texelsPerBlock 32 for all of ours. A weapon's size and held_size still multiply it.
     * @param sockets by name: a handle has {@code grip} and may have {@code second}; a head {@code
     *     tip}
     */
    public record Facts(
            int texelsPerBlock, Map<String, Vector3f> sockets, Map<String, Section> sections) {
        public static final Codec<Facts> CODEC =
                RecordCodecBuilder.create(
                        b ->
                                b.group(
                                                Codec.intRange(8, 64)
                                                        .optionalFieldOf("texels_per_block", 32)
                                                        .forGetter(Facts::texelsPerBlock),
                                                Codec.unboundedMap(Codec.STRING, VEC)
                                                        .optionalFieldOf("sockets", Map.of())
                                                        .forGetter(Facts::sockets),
                                                Codec.unboundedMap(Codec.STRING, Section.CODEC)
                                                        .optionalFieldOf("sections", Map.of())
                                                        .forGetter(Facts::sections))
                                        .apply(b, Facts::new));
    }

    private static final Codec<Vector3f> VEC =
            Codec.FLOAT
                    .listOf(3, 3)
                    .xmap(l -> new Vector3f(l.get(0), l.get(1), l.get(2)), v -> List.of(v.x, v.y, v.z));

    /**
     * A whole weapon: handle and head joined at y 0, the grip at the origin. Made once per
     * WeaponModels.Key and kept with the WeaponModel, which stays what slots and old weapons use.
     *
     * @param second where the other hand takes it, if the handle says so
     */
    public record Whole(List<Layer> layers, float length, Optional<Vector3f> second) {}

    /**
     * One part of it in one material.
     *
     * @param texture a DynamicTexture kept per part, family, form and MaterialColors, not per
     *     weapon: every gray texel in the material's colors, as WeaponLook.compose colors a pixel
     *     today. Two swords of one steel share it.
     * @param quads positions, normals and texture places of every face no other box covers;
     *     faces of glowing texels in a list of their own
     */
    public record Layer(ResourceLocation texture, float[] quads, float[] glowing) {}

    /**
     * Joins the parts. Returns empty if either has no model, and then the flat picture is drawn as
     * today: a model never mixes with a stack of pixels.
     */
    public static Optional<Whole> compose(
            WeaponLook.Files files,
            WeaponLook.Request request,
            WeaponLook.Made blade,
            WeaponLook.Made handle) {
        // 1. Find <handle> and <blade> under weapon_models/ by WeaponLook's search order.
        // 2. Keep boxes whose bone shows request.form().
        // 3. Drop every face another box covers whole (kit.mjs `count` does the same: 318 -> 244).
        // 4. Move all by -grip, scale by 1 / texelsPerBlock.
        // 5. Paint each part's texture with its MaterialColors, or take the one kept; register it.
        throw new UnsupportedOperationException("sketch");
    }
}
