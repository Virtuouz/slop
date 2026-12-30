package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beast.BeastBehavior;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One encounter's player-built obstacles. Never serialized or reconstructed from terrain. */
public final class Barricade {
    public record Placement(BlockPos pos, UUID builder) {}

    public interface Watched {
        void slop_bosses$watch(Placement placement);

        boolean slop_bosses$current(Placement placement);
    }

    private static final TagKey<Block> PROTECTED =
            TagKey.create(Registries.BLOCK, SlopBosses.id("protected"));
    private static final int LIMIT = 512;
    private static final int WARNING = 20;
    private final Map<BlockPos, Placement> placed = new LinkedHashMap<>();
    private List<Placement> marked = List.of();
    private int left;

    public static void placed(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        Placement placement = new Placement(pos, player.getUUID());
        boolean tracked = false;
        for (Entity entity : ((LargeEntities) level).slop_bosses$large()) {
            if (entity instanceof Boss boss
                    && boss.fight().engaged()
                    && boss.isAlive()
                    && boss.terrain().mobile(boss)
                    && inside(boss, pos)) {
                var blocks = boss.terrain().wall.placed;
                blocks.remove(pos);
                blocks.put(pos, placement);
                if (blocks.size() > LIMIT) blocks.remove(blocks.keySet().iterator().next());
                tracked = true;
            }
        }
        if (tracked) ((Watched) level.getChunkAt(pos)).slop_bosses$watch(placement);
    }

    private static boolean inside(Boss boss, BlockPos pos) {
        Vec3 home = boss.home();
        double range = boss.settings().calmRange();
        return home != null && home.distanceToSqr(pos.getCenter()) <= range * range;
    }

    void forget() {
        placed.clear();
        cancel();
    }

    void cancel() {
        marked = List.of();
        left = 0;
    }

    boolean tracked() {
        return !placed.isEmpty();
    }

    boolean busy() {
        return left > 0;
    }

    private static boolean enabled(Boss boss) {
        return BossConfig.get().breakOut()
                && boss.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private boolean allowed(Boss boss, Placement placement) {
        ServerLevel level = (ServerLevel) boss.level();
        BlockPos p = placement.pos();
        if (placed.get(p) != placement
                || !inside(boss, p)
                || !level.isLoaded(p)
                || !((Watched) level.getChunkAt(p)).slop_bosses$current(placement)) return false;
        var state = level.getBlockState(p);
        if (state.hasBlockEntity()
                || state.getDestroySpeed(level, p) < 0
                || state.is(BlockTags.WITHER_IMMUNE)
                || state.is(PROTECTED)
                || !state.isCollisionShapeFullBlock(level, p)) return false;
        // Even an operator cannot authorize damage inside protected spawn.
        int radius = level.getServer().getSpawnProtectionRadius();
        if (level.getServer().isDedicatedServer()
                && level.dimension() == net.minecraft.world.level.Level.OVERWORLD
                && radius > 0
                && !level.getServer().getPlayerList().getOps().isEmpty()) {
            BlockPos spawn = level.getSharedSpawnPos();
            if (Math.abs(spawn.getX() - p.getX()) <= radius
                    && Math.abs(spawn.getZ() - p.getZ()) <= radius) return false;
        }
        ServerPlayer builder = level.getServer().getPlayerList().getPlayer(placement.builder());
        return builder != null && level.mayInteract(builder, p) && boss.mayInteract(level, p);
    }

    private static BlockHitResult ray(Boss boss, Vec3 from, Vec3 to) {
        return boss.level()
                .clip(
                        new ClipContext(
                                from,
                                to,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                boss));
    }

    /** Aim horizontally at the first wall. A pillar under a higher target isn't a wall. */
    private List<Placement> opening(Boss boss, LivingEntity target) {
        if (placed.isEmpty() || !enabled(boss) || boss.isInWater()) return List.of();
        Vec3 from = boss.position().add(0, 1.25, 0);
        Vec3 to = new Vec3(target.getX(), from.y, target.getZ());
        BlockHitResult hit = ray(boss, from, to);
        if (hit.getType() != HitResult.Type.BLOCK
                || hit.getLocation().distanceTo(from) > 4 + boss.getBbWidth() / 2) return List.of();
        Direction side = hit.getDirection();
        if (!side.getAxis().isHorizontal()) return List.of();
        BlockPos center = hit.getBlockPos();
        if (target.getY() > boss.getY() + 0.8
                && target.position().subtract(center.getCenter()).horizontalDistance() < 1.5)
            return List.of();
        List<Placement> cut = new ArrayList<>();
        int width = Math.max(1, (int) Math.ceil(boss.getBbWidth() / 2));
        int height = Math.max(3, (int) Math.ceil(boss.getBbHeight() + 0.5));
        for (int i = -width; i <= width; i++)
            for (int y = 0; y < height; y++) {
                BlockPos p = center.relative(side.getClockWise(), i).atY(boss.getBlockY() + y);
                Placement block = placed.get(p);
                if (block != null
                        && allowed(boss, block)
                        && ray(boss, from, p.getCenter().relative(side, 0.501)).getType()
                                == HitResult.Type.MISS) cut.add(block);
            }
        return cut;
    }

    boolean begin(Boss boss, LivingEntity target) {
        marked = opening(boss, target);
        if (marked.isEmpty()) return false;
        left = WARNING;
        boss.getNavigation().stop();
        boss.playSound(SoundEvents.ANVIL_LAND, 1, 0.6F);
        if (boss.behavior() instanceof Bula) boss.play("gaze_open", WARNING + 5);
        else
            boss.play(
                    boss.behavior() instanceof BeastBehavior ? "swipe_both" : "fight_first",
                    WARNING + 8,
                    0.7F);
        warn(boss);
        return true;
    }

    private void warn(Boss boss) {
        for (Placement block : marked) {
            Vec3 at = block.pos().getCenter();
            ((ServerLevel) boss.level())
                    .sendParticles(
                            ParticleTypes.FLAME, at.x, at.y, at.z, 5, 0.38, 0.38, 0.38, 0.01);
        }
    }

    void tick(Boss boss, LivingEntity target) {
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setZza(0);
        if (--left > 0) {
            if (left % 4 == 0) warn(boss);
            return;
        }
        List<Placement> now = opening(boss, target);
        List<Vec3> shards = new ArrayList<>();
        ServerLevel level = (ServerLevel) boss.level();
        for (Placement block : marked) {
            BlockPos pos = block.pos();
            if (!now.contains(block) || !allowed(boss, block)) continue;
            var drop = level.getBlockState(pos).getBlock().asItem().getDefaultInstance();
            if (level.destroyBlock(pos, false, boss)) {
                Block.popResource(level, pos, drop);
                shards.add(pos.getCenter());
            }
        }
        cancel();
        if (shards.isEmpty()) return;
        boss.playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.65F);
        for (LivingEntity victim :
                level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(10))) {
            if (victim == boss || !victim.isAlive()) continue;
            Vec3 at = victim.getBoundingBox().getCenter();
            for (Vec3 shard : shards) {
                if (shard.distanceToSqr(at) > 4
                        || ray(boss, shard, at).getType() != HitResult.Type.MISS) continue;
                if (victim.hurt(boss.damageSources().mobAttack(boss), 6)) {
                    victim.knockback(1, boss.getX() - at.x, boss.getZ() - at.z);
                    victim.hurtMarked = true;
                }
                break;
            }
        }
    }
}
