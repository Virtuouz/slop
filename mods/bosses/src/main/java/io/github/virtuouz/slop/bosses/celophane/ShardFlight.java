package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The used shard goes back to the sky: it rises over the exit portal, turns, and flies to where the
 * sky then cracks. Only for show, and not saved.
 */
final class ShardFlight extends Display.ItemDisplay {
    /** Until the scenes crack the sky. */
    static final int TICKS = 80;

    private static final int RISE_TICKS = 40;
    private static final double RISE = 3.5;
    // Large enough to be followed to the sky.
    private static final float SIZE = 3.5F;
    private static final double FAR = 90;
    // Toward the scenes' crack: north, 40 degrees up.
    private static final Vec3 CRACK = Vec3.directionFromRotation(-40, 180);

    private final Vec3 from;
    private int age;

    private ShardFlight(Level level, Vec3 from) {
        super(EntityType.ITEM_DISPLAY, level);
        this.from = from;
    }

    static void start(ServerLevel level, ItemStack shard) {
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
        Vec3 from = Vec3.atBottomCenterOf(top).add(0, 0.8, 0);
        ShardFlight flight = new ShardFlight(level, from);
        flight.setPos(from);
        flight.setItemStack(shard);
        flight.setTransformation(
                new Transformation(null, null, new Vector3f(SIZE, SIZE, SIZE), null));
        flight.setBrightnessOverride(Brightness.FULL_BRIGHT);
        flight.setPosRotInterpolationDuration(2);
        flight.setViewRange(8);
        level.addFreshEntity(flight);
        level.playSound(
                null,
                from.x,
                from.y,
                from.z,
                SoundEvents.BEACON_ACTIVATE,
                SoundSource.HOSTILE,
                4,
                0.6F);
    }

    /** Where it is after this many ticks. */
    private Vec3 at(int ticks) {
        double rise = Math.min(1, ticks / (double) RISE_TICKS);
        double fly = Math.max(0, (ticks - RISE_TICKS) / (double) (TICKS - RISE_TICKS));
        return from.add(0, RISE * rise * (2 - rise), 0).add(CRACK.scale(FAR * fly * fly * fly));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (++age > TICKS) {
            discard();
            return;
        }
        Vec3 before = position();
        Vec3 now = at(age);
        setPos(now);
        // Faster and faster.
        setYRot((float) (age * 6 + age * age * 0.15) % 360);
        int sparks = Math.clamp((int) (now.distanceTo(before) * 2), 1, 8);
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < sparks; i++) {
                Vec3 at = before.lerp(now, i / (double) sparks);
                level.sendParticles(
                        player,
                        ParticleTypes.END_ROD,
                        true,
                        at.x,
                        at.y,
                        at.z,
                        1,
                        0.15,
                        0.15,
                        0.15,
                        0.01);
            }
        }
        if (age == RISE_TICKS) {
            level.playSound(
                    null,
                    now.x,
                    now.y,
                    now.z,
                    SoundEvents.AMETHYST_CLUSTER_BREAK,
                    SoundSource.HOSTILE,
                    4,
                    0.5F);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
