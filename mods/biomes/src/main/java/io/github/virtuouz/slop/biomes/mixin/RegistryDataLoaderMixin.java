package io.github.virtuouz.slop.biomes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.biomes.assemble.Joining;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Where a world's registries are read from data packs, and not from a server. See {@link Joining}.
 */
@Mixin(RegistryDataLoader.class)
abstract class RegistryDataLoaderMixin {
    @WrapOperation(
            method =
                    "load(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/resources/RegistryDataLoader;load(Lnet/minecraft/resources/RegistryDataLoader$LoadingFunction;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;"))
    private static RegistryAccess.Frozen slopBiomes$join(
            RegistryDataLoader.LoadingFunction reading,
            RegistryAccess access,
            List<RegistryDataLoader.RegistryData<?>> registries,
            Operation<RegistryAccess.Frozen> load,
            @Local(argsOnly = true) ResourceManager resources) {
        return load.call(new Joining(reading, registries.size(), resources), access, registries);
    }
}
