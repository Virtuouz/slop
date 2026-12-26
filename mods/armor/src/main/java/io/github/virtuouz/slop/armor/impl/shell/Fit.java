package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * What a piece of our own armor is made of: the component {@code slop_armor:fit}. Either {@code
 * shell} names a fixed shell, such as that of a set, or the piece is put together from {@code cut}
 * and {@code material}. Exactly one of the two is there.
 *
 * @param spell room for one lesser spell. Nothing reads it before issue #316
 */
public record Fit(
        Optional<ResourceLocation> shell,
        Optional<Parts> parts,
        Optional<ResourceLocation> lining,
        Optional<ResourceLocation> spell) {
    /** What the shell of a free piece is made of. */
    public record Parts(ResourceLocation cut, ResourceLocation material) {}

    public static final Fit DEFAULT = new Fit(SlopArmor.id("bone_set"), Optional.empty());

    public Fit {
        if (shell.isPresent() == parts.isPresent()) {
            throw new IllegalArgumentException("Either a shell or a cut: " + shell + ", " + parts);
        }
    }

    /** With a fixed shell. */
    public Fit(ResourceLocation shell, Optional<ResourceLocation> lining) {
        this(Optional.of(shell), Optional.empty(), lining, Optional.empty());
    }

    /** Put together freely. */
    public Fit(ResourceLocation cut, ResourceLocation material, Optional<ResourceLocation> lining) {
        this(Optional.empty(), Optional.of(new Parts(cut, material)), lining, Optional.empty());
    }

    private record Written(
            Optional<ResourceLocation> shell,
            Optional<ResourceLocation> cut,
            Optional<ResourceLocation> material,
            Optional<ResourceLocation> lining,
            Optional<ResourceLocation> spell) {
        private DataResult<Fit> read() {
            if (shell.isPresent() == cut.isPresent() || shell.isPresent() && material.isPresent()) {
                return DataResult.error(() -> "needs either a shell, or a cut and its material");
            }
            return DataResult.success(
                    new Fit(
                            shell,
                            cut.map(id -> new Parts(id, material.orElse(MaterialFamily.METAL))),
                            lining,
                            spell));
        }

        private static Written of(Fit fit) {
            return new Written(
                    fit.shell,
                    fit.parts.map(Parts::cut),
                    fit.parts.map(Parts::material),
                    fit.lining,
                    fit.spell);
        }
    }

    private static final Codec<Fit> STRICT =
            RecordCodecBuilder.<Written>create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("shell")
                                                    .forGetter(Written::shell),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("cut")
                                                    .forGetter(Written::cut),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("material")
                                                    .forGetter(Written::material),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("lining")
                                                    .forGetter(Written::lining),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("spell")
                                                    .forGetter(Written::spell))
                                    .apply(i, Written::new))
                    .comapFlatMap(Written::read, Written::of);

    // Minecraft deletes an item whose component can't be read.
    private static final Codec<Fit> CODEC =
            Codec.withAlternative(STRICT, Codec.PASSTHROUGH.xmap(any -> DEFAULT, Fit::written));

    public static final DataComponentType<Fit> TYPE =
            DataComponentType.<Fit>builder()
                    .persistent(CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(STRICT))
                    .cacheEncoding()
                    .build();

    private static Dynamic<?> written(Fit fit) {
        return new Dynamic<>(
                NbtOps.INSTANCE, STRICT.encodeStart(NbtOps.INSTANCE, fit).getOrThrow());
    }

    public Fit withLining(Optional<ResourceLocation> id) {
        return new Fit(shell, parts, id, spell);
    }

    /** Another shell for a free piece. */
    Fit withParts(Parts other) {
        return new Fit(Optional.empty(), Optional.of(other), lining, spell);
    }
}
