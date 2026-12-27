package io.github.virtuouz.slop.bosses.beast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * All orbs of one volley, worked out from a few numbers. The server hurts by it and a player's game
 * draws it, so that no message is needed for each orb. Whatever is solid stops an orb where it is.
 *
 * @param from out of which they fly, over the middle of the ring that is safe
 * @param eye how far that ring reaches
 * @param splash how far each of them does when it lands
 * @param rings of orbs, one outside the other
 * @param spacing blocks from one orb to the next, and from ring to ring
 * @param flight ticks that the farthest take
 * @param aimed places that one orb each is thrown at
 */
public record Orbs(
        Vec3 from,
        double eye,
        double splash,
        int rings,
        double spacing,
        int flight,
        long seed,
        List<Vec3> aimed) {
    /** One of them. It lands after so many ticks. */
    public record Orb(Vec3 from, Vec3 to, int ticks, double arch, boolean aimed) {
        /** Where it is at a share of its flight. */
        public Vec3 at(double share) {
            double s = Math.clamp(share, 0, 1);
            return from.lerp(to, s).add(0, arch * 4 * s * (1 - s), 0);
        }
    }

    // How high over the ground at her feet they come out of her.
    private static final double OUT = 2.6;
    private static final int PIECES = 8;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("eye", eye);
        tag.putDouble("splash", splash);
        tag.putInt("rings", rings);
        tag.putDouble("spacing", spacing);
        tag.putInt("flight", flight);
        tag.putLong("seed", seed);
        ListTag list = new ListTag();
        for (Vec3 one : aimed) {
            CompoundTag place = new CompoundTag();
            // From her, as places far from the middle of the world need more than a float.
            place.putDouble("x", one.x - from.x);
            place.putDouble("y", one.y - from.y);
            place.putDouble("z", one.z - from.z);
            list.add(place);
        }
        tag.put("aimed", list);
        return tag;
    }

    public static Orbs load(CompoundTag tag, Vec3 from) {
        List<Vec3> aimed = new ArrayList<>();
        for (Tag each : tag.getList("aimed", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) each;
            aimed.add(from.add(one.getDouble("x"), one.getDouble("y"), one.getDouble("z")));
        }
        return new Orbs(
                from,
                tag.getDouble("eye"),
                tag.getDouble("splash"),
                tag.getInt("rings"),
                tag.getDouble("spacing"),
                tag.getInt("flight"),
                tag.getLong("seed"),
                aimed);
    }

    /** How far out the orbs of a ring land. The first ring's splashes end at the safe one. */
    double radius(int ring) {
        return eye + splash + 0.2 + ring * spacing;
    }

    /** All of them, as they fly over this land. */
    public List<Orb> fly(Level level) {
        List<Orb> orbs = new ArrayList<>();
        Random random = new Random(seed);
        for (int ring = 0; ring < rings; ring++) {
            double radius = radius(ring);
            int count = Math.max(4, (int) Math.round(Math.PI * 2 * radius / spacing));
            double turn = random.nextDouble();
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2 * (i + turn) / count;
                Vec3 out = new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                Vec3 to = Ground.surface(level, from.x + out.x, from.z + out.z, from.y);
                orbs.add(orb(level, to, radius, false));
            }
        }
        for (Vec3 one : aimed) {
            orbs.add(orb(level, one, one.subtract(from).horizontalDistance(), true));
        }
        return orbs;
    }

    private Orb orb(Level level, Vec3 to, double far, boolean isAimed) {
        Vec3 start = from.add(0, OUT, 0);
        // Those that land near do so first: the blast is seen to run outward.
        double most = Math.max(far, radius(Math.max(0, rings - 1)));
        int ticks = isAimed ? flight : Math.max(6, Mth.ceil(flight * (0.5 + 0.5 * far / most)));
        double arch = 1.5 + far * 0.12;
        Orb whole = new Orb(start, to.add(0, 0.1, 0), ticks, arch, isAimed);
        Vec3 before = start;
        for (int i = 1; i <= PIECES; i++) {
            Vec3 next = whole.at((double) i / PIECES);
            BlockHitResult wall =
                    level.clip(
                            new ClipContext(
                                    before,
                                    next,
                                    ClipContext.Block.COLLIDER,
                                    ClipContext.Fluid.NONE,
                                    CollisionContext.empty()));
            if (wall.getType() != HitResult.Type.MISS) {
                Vec3 end = wall.getLocation().lerp(before, 0.05);
                int then = Math.max(2, ticks * i / PIECES);
                return new Orb(start, end, then, arch * i / PIECES, isAimed);
            }
            before = next;
        }
        return whole;
    }
}
