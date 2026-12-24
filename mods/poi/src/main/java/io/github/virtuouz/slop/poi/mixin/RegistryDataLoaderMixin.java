package io.github.virtuouz.slop.poi.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Loaded;
import java.io.Reader;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A missing comma in a data pack file would stop the world from loading. For this mod's files it
 * only leaves that one out, like any other mistake.
 */
@Mixin(RegistryDataLoader.class)
abstract class RegistryDataLoaderMixin {
    @WrapOperation(
            method = "loadElementFromResource",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/google/gson/JsonParser;parseReader(Ljava/io/Reader;)Lcom/google/gson/JsonElement;",
                            remap = false))
    private static JsonElement slopPoi$keepGoing(
            Reader reader,
            Operation<JsonElement> parse,
            @Local(argsOnly = true) ResourceKey<?> key) {
        try {
            return parse.call(reader);
        } catch (JsonParseException e) {
            if (!key.registry().getNamespace().equals(SlopPoi.MOD_ID)) {
                throw e;
            }
            return Loaded.unreadable("not valid JSON: " + e.getMessage());
        }
    }
}
