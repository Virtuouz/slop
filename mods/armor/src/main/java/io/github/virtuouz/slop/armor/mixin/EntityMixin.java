package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import io.github.virtuouz.slop.armor.impl.trim.BlackFire;
import io.github.virtuouz.slop.armor.impl.trim.SculkKin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** What holds a player's feet holds them less with a lining for it, and what hears them. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyVariable(method = "makeStuckInBlock", at = @At("HEAD"), argsOnly = true)
    private Vec3 slopArmor$stick(Vec3 speed) {
        return (Object) this instanceof Player player
                ? new Vec3(
                        Linings.freed(player, speed.x),
                        Linings.freed(player, speed.y),
                        Linings.freed(player, speed.z))
                : speed;
    }

    @ModifyReturnValue(method = "getBlockJumpFactor", at = @At("RETURN"))
    private float slopArmor$jump(float height) {
        return (Object) this instanceof Player player
                ? (float) Linings.freed(player, height)
                : height;
    }

    /** Mobs keep out of black fire however they move, also when they leap or are pushed. */
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 slopArmor$hold(Vec3 move) {
        return BlackFire.hold((Entity) (Object) this, move);
    }

    /** Sculk doesn't hear those it takes for its own. */
    @ModifyReturnValue(method = "dampensVibrations", at = @At("RETURN"))
    private boolean slopArmor$unheard(boolean dampens) {
        return dampens || SculkKin.isKin((Entity) (Object) this);
    }
}
