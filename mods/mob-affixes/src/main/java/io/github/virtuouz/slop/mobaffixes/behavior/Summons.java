package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Mobs that a keyword calls. They remember their caller, so limits hold after a reload. */
public final class Summons {
    private static final int PLACE_ATTEMPTS = 10;
    private static final AttachmentType<UUID> CALLER =
            AttachmentRegistry.create(
                    SlopMobAffixes.id("caller"),
                    // Also copied when a called mob turns into another, such as a drowned.
                    builder -> builder.persistent(UUIDUtil.CODEC).copyOnDeath());
    private static final Set<Mob> LOADED = new LinkedHashSet<>();

    private Summons() {}

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(CALLER)) {
                LOADED.add(mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                LOADED.remove(mob);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
    }

    /** Who called it, or null. */
    @Nullable
    static UUID callerOf(Entity entity) {
        return entity.getAttached(CALLER);
    }

    /** The living mobs this one has called. */
    public static List<Mob> of(Mob caller) {
        return LOADED.stream()
                .filter(mob -> mob.isAlive() && caller.getUUID().equals(mob.getAttached(CALLER)))
                .toList();
    }

    /**
     * Calls mobs around the caller and sends them after its target. They roll keywords like any
     * other called mob, unless {@code setup} assigns some.
     *
     * @param max the most this caller may have alive at once
     * @param setup runs before each mob enters the world
     * @return the mobs that found room
     */
    public static <T extends Mob> List<T> call(
            Mob caller, EntityType<T> type, int count, int max, Consumer<T> setup) {
        ServerLevel level = (ServerLevel) caller.level();
        List<T> called = new ArrayList<>();
        int room = Math.min(count, max - of(caller).size());
        for (int i = 0; i < room; i++) {
            T mob = type.create(level);
            if (mob == null || !place(mob, caller)) {
                continue;
            }
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(mob.blockPosition()),
                    MobSpawnType.MOB_SUMMONED,
                    onFoot(mob));
            mob.setAttached(CALLER, caller.getUUID());
            setup.accept(mob);
            AffixedMobs.rollIfNew(mob, true);
            mob.setTarget(caller.getTarget());
            level.addFreshEntityWithPassengers(mob);
            Fx.particles(
                    level,
                    ParticleTypes.POOF,
                    mob.getX(),
                    mob.getY(0.5),
                    mob.getZ(),
                    12,
                    .3,
                    .4,
                    .3,
                    .02);
            called.add(mob);
        }
        return called;
    }

    /** A zombie that came as a chicken jockey would stay where its chicken is. */
    @Nullable
    private static SpawnGroupData onFoot(Mob mob) {
        return mob instanceof Zombie
                ? new Zombie.ZombieGroupData(Zombie.getSpawnAsBabyOdds(mob.getRandom()), false)
                : null;
    }

    /** Finds free ground within a few blocks, or uses the caller's own spot. */
    private static boolean place(Mob mob, Mob caller) {
        ServerLevel level = (ServerLevel) caller.level();
        // Around a giant's body, not inside it.
        int around = Math.max(3, (int) Math.ceil(caller.getBbWidth() / 2) + 2);
        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            BlockPos start =
                    caller.blockPosition()
                            .offset(
                                    caller.getRandom().nextIntBetweenInclusive(-around, around),
                                    2,
                                    caller.getRandom().nextIntBetweenInclusive(-around, around));
            for (BlockPos pos : BlockPos.betweenClosed(start.below(4), start)) {
                if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                        && fits(mob, Vec3.atBottomCenterOf(pos))
                        && !mob.getBoundingBox().intersects(caller.getBoundingBox())) {
                    return true;
                }
            }
        }
        return fits(mob, caller.position());
    }

    private static boolean fits(Mob mob, Vec3 pos) {
        mob.moveTo(pos.x, pos.y, pos.z, mob.getRandom().nextFloat() * 360, 0);
        return mob.level().noCollision(mob) && !mob.level().containsAnyLiquid(mob.getBoundingBox());
    }
}
