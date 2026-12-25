package io.github.virtuouz.slop.mobaffixes.mob;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.SizeSettings;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * How large a mob of a tier is. The scale attribute does it, so players without the mod see it too.
 * A hitbox of its own is only known to the server: see {@link HitProxy}.
 */
public final class Sizes {
    private static final ResourceLocation SIZE = SlopMobAffixes.id("tier_size");
    private static final double GIANT_HEIGHT = 2.5;
    private static final int NUDGE = 4;
    // The search of a miniboss that may not break blocks.
    private static final int AROUND = 24;
    private static final int UP_AND_DOWN = 8;
    private static final int TRIES = 64;
    // No natural spawn is closer to a player than this.
    private static final int UNSEEN = 24;

    /** Saved, so that a loaded mob has its box before it ticks. */
    private static final AttachmentType<Double> WIDTH =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("width"), Codec.DOUBLE);

    private static final AttachmentType<Double> HEIGHT =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("height"), Codec.DOUBLE);

    /** Gives one mob another size than the config's, for tests. */
    private static final AttachmentType<SizeSettings> PINNED =
            AttachmentRegistry.create(SlopMobAffixes.id("pinned_size"));

    private Sizes() {}

    static SizeSettings of(Mob mob, Tier tier) {
        SizeSettings pinned = mob.getAttached(PINNED);
        if (pinned != null) {
            return pinned;
        }
        return tier == Tier.NONE ? SizeSettings.VANILLA : configured(AffixedMobs.typeOf(mob), tier);
    }

    private static SizeSettings configured(ResourceLocation mob, Tier tier) {
        Map<String, Map<Tier, SizeSettings>> sizes = SlopMobAffixes.CONFIG.get().sizes().mobs();
        Map<Tier, SizeSettings> own = sizes.get(mob.toString());
        return (own != null ? own : sizes.get(SizeSettings.OTHERS)).get(tier);
    }

    /** How tall a grown mob of this kind and tier is, in blocks. */
    static double tall(EntityType<?> type, Tier tier) {
        SizeSettings size = configured(EntityType.getKey(type), tier);
        return size.height() > 0 ? size.height() : type.getDimensions().height() * size.scale();
    }

    /** Whether a mob that isn't in the world yet has room for its tier's size where it is. */
    static boolean fits(Mob mob, Tier tier) {
        return free(mob, box(mob, tier));
    }

    /** The hitbox's own width in blocks, or 0 while it has none. */
    public static double width(Mob mob) {
        Double width = mob.getAttached(WIDTH);
        return width == null ? 0 : width;
    }

    /** The hitbox's own height in blocks, or 0 while it has none. */
    public static double height(Mob mob) {
        Double height = mob.getAttached(HEIGHT);
        return height == null ? 0 : height;
    }

    /** Gives it this size from now on, whatever the config says. For tests. */
    public static void pin(Mob mob, double scale, double width, double height) {
        SizeSettings size = new SizeSettings(scale, width, height);
        mob.setAttached(PINNED, size);
        set(mob, size);
    }

    /** Whether a test gave it its size. */
    public static boolean isPinned(Mob mob) {
        return mob.hasAttached(PINNED);
    }

    /** Takes its own hitbox away, to make it like a mob of an older version in tests. */
    public static void forget(Mob mob) {
        mob.removeAttached(WIDTH);
        mob.removeAttached(HEIGHT);
        mob.refreshDimensions();
    }

    /** For a mob that isn't in the world yet. One without room for its size grows later. */
    static void apply(Mob mob, Tier tier) {
        SizeSettings size = of(mob, tier);
        if (!has(mob, size) && free(mob, box(mob, size, mob.position()))) {
            set(mob, size);
        }
    }

    /** Gives it its tier's size whether there is room or not. */
    static void force(Mob mob, Tier tier) {
        set(mob, of(mob, tier));
    }

    /** The box it would have at this tier, where it is. */
    static AABB box(Mob mob, Tier tier) {
        return box(mob, of(mob, tier), mob.position());
    }

    /** Whether everything it needs to look at to take this tier's size is loaded. */
    static boolean loaded(Mob mob, Tier tier) {
        return loaded(mob.level(), box(mob, tier).inflate(2, 0, 2));
    }

    /**
     * Brings a mob in the world up to its size, such as one saved by an older version or one that
     * had no room. It steps aside to find room. A miniboss that finds none breaks out, unless that
     * is turned off, and the rest stay as they are.
     */
    public static void grow(Mob mob) {
        SizeSettings size = of(mob, AffixedMobs.get(mob).tier());
        if (has(mob, size) || mob.isPassenger()) {
            return;
        }
        Vec3 spot = roomFor(mob, size);
        if (spot != null) {
            if (!spot.equals(mob.position())) {
                mob.teleportTo(spot.x, spot.y, spot.z);
            }
            set(mob, size);
        } else if (mob.level() instanceof ServerLevel level
                && loaded(level, box(mob, size, mob.position()).inflate(2, 0, 2))) {
            AffixedMobs.breakOut(level, mob);
        }
    }

    /**
     * For a miniboss that may not break anything: moves it to where its tier's size fits, here or
     * nearby where it could have spawned by itself. False if there is no such place.
     */
    public static boolean settle(ServerLevel level, Mob mob, Tier tier) {
        SizeSettings size = of(mob, tier);
        Vec3 spot = fit(mob, size, mob.position());
        if (spot != null) {
            if (!spot.equals(mob.position())) {
                mob.teleportTo(spot.x, spot.y, spot.z);
            }
            return true;
        }
        BlockPos origin = mob.blockPosition();
        RandomSource random = mob.getRandom();
        for (int i = 0; i < TRIES; i++) {
            int x = origin.getX() + random.nextIntBetweenInclusive(-AROUND, AROUND);
            int z = origin.getZ() + random.nextIntBetweenInclusive(-AROUND, AROUND);
            if (level.getChunkSource().getChunkNow(chunk(x), chunk(z)) == null) {
                continue;
            }
            BlockPos ground = ground(level, new BlockPos(x, origin.getY(), z));
            if (ground != null && maySpawn(level, mob, ground)) {
                Vec3 there = fit(mob, size, Vec3.atBottomCenterOf(ground));
                if (there != null) {
                    mob.teleportTo(there.x, there.y, there.z);
                    return true;
                }
            }
        }
        return false;
    }

    /** The place to stand in this column that is closest to the height of the given one. */
    @Nullable
    private static BlockPos ground(ServerLevel level, BlockPos start) {
        for (int i = 0; i <= 2 * UP_AND_DOWN; i++) {
            BlockPos pos = start.above(i % 2 == 0 ? -(i / 2) : (i + 1) / 2);
            if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    /** The mob's own spawning rules, and nobody close enough to see it come from nothing. */
    private static boolean maySpawn(ServerLevel level, Mob mob, BlockPos pos) {
        return SpawnPlacements.isSpawnPositionOk(mob.getType(), level, pos)
                && SpawnPlacements.checkSpawnRules(
                        mob.getType(), level, MobSpawnType.NATURAL, pos, mob.getRandom())
                && level.getNearestPlayer(
                                pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, UNSEEN, false)
                        == null;
    }

    /**
     * Where it would stand at this spot with its size, or null. Ground that rises by one block
     * around it or under part of it is no obstacle, as it walks up such steps anyway.
     */
    @Nullable
    private static Vec3 fit(Mob mob, SizeSettings size, Vec3 at) {
        for (int lift = 0; lift <= 1; lift++) {
            Vec3 spot = at.add(0, lift, 0);
            AABB body = box(mob, size, spot);
            // A block of space around it, above the height of a step.
            AABB around = body.inflate(1, 0, 1).setMaxY(body.maxY + 1).setMinY(at.y + 1);
            if (free(mob, body) && free(mob, around)) {
                return spot;
            }
        }
        return null;
    }

    @Nullable
    private static Vec3 roomFor(Mob mob, SizeSettings size) {
        Vec3 here = mob.position();
        for (int out = 0; out <= NUDGE; out++) {
            for (int up = 0; up <= NUDGE; up++) {
                for (int x = -out; x <= out; x++) {
                    for (int z = -out; z <= out; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) != out) {
                            continue;
                        }
                        Vec3 spot = here.add(x, up, z);
                        // Not through a wall into the next room.
                        if (free(mob, box(mob, size, spot))
                                && (spot.equals(here) || sees(mob, spot))) {
                            return spot;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean sees(Mob mob, Vec3 spot) {
        Vec3 from = mob.position().add(0, 0.5, 0);
        ClipContext line =
                new ClipContext(
                        from,
                        spot.add(0, 0.5, 0),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        mob);
        return mob.level().clip(line).getType() == HitResult.Type.MISS;
    }

    private static AABB box(Mob mob, SizeSettings size, Vec3 at) {
        EntityDimensions vanilla = mob.getType().getDimensions();
        double age = mob.getAgeScale();
        double width = size.width() > 0 ? size.width() * age : vanilla.width() * age * size.scale();
        double height =
                size.height() > 0 ? size.height() * age : vanilla.height() * age * size.scale();
        double half = width / 2;
        return new AABB(at.x - half, at.y, at.z - half, at.x + half, at.y + height, at.z + half);
    }

    private static boolean loaded(Level level, AABB box) {
        for (int x = chunk(box.minX); x <= chunk(box.maxX); x++) {
            for (int z = chunk(box.minZ); z <= chunk(box.maxZ); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Nothing in the box that would stop a giant: snow layers don't, nor do leaves that it can
     * trample. Unloaded places don't count as free, and aren't loaded to find out.
     */
    private static boolean free(Mob mob, AABB box) {
        AABB inside = box.deflate(0.001);
        Level level = mob.level();
        if (!loaded(level, inside) || !level.getWorldBorder().isWithinBounds(inside)) {
            return false;
        }
        boolean tramples =
                SlopMobAffixes.CONFIG.get().giants().trample()
                        && level instanceof ServerLevel server
                        && server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        VoxelShape space = Shapes.create(inside);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        BlockPos.containing(inside.minX, inside.minY, inside.minZ),
                        BlockPos.containing(inside.maxX, inside.maxY, inside.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.SNOW) || tramples && state.is(BlockTags.LEAVES)) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()
                    && Shapes.joinIsNotEmpty(
                            shape.move(pos.getX(), pos.getY(), pos.getZ()), space, BooleanOp.AND)) {
                return false;
            }
        }
        return true;
    }

    private static int chunk(double coordinate) {
        return SectionPos.blockToSectionCoord(coordinate);
    }

    private static boolean has(Mob mob, SizeSettings size) {
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale == null) {
            return true;
        }
        AttributeModifier current = scale.getModifier(SIZE);
        double amount = current == null ? 0 : current.amount();
        return Math.abs(amount - (size.scale() - 1)) < 1.0E-6
                && width(mob) == size.width()
                && height(mob) == size.height();
    }

    private static void set(Mob mob, SizeSettings size) {
        mob.setAttached(WIDTH, size.width() > 0 ? size.width() : null);
        mob.setAttached(HEIGHT, size.height() > 0 ? size.height() : null);
        modify(mob, Attributes.SCALE, size.scale() - 1, Operation.ADD_MULTIPLIED_TOTAL);
        // Bigger mobs have longer legs to land on.
        modify(
                mob,
                Attributes.SAFE_FALL_DISTANCE,
                Math.max(0, size.scale() - 1),
                Operation.ADD_MULTIPLIED_TOTAL);
        mob.refreshDimensions();
        // Tall or wide: either way it is too large to hop up every block.
        double largest = Math.max(mob.getBbHeight(), mob.getBbWidth());
        AttributeInstance step = mob.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            double wanted = SlopMobAffixes.CONFIG.get().giants().stepHeight();
            double more = largest > GIANT_HEIGHT ? Math.max(0, wanted - step.getBaseValue()) : 0;
            modify(mob, Attributes.STEP_HEIGHT, more, Operation.ADD_VALUE);
        }
    }

    private static void modify(
            Mob mob, Holder<Attribute> attribute, double amount, Operation operation) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0) {
            instance.removeModifier(SIZE);
        } else {
            instance.addOrReplacePermanentModifier(new AttributeModifier(SIZE, amount, operation));
        }
    }
}
