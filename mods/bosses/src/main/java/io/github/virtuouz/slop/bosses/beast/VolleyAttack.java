package io.github.virtuouz.slop.bosses.beast;

import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.count;
import static io.github.virtuouz.slop.bosses.beast.BeastNumbers.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.Pass;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She goes away through a pool, rises at a distance and folds in on herself. Around her a ring lies
 * on the ground: in there the orbs fly over everyone's head. So the answer is to run to her, and
 * who is there strikes first when she is weak afterwards. Outside, each orb's splash is marked
 * while it flies, and whatever is solid stops it.
 */
final class VolleyAttack extends BeastAttack<VolleyAttack.Numbers> {
    /**
     * Distances are in blocks.
     *
     * @param minDistance she rises at least this far from her prey
     * @param maxDistance and at most this far
     * @param awaySeconds the pool is on its way
     * @param gatherSeconds from when she stands until the orbs fly
     * @param eye how far the ring around her reaches in which nobody is hurt
     * @param rings of orbs around it
     * @param spacing blocks from one orb to the next, and from ring to ring
     * @param flightSeconds what the farthest orbs take
     * @param weakSeconds how long she is weak afterwards
     */
    record Numbers(
            double minDistance,
            double maxDistance,
            double awaySeconds,
            double gatherSeconds,
            double eye,
            int rings,
            double spacing,
            double splash,
            double flightSeconds,
            double damage,
            double weakSeconds) {
        static final Numbers USUAL = new Numbers(8, 11, 0.8, 1.6, 3.5, 5, 3.8, 1.6, 1.1, 24, 6);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("min_distance", 0, 64, USUAL.minDistance)
                                                .forGetter(Numbers::minDistance),
                                        number("max_distance", 0, 64, USUAL.maxDistance)
                                                .forGetter(Numbers::maxDistance),
                                        number("away_seconds", 0.1, 10, USUAL.awaySeconds)
                                                .forGetter(Numbers::awaySeconds),
                                        number("gather_seconds", 1.2, 10, USUAL.gatherSeconds)
                                                .forGetter(Numbers::gatherSeconds),
                                        number("eye", 1, 16, USUAL.eye).forGetter(Numbers::eye),
                                        count("rings", 0, 10, USUAL.rings)
                                                .forGetter(Numbers::rings),
                                        number("spacing", 1, 16, USUAL.spacing)
                                                .forGetter(Numbers::spacing),
                                        number("splash", 0.2, 8, USUAL.splash)
                                                .forGetter(Numbers::splash),
                                        number("flight_seconds", 0.4, 10, USUAL.flightSeconds)
                                                .forGetter(Numbers::flightSeconds),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("weak_seconds", 0, 600, USUAL.weakSeconds)
                                                .forGetter(Numbers::weakSeconds))
                                .apply(i, Numbers::new));
    }

    private static final double POOL = 1.7;
    private static final int ANGLES = 16;
    // Longer than she opens up after the orbs are out.
    private static final int OPEN = 20;

    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private int leaves;
    private int arrives;
    @Nullable private AttackEffect ring;
    private final long seed = boss.getRandom().nextLong();
    private boolean out;

    VolleyAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        LivingEntity target = target();
        if (target == null) {
            return false;
        }
        dive(POOL * boss.getScale());
        leaves = tick + BeastClips.DIVE_TICKS;
        arrives = leaves + Math.max(1, ticks(settings.awaySeconds()));
        at(
                leaves,
                () -> {
                    LivingEntity prey = target();
                    from = boss.position();
                    Vec3 place = prey == null ? null : place(prey);
                    to = place == null ? safe : place;
                });
        at(arrives, this::rise);
        return true;
    }

    /** At a distance from her prey, in sight, and rather near where the fight began. */
    @Nullable
    private Vec3 place(LivingEntity prey) {
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        double far =
                settings.minDistance()
                        + boss.getRandom().nextDouble()
                                * Math.max(0, settings.maxDistance() - settings.minDistance());
        double first = boss.getRandom().nextDouble() * Math.PI * 2;
        Vec3 best = null;
        for (int i = 0; i < ANGLES; i++) {
            double angle = first + Math.PI * 2 * i / ANGLES;
            Vec3 place =
                    Ground.stand(
                            boss,
                            prey.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far),
                            prey);
            if (place != null
                    && (best == null || place.distanceToSqr(home) < best.distanceToSqr(home))) {
                best = place;
            }
        }
        return best;
    }

    @Override
    protected void act() {
        if (tick > leaves && tick < arrives) {
            double share = (double) (tick - leaves) / (arrives - leaves);
            Vec3 way = from.lerp(to, share);
            drift(Ground.surface(level, way.x, way.z, way.y));
        } else if (!boss.isGone()) {
            BeastBehavior.halt(boss);
        }
    }

    private void rise() {
        LivingEntity target = target();
        drift(to);
        pool.stage(PoolStage.RISE);
        sound(to, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5F);
        surface(
                to,
                target == null ? boss.getYRot() : BeastBehavior.yaw(target.position().subtract(to)),
                BeastClips.RISE);
        closePool(tick + BeastClips.RISE.ticks());
        at(tick + BeastClips.RISE.ticks(), this::gather);
        // The ring is there as soon as she is, so that there is time to get to it.
        int fires = tick + BeastClips.RISE.ticks() + ticks(settings.gatherSeconds());
        ring =
                show(
                        BeastAttacks.VOLLEY,
                        to,
                        fires - tick + ticks(settings.flightSeconds()) + OPEN,
                        orbs(List.of()).save());
        at(fires, this::fire);
    }

    private void gather() {
        cue(tick + ticks(settings.gatherSeconds())).clip(BeastClips.VOLLEY);
        sound(boss.position(), SoundEvents.WARDEN_SONIC_CHARGE, 3, 0.7F);
    }

    private Orbs orbs(List<Vec3> aimed) {
        double scale = boss.getScale();
        return new Orbs(
                to,
                settings.eye() * scale,
                settings.splash(),
                settings.rings(),
                settings.spacing(),
                ticks(settings.flightSeconds()),
                seed,
                aimed);
    }

    private void fire() {
        out = true;
        List<Vec3> aimed = new ArrayList<>();
        for (LivingEntity one : everyone()) {
            if (!inEye(one) && one.distanceToSqr(to) < 48 * 48) {
                aimed.add(one.position());
            }
        }
        Orbs orbs = orbs(aimed);
        ring.reshape(orbs.save());
        ring.stage(1);
        boss.shake(0.8F, 12);
        sound(to, SoundEvents.WARDEN_SONIC_BOOM, 2.5F, 0.7F);
        sound(to, SoundEvents.FIRECHARGE_USE, 3, 0.5F);
        Pass once = new Pass();
        int last = 0;
        for (Orbs.Orb orb : orbs.fly(level)) {
            at(tick + orb.ticks(), () -> burst(orb, once));
            last = Math.max(last, orb.ticks());
        }
        at(
                tick + Math.max(last, OPEN) + 1,
                () -> {
                    boss.expose(ticks(settings.weakSeconds()));
                    finish();
                });
    }

    private boolean inEye(LivingEntity one) {
        return one.position().subtract(to).horizontalDistance() <= settings.eye() * boss.getScale();
    }

    private void burst(Orbs.Orb orb, Pass once) {
        double splash = settings.splash();
        Vec3 heart = orb.to().add(0, 0.4, 0);
        for (LivingEntity one : victims(new AABB(orb.to(), orb.to()).inflate(splash))) {
            AABB body = one.getBoundingBox();
            Vec3 nearest =
                    new Vec3(
                            Math.clamp(orb.to().x, body.minX, body.maxX),
                            Math.clamp(orb.to().y, body.minY, body.maxY),
                            Math.clamp(orb.to().z, body.minZ, body.maxZ));
            if (nearest.distanceTo(orb.to()) <= splash
                    && !inEye(one)
                    && Ground.open(level, heart, body.getCenter())
                    && once.hits(one, tick)) {
                hurt(one, BeastAttacks.ORB, settings.damage(), null);
            }
        }
        if (orb.aimed() || boss.getRandom().nextInt(6) == 0) {
            sound(orb.to(), SoundEvents.FIRECHARGE_USE, 1, 0.8F);
        }
    }

    // Once the orbs are out they fly on, whatever becomes of her.
    @Override
    protected boolean survives(Ending ending) {
        return ending == Ending.VANISHED || out;
    }
}
