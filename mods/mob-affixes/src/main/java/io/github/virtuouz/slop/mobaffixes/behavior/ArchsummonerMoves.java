package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Archsummoner: a blood priest with a chained grimoire. His congregation wards him, and his
 * attacks are shapes with safe places in them rather than shots at someone.
 */
final class ArchsummonerMoves extends MoveSet {
    static final double SIZE = 1.25;

    private static final Fx.Theme BLOOD = Fx.BLOOD;
    private static final Fx.Theme IRON = new Fx.Theme(0x6E625C, 0x2A2220);
    private static final Fx.Theme PAPER = new Fx.Theme(0xE8DCB4, 0x8C7A58);

    private static final ParticleOptions PAPER_SCRAP =
            new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PAPER));

    // The evoker's own AI only flees or strolls, so it has to be told to come closer.
    // As long as the models' spawn animation.
    private static final int ARRIVAL_TICKS = 50;
    private static final int WALK_TICKS = 10;
    private static final double WALK_SPEED = 0.6;
    // The resistance lasts four times this, so it ends soon after the last mob dies.
    private static final int WARD_TICKS = 5;

    /** Set while an enraged one owes a fang ring rather than a line. */
    private static final AttachmentType<Boolean> RING_NEXT =
            AttachmentRegistry.create(SlopMobAffixes.id("archsummoner_ring_next"));

    ArchsummonerMoves() {
        super(
                SIZE,
                new Roar(),
                List.of(
                        new FangLine(),
                        new DarkCongregation(),
                        new IronHalo(),
                        new CrimsonVerdict(),
                        new GrimoirePages(),
                        new BloodSigil()));
        Paid.register();
    }

    @Override
    protected Exposure newExposure() {
        return new BloodPrice();
    }

    /** The Pontiff rises from his knees and the Sleeping God is let down on its threads. */
    @Override
    protected int arrivalTicks(Mob mob) {
        return ARRIVAL_TICKS;
    }

    @Override
    protected void arriving(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 at = mob.position();
        Fx.sound(level, at, SoundEvents.BELL_BLOCK, 3, 0.5);
        Fx.sound(level, at, SoundEvents.BELL_RESONATE, 2, 0.6);
        Fx.sound(level, at, SoundEvents.CHAIN_PLACE, 3, 0.5);
    }

    @Override
    public void tick(Mob mob, Values values) {
        super.tick(mob, values);
        if (Cooldowns.use(mob, "archsummoner.ward", WARD_TICKS)) {
            ward(mob, values);
        }
        LivingEntity target = mob.getTarget();
        if (!isAttacking(mob)
                && !isExposed(mob)
                && target != null
                && target.level() == mob.level()
                && Effects.canAffect(target)
                && (mob.distanceTo(target) > values.get("approach_range")
                        || !mob.hasLineOfSight(target))
                && Cooldowns.use(mob, "archsummoner.walk", WALK_TICKS)) {
            mob.getNavigation().moveTo(target, WALK_SPEED);
        }
    }

    /** While any he called still lives he is harder to hurt, and a red thread shows why. */
    private static void ward(Mob mob, Values values) {
        int resistance = values.whole("dark_congregation_resistance_level");
        List<Mob> servants = Summons.of(mob);
        if (resistance <= 0 || servants.isEmpty()) {
            return;
        }
        if (isUnprotected(mob)) {
            mob.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            return;
        }
        mob.addEffect(
                new MobEffectInstance(
                        MobEffects.DAMAGE_RESISTANCE,
                        WARD_TICKS * 4,
                        resistance - 1,
                        false,
                        false,
                        false));
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 heart = mob.getBoundingBox().getCenter();
        for (Mob servant : servants) {
            thread(level, heart, servant.getBoundingBox().getCenter(), 1);
        }
        Fx.ring(level, BLOOD.dust(0.8), heart, 0.9, 10, level.getGameTime() * 0.1);
    }

    /** A red thread of a ward, from the one it keeps safe to one who keeps it so. */
    static void thread(ServerLevel level, Vec3 heart, Vec3 other, double size) {
        Fx.line(level, BLOOD.dust(size), heart, other, 0.4);
        // A bright bead runs along the thread toward him.
        double along = level.getGameTime() % 20 / 20.0;
        Fx.dot(level, BLOOD.dust(1.6 * size), other.lerp(heart, along));
    }

    /**
     * Real fangs on this spot. They bite anything that isn't a raider, so none open under a
     * bystander.
     */
    @Nullable
    static EvokerFangs fangs(Mob mob, ServerLevel level, Vec3 at) {
        AABB jaws = new AABB(at, at).inflate(0.5, 0, 0.5).expandTowards(0, 1, 0);
        if (!level.getEntitiesOfClass(
                        LivingEntity.class,
                        jaws,
                        other ->
                                !(other instanceof Player)
                                        && !Foes.isFoe(mob, other)
                                        && !mob.isAlliedTo(other))
                .isEmpty()) {
            return null;
        }
        Vec3 way = at.subtract(mob.position());
        float yaw = (float) Mth.atan2(way.z, way.x);
        EvokerFangs fangs = new EvokerFangs(level, at.x, at.y, at.z, yaw, 0, mob);
        level.addFreshEntity(fangs);
        return fangs;
    }

    @Override
    public void onHurt(Mob mob, DamageSource source, Values values) {
        if (!isUnprotected(mob)
                && !Summons.of(mob).isEmpty()
                && values.whole("dark_congregation_resistance_level") > 0
                && Cooldowns.use(mob, "archsummoner.clink", WARD_TICKS * 2)) {
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 heart = mob.getBoundingBox().getCenter();
            Fx.burst(level, BLOOD.dust(1.8), heart, 25, 0.6, 0);
            Fx.sound(level, heart, SoundEvents.SHIELD_BLOCK, 1, 0.5);
        }
    }

    private static float yawOf(Vec3 way) {
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    private static void turnTo(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    /** Where the open grimoire floats while he reads from it. */
    private static Vec3 book(Mob mob) {
        return body(mob, new Vec3(1, 1.9, 0), new Vec3(0.57, 1.11, 0), new Vec3(0.16, 1.53, 0));
    }

    /**
     * A place on the body, ahead, up and to its right. The two boss tiers have models of their own,
     * where the same thing is elsewhere. The Sleeping God has no book: it casts from its breast.
     */
    private static Vec3 body(Mob mob, Vec3 old, Vec3 pontiff, Vec3 god) {
        Tier tier = AffixedMobs.get(mob).tier();
        Vec3 at = tier == Tier.NETHERITE ? pontiff : tier == Tier.NETHER_STAR ? god : old;
        return Aim.point(mob, at.x, at.y, at.z);
    }

    private static Vec3 above(Vec3 spot, double height) {
        return spot.add(0, height, 0);
    }

    /** A pentagram in a circle, lying just above the ground. */
    private static void sigil(
            ServerLevel level, ParticleOptions particle, Vec3 spot, double radius, double phase) {
        Vec3 flat = above(spot, 0.15);
        Fx.ring(level, particle, flat, radius, (int) (radius * 9), phase);
        Fx.star(level, particle, flat, radius, 5, 2, 0.6, phase);
    }

    /** What sacrifices have healed him by, which is limited for as long as he lives. */
    private static final class Paid {
        private static final AttachmentType<Float> HEALTH =
                AttachmentRegistry.createPersistent(
                        SlopMobAffixes.id("archsummoner_paid"), Codec.FLOAT);

        private static void register() {
            // Loading the class registers the attachment, before any saved one is read.
        }
    }

    /**
     * The grimoire collects. Chains hold him on his knees while those he called walk to him to be
     * sacrificed, and with none left it takes his own blood.
     */
    private static final class BloodPrice extends Exposure {
        private static final int WALK_TICKS = 10;
        private static final int DRAIN_TICKS = 20;
        // How long the jerk of the chains carries a follower, and how high.
        private static final int THROW_TICKS = 10;
        private static final double THROW_LIFT = 1.2;
        // Short enough that nothing is thrown past a wall.
        private static final double THROW_STEP = 0.25;
        private static final double MAX_DROP = 3;
        // Long enough for the second bell, however many reach him.
        private static final int LAST_TICKS = 10;
        // A vex flies this many blocks a tick at a walking speed of 1.
        private static final double VEX_SPEED = 0.15;
        // From the ring, how near a follower's thread turns bright.
        private static final double CLOSE = 3;
        private static final Fx.Theme THREAD = new Fx.Theme(0x9C1218, 0x3A0508);

        private final Set<Mob> walkers = new LinkedHashSet<>();
        private final Map<Mob, List<Vec3>> thrown = new LinkedHashMap<>();
        private int nextAt;

        @Override
        Control control() {
            return Control.HELD;
        }

        // The only place it begins. A hovering body would sink here.
        @Override
        void begin() {
            nextAt = values.ticks("price_first_seconds");
            // The ward goes at once, not when its effect runs out.
            mob.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            loop("blood_price");
            Vec3 at = mob.position();
            Fx.sound(level(), at, SoundEvents.CHAIN_BREAK, 3, 0.5);
            Fx.sound(level(), at, SoundEvents.ANVIL_LAND, 1, 0.5);
            Fx.sound(level(), at, SoundEvents.EVOKER_PREPARE_SUMMON, 2.5, 0.5);
            Fx.debris(level(), at, 15, grown(1));
            throwAway();
            walk(0);
            draw(0);
        }

        @Override
        void tick(int age) {
            List<Mob> followers = followers();
            if (age <= THROW_TICKS) {
                fall(age);
            }
            walk(age);
            if (age >= nextAt) {
                sacrifice(age, followers);
            }
            if (age % DRAIN_TICKS == 0 && followers().isEmpty()) {
                drain();
            }
            draw(age);
        }

        // The only place it ends. A hovering body would rise here.
        @Override
        void end(Ending ending) {
            release();
            if (ending == Ending.RAN_OUT) {
                playAfter("price_paid", 6, 30);
                Vec3 at = mob.position();
                Fx.sound(level(), at, SoundEvents.CHAIN_FALL, 3, 0.6);
                Fx.sound(level(), at, SoundEvents.BOOK_PAGE_TURN, 3, 0.5);
                Fx.burst(level(), PAPER_SCRAP, book(), 15, 0.4, 0.1);
            }
        }

        /** Those he called who are near enough to hear the book. */
        private List<Mob> followers() {
            double range = values.get("price_call_range");
            return Summons.of(mob).stream()
                    .filter(servant -> servant.level() == mob.level())
                    .filter(servant -> mob.distanceTo(servant) <= range)
                    .toList();
        }

        private boolean inRing(Mob servant) {
            Vec3 off = servant.position().subtract(mob.position());
            return off.horizontalDistance() <= grown(values.get("price_ring_radius"))
                    && Math.abs(off.y) <= grown(3);
        }

        /** They stop fighting and come to him. Hitting one still knocks it back. */
        private void walk(int age) {
            double speed = values.get("price_walk_speed");
            for (Mob servant : followers()) {
                boolean isNew = walkers.add(servant);
                Steering.hold(servant);
                servant.setTarget(null);
                servant.setAggressive(false);
                if (age < THROW_TICKS && thrown.containsKey(servant)) {
                    continue;
                }
                boolean there = inRing(servant);
                if (servant instanceof Vex vex) {
                    fly(vex, there ? 0 : speed * VEX_SPEED);
                } else if (there) {
                    servant.getNavigation().stop();
                } else if (isNew || age % WALK_TICKS == 0) {
                    servant.getNavigation().moveTo(mob.getX(), mob.getY(), mob.getZ(), speed);
                }
            }
        }

        /** The jerk of the chains: everyone near him is thrown outward, to walk back. */
        private void throwAway() {
            int index = 0;
            for (Mob servant : followers()) {
                List<Vec3> path = throwPath(servant, index++);
                if (path.size() > 1) {
                    servant.stopRiding();
                    servant.getNavigation().stop();
                    thrown.put(servant, path);
                }
            }
        }

        /**
         * Where it is thrown, step by step: straight away from him until it is far enough, or a
         * wall or a deep drop is in the way.
         */
        private List<Vec3> throwPath(Mob servant, int index) {
            boolean flies = servant instanceof Vex;
            Vec3 start = servant.position();
            Vec3 off = start.subtract(mob.position()).multiply(1, 0, 1);
            double gap = off.length();
            // One that stands inside him has no way out of its own.
            Vec3 way = gap > 0.1 ? off.scale(1 / gap) : Vec3.directionFromRotation(0, index * 90);
            double far = grown(values.get("price_throw_blocks"));
            List<Vec3> path = new ArrayList<>(List.of(start));
            Vec3 at = start;
            for (double left = far - gap; left > 0; left -= THROW_STEP) {
                Vec3 next = at.add(way.scale(Math.min(THROW_STEP, left)));
                if (!flies) {
                    if (!open(servant, next)) {
                        next = next.add(0, 1, 0); // a single step up
                    }
                    while (start.y - next.y <= MAX_DROP && open(servant, next.add(0, -0.25, 0))) {
                        next = next.add(0, -0.25, 0);
                    }
                }
                if (start.y - next.y > MAX_DROP
                        || !open(servant, next)
                        || level().containsAnyLiquid(boxAt(servant, next))) {
                    break;
                }
                path.add(next);
                at = next;
            }
            return path;
        }

        private static AABB boxAt(Mob servant, Vec3 at) {
            return servant.getBoundingBox().move(at.subtract(servant.position()));
        }

        private boolean open(Mob servant, Vec3 at) {
            return level().noCollision(servant, boxAt(servant, at));
        }

        private void fall(int age) {
            double done = (double) age / THROW_TICKS;
            thrown.forEach((servant, path) -> {
                if (!servant.isAlive() || servant.isRemoved()) {
                    return;
                }
                Vec3 at = path.get((int) Math.round(done * (path.size() - 1)));
                Vec3 high = at.add(0, 4 * done * (1 - done) * THROW_LIFT, 0);
                Vec3 to = open(servant, high) ? high : at;
                servant.setPos(to.x, to.y, to.z);
                servant.setDeltaMovement(Vec3.ZERO);
                servant.resetFallDistance();
            });
        }

        /** A vex has no path to follow, so its flight is set each tick. */
        private void fly(Vex vex, double speed) {
            vex.setIsCharging(false);
            MoveControl control = vex.getMoveControl();
            if (control.hasWanted()) {
                control.setWantedPosition(vex.getX(), vex.getY(), vex.getZ(), 0);
            }
            if (vex.hurtTime > 0) {
                return; // thrown back
            }
            Vec3 way = above(mob.position(), grown(0.8)).subtract(vex.position()).normalize();
            vex.setDeltaMovement(way.scale(speed));
            float yaw = yawOf(way);
            vex.setYRot(yaw);
            vex.setYBodyRot(yaw);
        }

        /** The nearest one in the ring dies there, one at a time. */
        private void sacrifice(int age, List<Mob> followers) {
            Mob servant =
                    followers.stream()
                            .filter(this::inRing)
                            .min(Comparator.comparingDouble(mob::distanceToSqr))
                            .orElse(null);
            if (servant == null) {
                return;
            }
            nextAt = age + values.ticks("price_gap_seconds");
            Vec3 foot = servant.position();
            Vec3 heart = mob.getBoundingBox().getCenter();
            // Gone rather than killed, so that it drops nothing and nothing of its own goes off.
            walkers.remove(servant);
            servant.discard();
            Fx.column(level(), BLOOD.fading(2), foot, 2.5, 0.6, 24, 0);
            Fx.burst(level(), ParticleTypes.SOUL, above(foot, 1), 10, 0.3, 0.05);
            Fx.line(level(), BLOOD.dust(2.5), above(foot, 1), heart, 0.25);
            Fx.sound(level(), foot, SoundEvents.EVOKER_FANGS_ATTACK, 2, 0.6);
            Fx.sound(level(), foot, SoundEvents.SOUL_ESCAPE.value(), 4, 0.6);
            heal();
            int shorten = values.ticks("price_shorten_seconds");
            setRemaining(Math.max(Math.min(remaining(), LAST_TICKS), remaining() - shorten));
        }

        private void heal() {
            float max = mob.getMaxHealth();
            float paid = mob.getAttachedOrElse(Paid.HEALTH, 0F);
            double left = max * values.get("price_heal_cap_percent") / 100 - paid;
            double amount = Math.min(left, max * values.get("price_heal_percent") / 100);
            if (amount <= 0) {
                return;
            }
            float before = mob.getHealth();
            mob.heal((float) amount);
            if (mob.getHealth() > before) {
                mob.setAttached(Paid.HEALTH, paid + mob.getHealth() - before);
                Fx.burst(
                        level(), ParticleTypes.HEART, above(mob.position(), grown(2.4)), 3, 0.5, 0);
                Fx.sound(level(), mob.position(), SoundEvents.GENERIC_DRINK, 2, 0.5);
            }
        }

        /** Not damage: armor and hit effects have no say, and it never takes the last point. */
        private void drain() {
            float health = mob.getHealth();
            if (health <= 1) {
                return;
            }
            double blood = mob.getMaxHealth() * values.get("price_own_blood_percent") / 100;
            mob.setHealth((float) Math.max(1, health - blood));
            Vec3 heart = above(mob.position(), grown(1.2));
            Fx.line(level(), BLOOD.fading(2), heart, book(), 0.2);
            Fx.burst(level(), ParticleTypes.DAMAGE_INDICATOR, heart, 8, 0.3, 0.1);
            Fx.sound(level(), heart, SoundEvents.WARDEN_HEARTBEAT, 3, 0.8);
        }

        /** Where the grimoire hangs in the animation, above and before him. */
        private Vec3 book() {
            return body(
                    mob,
                    new Vec3(grown(0.7), grown(3.4), 0),
                    new Vec3(0.95, 2.23, 0),
                    new Vec3(0.4, 1.75, 0));
        }

        private void draw(int age) {
            ServerLevel level = level();
            Vec3 foot = Bodies.foot(mob);
            double radius = grown(values.get("price_ring_radius"));
            if (age % 4 == 0) {
                int points = (int) (radius * 14);
                Fx.ring(level, BLOOD.fading(1.8), above(foot, 0.15), radius, points, 0);
                Fx.ring(
                        level,
                        BLOOD.shade(2),
                        above(foot, 0.15),
                        radius * 0.85,
                        points,
                        age * 0.05);
                Fx.burst(level, ParticleTypes.CRIMSON_SPORE, above(foot, 0.5), 8, radius / 2, 0);
                // The chains, from the book to his wrists.
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 wrist =
                            body(
                                    mob,
                                    new Vec3(0, grown(2), side * grown(1.1)),
                                    new Vec3(0.86, 0.6, side * 1.2),
                                    new Vec3(0.8, 1.45, side * 0.78));
                    Fx.line(level, IRON.dust(1), book(), wrist, 0.18);
                }
            }
            // Its pages burn.
            if (age % 2 == 0) {
                Fx.burst(level, ParticleTypes.SMALL_FLAME, book(), 3, 0.25, 0.01);
                if (age >= 2 * THROW_TICKS || age % 4 == 0) {
                    Fx.burst(level, PAPER_SCRAP, book(), 1, 0.2, 0.05);
                }
            }
            if (age % 6 == 0) {
                Fx.burst(level, ParticleTypes.SMOKE, above(book(), 0.3), 4, 0.2, 0.02);
            }
            if (age % 20 == 10) {
                Fx.sound(level, foot, SoundEvents.CHAIN_HIT, 2, 0.5);
            }
            if (age % 4 == 0) {
                threads(radius);
            }
        }

        private void threads(double radius) {
            Vec3 heart = above(mob.position(), grown(1.2));
            for (Mob servant : followers()) {
                Vec3 from = servant.getBoundingBox().getCenter();
                double distance = from.subtract(mob.position()).horizontalDistance();
                if (distance <= radius + grown(CLOSE)) {
                    Fx.line(level(), BLOOD.dust(1.6), from, heart, 0.35);
                } else {
                    Fx.line(level(), THREAD.dust(1.1), from, heart, 0.5);
                }
            }
        }

        /** Sends those still alive back to the fight. */
        private void release() {
            if (isLeaving()) {
                // Whom they could go for depends on whom they see. They look for themselves.
                walkers.clear();
                return;
            }
            LivingEntity prey = mob.getTarget();
            if (prey == null
                    || prey.isRemoved() // a player who left
                    || prey.level() != mob.level()
                    || !Effects.canAffect(prey)) {
                prey =
                        Aggro.fight(mob).stream()
                                .findFirst()
                                .map(Aggro.Fighter::player)
                                .orElse(null);
            }
            for (Mob servant : walkers) {
                if (servant.isAlive() && !servant.isRemoved()) {
                    servant.getNavigation().stop();
                    if (prey != null) {
                        servant.setTarget(prey);
                        servant.setAggressive(true);
                    }
                }
            }
            walkers.clear();
        }
    }

    /**
     * Rows of bites in a fan, with room to stand between them. An enraged one now and then opens
     * rings around himself instead, with room between those.
     */
    private static final class FangLine extends Move {
        private static final int LOCK_TICKS = 8;
        private static final double GAP = 1.25;
        private static final int RING_STEP_TICKS = 5;

        private record Fang(Vec3 at, int delay) {}

        private FangLine() {
            super("fang_line", 14);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("fang_line_range");
        }

        @Override
        void begin(Attack attack) {
            Mob mob = attack.mob;
            if (MoveSet.isEnraged(mob)) {
                if (mob.hasAttached(RING_NEXT)) {
                    mob.removeAttached(RING_NEXT);
                    attack.hurt.add(mob); // marks a ring cast
                } else {
                    mob.setAttached(RING_NEXT, true);
                }
            }
            fangs(attack);
            Fx.sound(attack.level(), mob.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6);
        }

        /** Works out where the bites will come and how long after the strike. */
        private static List<Fang> fangs(Attack attack) {
            Mob mob = attack.mob;
            List<Fang> fangs = new ArrayList<>();
            attack.spots.clear();
            if (attack.hurt.contains(mob)) {
                for (int ring = 1; ring <= attack.whole("rings"); ring++) {
                    double radius = attack.get("ring_gap") * ring;
                    int count = (int) (Math.PI * 2 * radius / GAP);
                    for (int i = 0; i < count; i++) {
                        Vec3 at = Fx.around(mob.position(), radius, Math.PI * 2 * i / count + ring);
                        add(mob, attack, fangs, at, (ring - 1) * RING_STEP_TICKS);
                    }
                }
                return fangs;
            }
            Vec3 way = attack.spot.subtract(mob.position()).multiply(1, 0, 1).normalize();
            if (way.lengthSqr() < 0.5) {
                way = Vec3.directionFromRotation(0, mob.getYRot());
            }
            int rows = attack.whole("rows");
            int count = (int) (attack.get("range") / GAP);
            for (int row = 0; row < rows; row++) {
                Vec3 along = Aim.fan(way, (row - (rows - 1) / 2.0) * attack.get("row_degrees"));
                for (int i = 0; i < count; i++) {
                    Vec3 at = mob.position().add(along.scale(1.2 + i * GAP));
                    add(mob, attack, fangs, at, i);
                }
            }
            return fangs;
        }

        private static void add(Mob mob, Attack attack, List<Fang> fangs, Vec3 at, int delay) {
            Vec3 ground = Aim.ground(mob, at);
            attack.spots.add(ground);
            fangs.add(new Fang(ground, delay));
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && tick % 2 == 0) {
                if (attack.reachable()) {
                    attack.spot = attack.target.position();
                }
                fangs(attack);
            }
            ServerLevel level = attack.level();
            if (tick % 4 == 1) {
                for (Vec3 spot : attack.spots) {
                    Fx.ring(level, BLOOD.dust(0.9), above(spot, 0.15), 0.3, 3, tick * 0.3);
                }
            }
            Fx.gather(level, ParticleTypes.CRIMSON_SPORE, book(attack.mob), 1.2, 2);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            List<Fang> fangs = fangs(attack);
            ServerLevel level = attack.level();
            Fx.sound(level, mob.position(), SoundEvents.EVOKER_CAST_SPELL, 2, 0.6);
            // One after another, so that none come after he dies.
            Spells.cast(
                    mob,
                    new Spells.Spell() {
                        private int age;

                        @Override
                        public boolean tick() {
                            boolean more = false;
                            for (Fang fang : fangs) {
                                if (fang.delay() == age) {
                                    bite(mob, level, fang.at());
                                }
                                more |= fang.delay() > age;
                            }
                            age++;
                            return more;
                        }
                    });
        }

        private static void bite(Mob mob, ServerLevel level, Vec3 at) {
            if (ArchsummonerMoves.fangs(mob, level, at) == null) {
                return;
            }
            Fx.burst(level, BLOOD.fading(1.2), above(at, 0.3), 4, 0.2, 0);
            Fx.debris(level, at, 3, 0.2);
        }
    }

    /** Calls vindicators and vexes out of a circle of blood. */
    private static final class DarkCongregation extends Move {
        // How long the vexes of a vanilla evoker live.
        private static final int VEX_MIN_LIFE_SECONDS = 30;
        private static final int VEX_MAX_LIFE_SECONDS = 119;
        private static final double CIRCLE = 3;

        private DarkCongregation() {
            super("dark_congregation", 18);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("dark_congregation_range")
                    && Summons.of(mob).size()
                            < values.whole("dark_congregation_max") + more(mob, values);
        }

        /** Followers on top for a group, so that one player can't stop them all. */
        private static int more(Mob mob, Values values) {
            return Fight.extra(mob) * values.whole("dark_congregation_per_extra_player");
        }

        @Override
        void begin(Attack attack) {
            Vec3 at = attack.mob.position();
            Fx.sound(attack.level(), at, SoundEvents.EVOKER_PREPARE_SUMMON, 2.5, 0.6);
            Fx.sound(attack.level(), at, SoundEvents.BELL_RESONATE, 2, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 foot = Bodies.foot(attack.mob);
            if (tick % 6 == 1) {
                sigil(level, BLOOD.dust(0.9), foot, CIRCLE, tick * 0.008);
            }
            Fx.gather(level, ParticleTypes.SOUL, above(foot, 2.2), 3, 2);
            Fx.gather(level, ParticleTypes.ENCHANT, book(attack.mob), 1.5, 4);
            Fx.burst(level, ParticleTypes.CRIMSON_SPORE, above(foot, 1), 4, 1.5, 0);
            if (tick % 10 == 0) {
                Fx.sound(level, foot, SoundEvents.SOUL_ESCAPE.value(), 3, 0.5 + tick * 0.01);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            int more = more(mob, attack.values);
            int max = attack.whole("max") + more;
            List<Mob> called = new ArrayList<>();
            called.addAll(
                    Summons.call(
                            mob,
                            EntityType.VINDICATOR,
                            attack.whole("vindicators") + (more + 1) / 2,
                            max,
                            DarkCongregation::giveKeyword));
            called.addAll(
                    Summons.call(
                            mob,
                            EntityType.VEX,
                            attack.whole("vexes") + more / 2,
                            max,
                            vex -> serve(vex, mob)));
            Picks.share(attack, called);
            for (Mob servant : called) {
                Vec3 foot = servant.position();
                Fx.column(level, BLOOD.fading(2), foot, 2.5, 0.6, 30, 0);
                Fx.column(level, ParticleTypes.LARGE_SMOKE, foot, 1.5, 0.5, 8, 0.02);
                Fx.burst(level, ParticleTypes.SOUL, above(foot, 1), 4, 0.3, 0.04);
            }
            Fx.shockwave(level, ParticleTypes.CRIMSON_SPORE, above(mob.position(), 0.3), 24, 0.3);
            Fx.sound(level, mob.position(), SoundEvents.EVOKER_CAST_SPELL, 2.5, 0.5);
            Fx.sound(level, mob.position(), SoundEvents.BELL_BLOCK, 2, 0.5);
        }

        private static void serve(Vex vex, Mob evoker) {
            vex.setOwner(evoker);
            vex.setBoundOrigin(vex.blockPosition());
            vex.setLimitedLife(
                    20
                            * vex.getRandom()
                                    .nextIntBetweenInclusive(
                                            VEX_MIN_LIFE_SECONDS, VEX_MAX_LIFE_SECONDS));
            giveKeyword(vex);
        }

        private static void giveKeyword(Mob called) {
            if (AffixedMobs.isEligible(called)) {
                AffixRoller roller =
                        new AffixRoller(SlopMobAffixes.CONFIG.get(), called.getRandom());
                AffixedMobs.assign(
                        called,
                        Tier.LEATHER,
                        roller.rollKeywords(Tier.LEATHER, AffixedMobs.typeOf(called), true),
                        true);
            }
        }
    }

    /** His halo drops to his waist, spins and bursts outward. */
    private static final class IronHalo extends Move {
        private static final int BURST_TICKS = 6;

        private IronHalo() {
            super("iron_halo", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("iron_halo_radius") - 0.5;
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.CHAIN_PLACE, 3, 0.5);
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.ANVIL_LAND, 0.6, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 foot = Bodies.foot(attack.mob);
            double radius = attack.get("radius");
            if (tick % 4 == 1) {
                Fx.ring(level, BLOOD.dust(1), above(foot, 0.15), radius, (int) (radius * 9), 0);
            }
            if (tick % 2 == 0) {
                // The halo sinks and whirls faster.
                double done = (double) tick / attack.windUp;
                Fx.ring(
                        level,
                        IRON.dust(1.3),
                        above(foot, 2.6 - 1.4 * done),
                        1.2,
                        14,
                        tick * done * 0.3);
            }
            if (tick % 6 == 0) {
                Fx.sound(level, foot, SoundEvents.CHAIN_HIT, 2, 0.5 + done(attack, tick));
            }
        }

        private static double done(Attack attack, int tick) {
            return (double) tick / attack.windUp;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 foot = Bodies.foot(mob);
            double radius = attack.get("radius");
            Fx.sound(level, foot, SoundEvents.ANVIL_LAND, 1.5, 0.6);
            Fx.sound(level, foot, SoundEvents.TRIDENT_THUNDER.value(), 0.7, 0.7);
            Fx.shockwave(level, ParticleTypes.LARGE_SMOKE, above(foot, 1), 24, radius * 0.1);
            Fx.debris(level, foot, 25, 1.5);
            for (LivingEntity victim : Foes.within(mob, foot, radius, 2.5)) {
                if (mob.hasLineOfSight(victim)
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Foes.push(victim, foot, attack.get("push"), attack.get("lift"));
                }
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= BURST_TICKS) {
                Vec3 foot = Bodies.foot(attack.mob);
                double reach = attack.get("radius") * tick / BURST_TICKS;
                Fx.ring(attack.level(), IRON.dust(1.3), above(foot, 1.2), reach, 28, tick);
                Fx.ring(attack.level(), BLOOD.fading(1.4), above(foot, 0.9), reach, 20, -tick);
            }
        }
    }

    /**
     * Two beams of blood, out of his front and his back, that turn like the hands of a clock. Walk
     * with them, or get behind something.
     */
    private static final class CrimsonVerdict extends Move {
        private static final int LOCK_TICKS = 10;
        private static final int HURT_TICKS = 10;
        private static final int TAIL_TICKS = 16;
        // Low enough to catch whoever stands, too high to jump.
        private static final double HEIGHT = 1.1;

        private CrimsonVerdict() {
            super("crimson_verdict", 0);
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + TAIL_TICKS;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("crimson_verdict_range");
        }

        @Override
        void begin(Attack attack) {
            // Which way the hands go round.
            attack.spot = new Vec3(attack.mob.getRandom().nextBoolean() ? 1 : -1, 0, 0);
            start(attack);
            Vec3 at = attack.mob.position();
            Fx.sound(attack.level(), at, SoundEvents.BOOK_PAGE_TURN, 3, 0.5);
            Fx.sound(attack.level(), at, SoundEvents.EVOKER_PREPARE_ATTACK, 2.5, 0.5);
        }

        private static int turns(Attack attack) {
            return (int) attack.spot.x;
        }

        /** The front hand starts to one side of the target and comes round to it. */
        private static void start(Attack attack) {
            Vec3 way =
                    attack.reachable()
                            ? attack.target.position().subtract(attack.mob.position())
                            : Vec3.directionFromRotation(0, attack.mob.getYRot());
            way = way.multiply(1, 0, 1).normalize();
            attack.aim = Aim.fan(way, turns(attack) * attack.get("start_degrees"));
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return false; // he faces along the front hand
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                start(attack);
            }
            turnTo(attack.mob, yawOf(attack.aim));
            ServerLevel level = attack.level();
            Vec3 heart = above(attack.mob.position(), HEIGHT);
            for (int hand = 1; hand >= -1; hand -= 2) {
                Vec3 way = attack.aim.scale(hand);
                if (tick % 4 == 1) {
                    Fx.line(level, BLOOD.dust(1.1), heart.add(way), end(attack, heart, way), 0.7);
                }
                // Sparks run ahead of the hand, showing which way it will turn.
                double ahead = -turns(attack) * (tick % 10) * 5.0;
                Fx.dot(
                        level,
                        ParticleTypes.SOUL_FIRE_FLAME,
                        heart.add(Aim.fan(way, ahead).scale(4)));
            }
            Fx.gather(level, ParticleTypes.CRIMSON_SPORE, book(attack.mob), 2, 3);
            if (tick % 8 == 0) {
                Fx.sound(level, heart, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.5, 0.5 + tick * 0.015);
            }
        }

        @Override
        void strike(Attack attack) {
            Fx.sound(
                    attack.level(), attack.mob.position(), SoundEvents.WARDEN_SONIC_BOOM, 1.2, 0.6);
            Vec3 raised =
                    body(
                            attack.mob,
                            new Vec3(1, 1.9, 0),
                            new Vec3(0.81, 1.89, 0),
                            new Vec3(0.16, 1.53, 0));
            Fx.burst(attack.level(), BLOOD.fading(2.5), raised, 20, 0.4, 0);
            burn(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick >= attack.ticks("seconds")) {
                return;
            }
            attack.aim = Aim.fan(attack.aim, -turns(attack) * attack.get("turn_degrees"));
            turnTo(attack.mob, yawOf(attack.aim));
            burn(attack, tick);
        }

        private static Vec3 end(Attack attack, Vec3 heart, Vec3 way) {
            return Aim.stop(attack.mob, heart, heart.add(way.scale(attack.get("range"))));
        }

        private static void burn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 heart = above(mob.position(), HEIGHT);
            double width = attack.get("width") / 2;
            for (int hand = 1; hand >= -1; hand -= 2) {
                Vec3 way = attack.aim.scale(hand);
                Vec3 from = heart.add(way.scale(0.6));
                Vec3 to = end(attack, heart, way);
                if (tick % 2 == 0) {
                    Fx.line(level, BLOOD.dust(1.3), from, to, 0.6);
                } else if (tick % 4 == 1) {
                    Fx.helix(level, BLOOD.fading(0.9), from, to, 0.3, 1, 2, tick * 0.6);
                }
                Fx.burst(level, ParticleTypes.SMOKE, to, 2, 0.2, 0.02);
                // From his middle, so that nobody can hide inside the robe.
                for (LivingEntity victim : Foes.in(mob, new AABB(heart, to).inflate(width + 1))) {
                    AABB box = victim.getBoundingBox().inflate(width);
                    if ((box.contains(heart) || box.clip(heart, to).isPresent())
                            && attack.mayHurt(victim, HURT_TICKS)
                            && Foes.hurt(mob, victim, attack.get("damage"), false)) {
                        Fx.burst(
                                level,
                                ParticleTypes.DAMAGE_INDICATOR,
                                victim.getBoundingBox().getCenter(),
                                4,
                                0.2,
                                0.1);
                    }
                }
            }
            // A clock that ticks.
            if (tick % 10 == 0) {
                Fx.sound(level, heart, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3, 0.5);
                Fx.sound(level, heart, SoundEvents.SOUL_ESCAPE.value(), 3, 0.6);
            }
        }
    }

    /**
     * Pages torn from the grimoire in a wide fan with gaps. The next fan fills those gaps, so step
     * aside between them.
     */
    private static final class GrimoirePages extends Move {
        // Longer than the moment a hurt victim can't be hurt again.
        private static final int WAVE_TICKS = 12;
        private static final int LAST_RECOVERY = 14;
        private static final int LOCK_TICKS = 8;
        // Where they leave him: low enough that none sail over someone's head.
        private static final double HEIGHT = 1.2;

        private GrimoirePages() {
            super("grimoire_pages", 0);
        }

        private static int waves(Attack attack) {
            return attack.whole(MoveSet.isEnraged(attack.mob) ? "enraged_waves" : "waves");
        }

        @Override
        int recovery(Attack attack) {
            return LAST_RECOVERY + WAVE_TICKS * Math.max(0, waves(attack) - 1);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("grimoire_pages_min_range")
                    && distance <= values.get("grimoire_pages_range");
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.BOOK_PAGE_TURN, 3, 0.6);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS; // the whole pattern keeps one middle
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 from = origin(attack.mob);
            if (tick <= attack.windUp - LOCK_TICKS) {
                middle(attack);
            }
            // The lanes of the first fan.
            if (tick % 4 == 1) {
                for (Vec3 way : lanes(attack, 0)) {
                    Fx.line(level, PAPER.dust(0.6), from.add(way), from.add(way.scale(4)), 0.8);
                }
            }
            if (tick % 5 == 0) {
                Fx.sound(level, from, SoundEvents.BOOK_PAGE_TURN, 2, 0.8 + tick * 0.02);
            }
        }

        private static Vec3 origin(Mob mob) {
            return Aim.lowPoint(mob, 1, HEIGHT, 0);
        }

        /** Toward the target, rising or falling only as far as the ground between them does. */
        private static void middle(Attack attack) {
            attack.aim =
                    toward(
                            attack,
                            attack.reachable()
                                    ? attack.target.position().subtract(attack.mob.position())
                                    : Vec3.directionFromRotation(0, attack.mob.getYRot()));
            // Shared, the pages of a fan are split between the players.
            attack.spots.clear();
            List<LivingEntity> players = attack.shared();
            if (players.size() > 1) {
                int meant = Math.max(0, Math.min(players.size(), attack.whole("pages") - 1));
                for (LivingEntity player : players.subList(0, meant)) {
                    Vec3 way = player.position().subtract(attack.mob.position());
                    attack.spots.add(toward(attack, way));
                }
            }
        }

        private static Vec3 toward(Attack attack, Vec3 way) {
            double flat = Math.max(1, way.horizontalDistance());
            return new Vec3(way.x / flat, way.y / flat, way.z / flat);
        }

        /** Every other fan is turned by half a step, into the gaps of the one before. */
        private static List<Vec3> lanes(Attack attack, int wave) {
            int pages = attack.whole("pages") - wave % 2;
            double spread = attack.get("spread_degrees");
            List<Vec3> lanes = new ArrayList<>();
            List<Vec3> middles = attack.spots.isEmpty() ? List.of(attack.aim) : attack.spots;
            for (int j = 0; j < middles.size(); j++) {
                int share = pages / middles.size() + (j < pages % middles.size() ? 1 : 0);
                // Split fans have the same pages each time, so the next is turned half a step.
                double shift = middles.size() > 1 ? (wave % 2) * 0.5 : 0;
                for (int i = 0; i < share; i++) {
                    lanes.add(Aim.fan(middles.get(j), (i - (share - 1) / 2.0 + shift) * spread));
                }
            }
            return lanes;
        }

        @Override
        void strike(Attack attack) {
            volley(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            int wave = tick / WAVE_TICKS;
            if (tick % WAVE_TICKS == 0 && wave < waves(attack)) {
                volley(attack, wave);
            }
        }

        private static void volley(Attack attack, int wave) {
            Mob mob = attack.mob;
            Vec3 from = origin(mob);
            double speed = attack.get("speed");
            for (Vec3 way : lanes(attack, wave)) {
                Page page = new Page(mob, from, way.scale(speed), attack.get("damage"));
                page.life = (int) Math.ceil(attack.get("range") * 1.25 / speed);
                page.launch();
            }
            Fx.sound(attack.level(), from, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 1.4 - wave * 0.2);
            Fx.sound(attack.level(), from, SoundEvents.BOOK_PAGE_TURN, 3, 1.2);
            Fx.burst(attack.level(), PAPER_SCRAP, from, 10, 0.2, 0.12);
        }

        private static final class Page extends Bolt {
            private final double damage;

            private Page(Mob caster, Vec3 from, Vec3 velocity, double damage) {
                super(caster, from, velocity);
                this.damage = damage;
            }

            @Override
            protected void trail(Vec3 from, Vec3 to) {
                // A flat sheet that tumbles as it flies, with a red edge.
                Vec3 side = Fx.side(velocity.normalize()).scale(0.3);
                Vec3 tilt = side.add(0, Math.sin(age * 1.1) * 0.25, 0);
                Fx.line(level, PAPER.dust(1.1), to.subtract(tilt), to.add(tilt), 0.3);
                if (age % 2 == 0) {
                    Fx.dot(level, BLOOD.dust(1), from);
                }
            }

            @Override
            protected void hit(LivingEntity victim) {
                if (Foes.hurt(caster, victim, damage, true)) {
                    Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, position, 4, 0.2, 0.1);
                }
                Fx.sound(level, position, SoundEvents.PLAYER_ATTACK_CRIT, 1, 0.7);
                fade();
            }

            @Override
            protected void fade() {
                Fx.burst(level, PAPER_SCRAP, position, 4, 0.1, 0.05);
            }
        }
    }

    /**
     * A great pentagram around himself. Its lines and its ring erupt, and the spaces between them
     * are safe.
     */
    private static final class BloodSigil extends Move {
        private static final int LINGER_TICKS = 10;
        private static final double HEIGHT = 3;

        private BloodSigil() {
            super("blood_sigil", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("blood_sigil_radius");
        }

        @Override
        void begin(Attack attack) {
            // Around himself, or around another player that he means.
            attack.spot =
                    Aim.ground(
                            attack.mob,
                            attack.aside() ? attack.target.position() : attack.mob.position());
            // Turned differently each time. It follows the clock, so it can be worked out.
            double turn = Math.toRadians(attack.start * 37 % 72);
            attack.aim = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            // The five chords and the ring, as the ends of straight pieces.
            double radius = attack.get("radius");
            for (int i = 0; i < 5; i++) {
                attack.spots.add(point(attack, radius, turn + Math.PI * 2 * i / 5));
                attack.spots.add(point(attack, radius, turn + Math.PI * 2 * (i + 2) / 5));
            }
            int pieces = 40;
            for (int i = 0; i < pieces; i++) {
                attack.spots.add(point(attack, radius, Math.PI * 2 * i / pieces));
                attack.spots.add(point(attack, radius, Math.PI * 2 * (i + 1) / pieces));
            }
            Fx.sound(attack.level(), attack.spot, SoundEvents.EVOKER_PREPARE_WOLOLO, 2.5, 0.5);
            Fx.sound(attack.level(), attack.spot, SoundEvents.BELL_RESONATE, 2, 0.7);
        }

        private static Vec3 point(Attack attack, double radius, double angle) {
            return above(Fx.around(attack.spot, radius, angle), 0.15);
        }

        /** Both edges of every line, at their true width. */
        private static void draw(Attack attack, ParticleOptions particle, double spacing) {
            double half = attack.get("width") / 2;
            for (int i = 0; i < attack.spots.size(); i += 2) {
                Vec3 from = attack.spots.get(i);
                Vec3 to = attack.spots.get(i + 1);
                Vec3 side = Fx.side(to.subtract(from).normalize()).scale(half);
                Fx.line(attack.level(), particle, from.add(side), to.add(side), spacing);
                Fx.line(attack.level(), particle, from.subtract(side), to.subtract(side), spacing);
            }
        }

        /** Something at every step along every line. */
        private static void along(Attack attack, double step, Consumer<Vec3> action) {
            for (int i = 0; i < attack.spots.size(); i += 2) {
                Vec3 from = attack.spots.get(i);
                Vec3 to = attack.spots.get(i + 1);
                int count = Math.max(1, (int) Math.round(from.distanceTo(to) / step));
                for (int j = 0; j < count; j++) {
                    action.accept(from.lerp(to, (j + 0.5) / count));
                }
            }
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            // Drawn in place, as dust lingers. It flares shortly before it erupts.
            boolean soon = tick > attack.windUp - 12;
            if (tick % 10 == 1) {
                draw(attack, BLOOD.dust(soon ? 1.6 : 1.2), 0.8);
            }
            if (soon && tick % 3 == 0) {
                along(
                        attack,
                        3,
                        at -> Fx.dot(level, ParticleTypes.SOUL_FIRE_FLAME, above(at, 0.1)));
            }
            if (tick % 10 == 0) {
                Fx.sound(level, attack.spot, SoundEvents.WARDEN_HEARTBEAT, 2.5, 0.6 + tick * 0.015);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 spot = attack.spot;
            double radius = attack.get("radius");
            double width = attack.get("width");
            draw(attack, BLOOD.dust(1.8), 0.4);
            along(attack, 1.2, at -> Fx.column(level, BLOOD.fading(2), at, 2, width * 0.6, 3, 0));
            Fx.debris(level, spot, 40, radius / 2);
            Fx.sound(level, spot, SoundEvents.GENERIC_EXPLODE.value(), 1.5, 0.5);
            Fx.sound(level, spot, SoundEvents.WITHER_SHOOT, 1.5, 0.5);
            for (LivingEntity victim : Foes.within(mob, spot, radius + width, HEIGHT)) {
                if (onLine(attack, victim.position(), width / 2)) {
                    Foes.hurt(mob, victim, attack.get("damage"), true);
                }
            }
        }

        private static boolean onLine(Attack attack, Vec3 at, double half) {
            for (int i = 0; i < attack.spots.size(); i += 2) {
                Vec3 from = attack.spots.get(i);
                Vec3 way = attack.spots.get(i + 1).subtract(from).multiply(1, 0, 1);
                Vec3 off = at.subtract(from).multiply(1, 0, 1);
                double share = Mth.clamp(off.dot(way) / way.lengthSqr(), 0, 1);
                if (off.subtract(way.scale(share)).length() <= half) {
                    return true;
                }
            }
            return false;
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= LINGER_TICKS && tick % 5 == 0) {
                along(
                        attack,
                        5,
                        at ->
                                Fx.burst(
                                        attack.level(),
                                        ParticleTypes.LARGE_SMOKE,
                                        above(at, tick * 0.15),
                                        1,
                                        0.2,
                                        0.01));
            }
        }
    }

    /** The bell tolls and the circle opens under his own feet. */
    private static final class Roar extends Enrage {
        private Roar() {
            super(BLOOD, SoundEvents.EVOKER_PREPARE_WOLOLO, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 foot = Bodies.foot(attack.mob);
            if (tick % 6 == 1) {
                sigil(attack.level(), BLOOD.dust(1), foot, 2.5, -tick * 0.01);
            }
            if (tick % 6 == 1) {
                Fx.sound(attack.level(), foot, SoundEvents.BELL_BLOCK, 2, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            Vec3 foot = Bodies.foot(attack.mob);
            Fx.column(attack.level(), ParticleTypes.SOUL, foot, 4, 2, 40, 0.08);
            Fx.column(attack.level(), ParticleTypes.DAMAGE_INDICATOR, foot, 3, 2, 20, 0.2);
            Fx.sound(attack.level(), foot, SoundEvents.BELL_BLOCK, 3, 0.5);
            Fx.sound(attack.level(), foot, SoundEvents.WARDEN_ROAR, 1.5, 1.3);
        }
    }
}
