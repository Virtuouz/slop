package io.github.virtuouz.slop.mobaffixes.mob;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.SizeSettings;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How large a mob of a tier is. The scale attribute does it, so players without the mod see it too.
 * A hitbox of its own is only known to the server: see {@link HitProxy}.
 */
public final class Sizes {
    private static final ResourceLocation SIZE = SlopMobAffixes.id("tier_size");
    private static final double GIANT_HEIGHT = 2.5;
    private static final int NUDGE = 4;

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
        if (tier == Tier.NONE) {
            return SizeSettings.VANILLA;
        }
        Map<String, Map<Tier, SizeSettings>> sizes = SlopMobAffixes.CONFIG.get().sizes();
        Map<Tier, SizeSettings> own = sizes.get(AffixedMobs.typeOf(mob).toString());
        return (own != null ? own : sizes.get(SizeSettings.OTHERS)).get(tier);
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

    /**
     * Brings a mob in the world up to its size, such as one saved by an older version or one that
     * had no room. It steps aside to find room, and stays as it is while there is none.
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
        }
    }

    /** Whether a mob of this tier fits where it is, with a block of space around it. */
    static boolean hasRoom(Mob mob, Tier tier) {
        AABB box = box(mob, of(mob, tier), mob.position()).inflate(1, 0, 1);
        return free(mob, box.setMaxY(box.maxY + 1));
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

    /** Nothing in the box. Unloaded places don't count as free, and aren't loaded to find out. */
    private static boolean free(Mob mob, AABB box) {
        AABB inside = box.deflate(0.001);
        for (double x : new double[] {inside.minX, inside.maxX}) {
            for (double z : new double[] {inside.minZ, inside.maxZ}) {
                if (mob.level().getChunkSource().getChunkNow(chunk(x), chunk(z)) == null) {
                    return false;
                }
            }
        }
        return mob.level().noCollision(mob, inside);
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
