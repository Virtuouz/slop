package io.github.virtuouz.slop.testbed.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Hall exists only on the recording branch. These commands contain no world coordinates. */
@Pseudo
@Mixin(targets = "io.github.virtuouz.slop.testbed.Hall", remap = false)
abstract class HallCameraMixin {
    @ModifyReturnValue(method = "translate", at = @At("RETURN"), remap = false)
    private static String relative(String result, String source, int offset) {
        var lines = result.split(";");
        int index = 0;
        for (var line : source.split(";")) {
            if (line.isBlank()) continue;
            String command = line.strip().split(" ", 3)[1];
            if (command.equals("follow") || command.equals("shoulder")) lines[index] = line.strip();
            index++;
        }
        return String.join(";", lines) + ";";
    }
}
