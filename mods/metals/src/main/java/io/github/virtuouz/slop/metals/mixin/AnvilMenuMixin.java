package io.github.virtuouz.slop.metals.mixin;

import io.github.virtuouz.slop.metals.impl.anvil.ShapingMenu;
import io.github.virtuouz.slop.metals.impl.anvil.Smithing;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player's game doesn't know which anvil a menu is for. One more number tells it. */
@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu implements ShapingMenu {
    // Looking for a fire reads many blocks, so only twice a second.
    @Unique private static final int LOOK = 10;

    @Unique private DataSlot slop_metals$place;

    private AnvilMenuMixin(
            @Nullable MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Inject(
            method =
                    "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void slop_metals$tellThePlace(
            int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo info) {
        slop_metals$place =
                addDataSlot(
                        new DataSlot() {
                            private int known;
                            private int asked = -LOOK;

                            @Override
                            public int get() {
                                if (player.tickCount - asked >= LOOK || player.tickCount < asked) {
                                    asked = player.tickCount;
                                    known = access.evaluate(Smithing::place, known);
                                }
                                return known;
                            }

                            @Override
                            public void set(int value) {
                                known = value;
                            }
                        });
    }

    @Override
    public int slop_metals$anvil() {
        return slop_metals$place.get();
    }

    @Override
    public Optional<BlockPos> slop_metals$at() {
        return access.evaluate((level, pos) -> pos.immutable());
    }
}
