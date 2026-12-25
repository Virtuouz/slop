package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;

/**
 * What a piece of our own armor is made of: the component {@code slop_armor:fit}. Swapping either
 * changes nothing else about the item.
 */
public record Fit(ResourceLocation shell, Optional<ResourceLocation> lining) {
    public static final Fit DEFAULT = new Fit(SlopArmor.id("bone_set"), Optional.empty());

    private static final Codec<Fit> STRICT =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC.fieldOf("shell").forGetter(Fit::shell),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("lining")
                                            .forGetter(Fit::lining))
                            .apply(i, Fit::new));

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

    public Fit withShell(ResourceLocation id) {
        return new Fit(id, lining);
    }

    public Fit withLining(Optional<ResourceLocation> id) {
        return new Fit(shell, id);
    }
}
