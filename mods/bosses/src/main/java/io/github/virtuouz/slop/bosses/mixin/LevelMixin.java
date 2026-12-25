package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Finds bosses and their parts however far their boxes reach. See {@link LargeEntities}. */
@Mixin(Level.class)
abstract class LevelMixin implements LargeEntities {
    @Unique private final Set<Entity> slop_bosses$large = new LinkedHashSet<>();

    @Override
    public Set<Entity> slop_bosses$large() {
        return slop_bosses$large;
    }

    @Inject(
            method =
                    "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"))
    private void slop_bosses$addLarge(
            @Nullable Entity except,
            AABB area,
            Predicate<? super Entity> predicate,
            CallbackInfoReturnable<List<Entity>> info) {
        if (slop_bosses$large.isEmpty()) {
            return;
        }
        Parts.LARGE.enter();
        try {
            List<Entity> found = info.getReturnValue();
            for (Entity entity : slop_bosses$large) {
                if (entity != except
                        && !entity.isRemoved()
                        && entity.getBoundingBox().intersects(area)
                        && !found.contains(entity)
                        && predicate.test(entity)) {
                    found.add(entity);
                }
            }
        } finally {
            Parts.LARGE.exit();
        }
    }

    // Asked for one type of entity, a part stands for its boss: a splash potion that reaches only a
    // hand has reached her.
    @Inject(
            method =
                    "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V",
            at = @At("TAIL"))
    private <T extends Entity> void slop_bosses$addLargeOfType(
            EntityTypeTest<Entity, T> type,
            AABB area,
            Predicate<? super T> predicate,
            List<? super T> output,
            int most,
            CallbackInfo info) {
        if (slop_bosses$large.isEmpty()) {
            return;
        }
        Parts.LARGE.enter();
        try {
            for (Entity entity : slop_bosses$large) {
                if (output.size() >= most) {
                    return;
                }
                if (entity.isRemoved() || !entity.getBoundingBox().intersects(area)) {
                    continue;
                }
                T match = type.tryCast(entity);
                if (match == null && entity instanceof BossPart part && part.boss() != null) {
                    match = type.tryCast(part.boss());
                }
                if (match != null && !output.contains(match) && predicate.test(match)) {
                    output.add(match);
                }
            }
        } finally {
            Parts.LARGE.exit();
        }
    }
}
