package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.shell.Lining;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arrows that find their way back into a quiver. Each is asked once. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Shadow public AbstractArrow.Pickup pickup;
    @Unique private boolean slopArmor$asked;

    @Shadow
    protected abstract ItemStack getPickupItem();

    @Inject(method = "onHitEntity", at = @At("TAIL"))
    private void slopArmor$hit(EntityHitResult hit, CallbackInfo callback) {
        if (hit.getEntity() instanceof ServerPlayer player) {
            slopArmor$ask(player, true);
        }
        slopArmor$askOwner();
    }

    @Inject(method = "onHitBlock", at = @At("TAIL"))
    private void slopArmor$hit(BlockHitResult hit, CallbackInfo callback) {
        slopArmor$askOwner();
    }

    @Unique
    private void slopArmor$askOwner() {
        // One that nobody could pick up, such as from Infinity, was never spent.
        if (pickup == AbstractArrow.Pickup.ALLOWED
                && ((Projectile) (Object) this).getOwner() instanceof ServerPlayer player) {
            slopArmor$ask(player, false);
        }
    }

    @Unique
    private void slopArmor$ask(ServerPlayer player, boolean struck) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (slopArmor$asked
                || arrow instanceof ThrownTrident
                || arrow.level() != player.level()
                || struck && arrow.getOwner() == player) {
            return;
        }
        slopArmor$asked = true;
        if (Linings.spare(player, Lining.Does.SPARE_ARROWS, getPickupItem())) {
            pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.discard();
        }
    }
}
