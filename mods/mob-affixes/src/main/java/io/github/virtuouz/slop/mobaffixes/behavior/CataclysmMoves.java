package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Walking Cataclysm: a creeper that survives its own blasts and runs on its own fire. Each
 * special move spends some of its heat, the great blast all of it. Cold, it is {@link BurntOut}.
 */
final class CataclysmMoves extends MoveSet {
    static final double SIZE = 1.15;

    private static final Cataclysm CATACLYSM = new Cataclysm();
    private static final AttachmentType<List<Embers>> EMBERS =
            AttachmentRegistry.create(SlopMobAffixes.id("embers"));

    private static boolean worldEnder(Mob mob) {
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR;
    }

    static double headbuttDamage(Tier tier, Values values) {
        return values.get("headbutt_damage")
                * switch (tier) {
                    case NETHERITE -> values.get("headbutt_netherite_multiplier");
                    case NETHER_STAR -> values.get("headbutt_nether_star_multiplier");
                    default -> 1;
                };
    }

    // Leave time for the shoulders to gather even with the old half-second setting.
    static int headbuttWarning(Tier tier, Values values) {
        return Math.max(
                values.ticks("headbutt_windup_seconds"), tier == Tier.NETHER_STAR ? 22 : 18);
    }

    CataclysmMoves() {
        super(
                SIZE,
                new Eruption(),
                List.of(
                        CATACLYSM,
                        new Lunge(),
                        new MagmaBreath(),
                        new EmberSpit(),
                        new Fissure(),
                        new Headbutt()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        if (!(mob instanceof Creeper creeper)) {
            return;
        }
        // The creeper's own fuse never runs out, but its flashing shows the warning to players
        // who don't have the mod.
        CreeperAccessor fuse = (CreeperAccessor) creeper;
        fuse.slop_mob_affixes$setSwell(0);
        fuse.slop_mob_affixes$setOldSwell(0);
        if (!isAttacking(creeper)) {
            creeper.setSwellDir(-1);
        }
        if (creeper.isIgnited()) {
            // With flint and steel. While it rests this does nothing.
            creeper.getEntityData().set(CreeperAccessor.slop_mob_affixes$ignitedData(), false);
            tryStart(CATACLYSM, creeper, values);
        }
        super.tick(mob, values);
    }

    @Override
    public boolean replaceBlast(Creeper creeper, Values values) {
        return true; // it only blows up through its move
    }

    /** The World-Ender hauls itself up out of a cold heap. */
    @Override
    protected int arrivalTicks(Mob mob) {
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR ? 50 : 0;
    }

    @Override
    protected void arriving(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        Fx.sound(level, mob.position(), SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5);
        Fx.sound(level, mob.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.5);
        Fx.debris(level, mob.position(), 80, mob.getBbWidth() / 2);
        Fx.burst(level, ParticleTypes.LARGE_SMOKE, core(mob), 60, mob.getBbWidth() / 4, 0.02);
    }

    @Override
    protected Move exposingMove() {
        return CATACLYSM;
    }

    @Override
    protected Exposure newExposure() {
        return new BurntOut();
    }

    @Override
    void calm(Mob mob) {
        super.calm(mob);
        BossPoses.glow(mob, 1); // its heat is back
    }

    /** It burns out when its heat is gone, not after a number of moves. */
    @Override
    protected boolean exposesByCount() {
        return false;
    }

    @Override
    protected void specialFinished(Mob mob, Values values, int done, int limit) {
        int heat = values.whole("heat");
        float left = Math.max(0, heat - done) / (float) heat;
        BossPoses.glow(mob, left);
        if (done >= heat) {
            askForExposure(mob);
        } else {
            // Smoke and a hiss, thicker the colder it gets, for those who can't see the glow.
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 core = core(mob);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, core, (int) (30 * (1 - left)), 0.4, 0.03);
            Fx.sound(level, core, SoundEvents.FIRE_EXTINGUISH, 1.5, 0.6 + left);
        }
    }

    /** Fire feeds it and never harms it. */
    @Override
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        return source.is(DamageTypeTags.IS_FIRE) ? 0 : 1;
    }

    /** A water bottle broke next to it. */
    static void splashed(Mob mob) {
        BurntOut state = MoveSet.exposure(mob, BurntOut.class);
        if (state != null) {
            state.douse();
        }
    }

    /** Damage falls off with distance. The creeper itself is the source, so it isn't hurt. */
    private static void blast(Attack attack, double power, double damage) {
        Mob mob = attack.mob;
        double charge = mob instanceof Creeper creeper && creeper.isPowered() ? 2 : 1;
        // It isn't a melee hit, but it is how this mob attacks, so its hit keywords apply.
        mob.level()
                .explode(
                        mob,
                        null,
                        new ExplosionDamageCalculator() {
                            @Override
                            public float getEntityDamageAmount(Explosion blast, Entity victim) {
                                return super.getEntityDamageAmount(blast, victim) * (float) damage;
                            }
                        },
                        mob.getX(),
                        mob.getY(),
                        mob.getZ(),
                        (float) (power * charge),
                        false,
                        Level.ExplosionInteraction.MOB);
    }

    /** The core between its ribs, where it gathers its fire. */
    private static Vec3 core(Mob mob) {
        // Higher in the Behemoth's ribs than in the others'.
        boolean behemoth = AffixedMobs.get(mob).tier() == Tier.NETHERITE;
        return Aim.point(mob, 0.15, behemoth ? 1.15 : 1, 0);
    }

    /** Where its jaw is as it spits. A wall in between stops it there. */
    private static Vec3 mouth(Mob mob) {
        // The Behemoth and the World-Ender hang their heads low between their shoulders.
        boolean low = AffixedMobs.get(mob).tier().isMiniboss();
        return Aim.stop(mob, core(mob), Aim.point(mob, 1.1, low ? 0.42 : 0.9, 0));
    }

    // The creeper's lesser abilities use these too, smaller: a size of 1 is the boss's.

    /** Embers dragged in from all round. Flames coast, so they are aimed to stop at the point. */
    static void suck(ServerLevel level, Vec3 to, double radius, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 way = Vec3.ZERO.offsetRandom(level.getRandom(), 2).normalize();
            Fx.fling(
                    level,
                    i % 3 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME,
                    to.add(way.scale(radius)),
                    way.scale(-radius * 0.075));
        }
    }

    /** Lava, flame and ash thrown out of one place. Larger sizes are wider and denser. */
    static void burst(ServerLevel level, Vec3 at, double size) {
        Fx.burst(level, ParticleTypes.LAVA, at, (int) (10 * size), 0.3 * size, 0);
        Fx.burst(level, ParticleTypes.FLAME, at, (int) (25 * size), 0.2 * size, 0.12);
        Fx.burst(level, ParticleTypes.LARGE_SMOKE, at, (int) (12 * size), 0.4 * size, 0.04);
        Fx.burst(level, ParticleTypes.ASH, at, (int) (40 * size), 1.2 * size, 0);
    }

    /** Ground on fire that can relight it. */
    private interface Embers {
        /** It still shows flames. */
        boolean burning();

        List<Vec3> spots();

        /** How far from a spot the fire reaches. */
        double radius();

        /** Puts out the fire that lies this close to a point, and returns where it was. */
        List<Vec3> snuff(Vec3 from, double within);
    }

    private static void remember(Mob caster, Embers embers) {
        List<Embers> all = caster.getAttachedOrCreate(EMBERS, ArrayList::new);
        all.removeIf(old -> !old.burning());
        all.add(embers);
    }

    /** Ground that still glows and smokes. It harms nobody, but a cold boss can light from it. */
    static final class Smoulder implements Spells.Spell, Embers {
        private static final int LIFE = 40;

        private final ServerLevel level;
        private List<Vec3> points;
        private final int life;
        private int age;
        private long shown;

        Smoulder(ServerLevel level, List<Vec3> points) {
            this(level, points, LIFE);
        }

        private Smoulder(ServerLevel level, List<Vec3> points, int life) {
            this.level = level;
            this.points = points;
            this.life = life;
            this.shown = level.getGameTime();
        }

        /** The boss's own, which burns long enough to matter once it has gone cold. */
        private static void leave(Attack attack, List<Vec3> points) {
            int life = attack.values.ticks("smoulder_seconds");
            Smoulder ground = new Smoulder(attack.level(), points, life);
            Spells.cast(attack.mob, ground);
            remember(attack.mob, ground);
        }

        @Override
        public boolean tick() {
            shown = level.getGameTime();
            if (++age % 5 == 0) {
                for (Vec3 point : points) {
                    Vec3 at = point.add(0, 0.1, 0);
                    Fx.burst(level, ParticleTypes.SMALL_FLAME, at, 2, 0.25, 0.005);
                    Fx.burst(level, ParticleTypes.SMOKE, at, 1, 0.2, 0.01);
                }
            }
            return age < life;
        }

        @Override
        public boolean burning() {
            return age < life && level.getGameTime() - shown <= 1;
        }

        @Override
        public List<Vec3> spots() {
            return points;
        }

        @Override
        public List<Vec3> snuff(Vec3 from, double within) {
            List<Vec3> out = points.stream().filter(at -> at.closerThan(from, within)).toList();
            // A new list: the old one may still be the move's.
            points = points.stream().filter(at -> !out.contains(at)).toList();
            return out;
        }

        @Override
        public double radius() {
            return 0.6;
        }
    }

    /**
     * Its fire is spent. It crawls toward the nearest fire to light itself again, so keep it away
     * from fire. Water keeps it out for longer.
     */
    private static final class BurntOut extends Exposure {
        // Ticks between the rings that mark where the flare will reach.
        private static final int RING_EVERY = 3;
        private static final ResourceLocation BRACED = SlopMobAffixes.id("relight_braced");
        // How close to its body counts as touching.
        private static final double TOUCH = 0.3;
        private static final int VERTICAL = 4;
        private static final int PATH_TRIES = 6;
        private static final PathType[] FEARED = {
            PathType.DAMAGE_FIRE, PathType.DANGER_FIRE, PathType.LAVA
        };

        private final float[] fear = new float[FEARED.length];
        private @Nullable Vec3 fire;
        private @Nullable Path path;
        private int douses;
        private int dousedUntil;
        private Vec3 coldAt = Vec3.ZERO;

        @Override
        Control control() {
            return Control.STEERED;
        }

        @Override
        double damageMultiplier(DamageSource source) {
            return source.is(DamageTypeTags.IS_FIRE) ? 0 : super.damageMultiplier(source);
        }

        @Override
        void begin() {
            // Only fire it reaches from now on counts.
            mob.clearFire();
            for (int i = 0; i < FEARED.length; i++) {
                fear[i] = mob.getPathfindingMalus(FEARED[i]);
                mob.setPathfindingMalus(FEARED[i], 0);
            }
            coldAt = mob.position();
            snuff();
            glow(0);
            loop("burnout");
            Vec3 core = core(mob);
            Fx.sound(level(), core, SoundEvents.FIRE_EXTINGUISH, 3, 0.5);
            Fx.sound(level(), core, SoundEvents.BEACON_DEACTIVATE, 2, 0.6);
            Fx.burst(level(), ParticleTypes.LARGE_SMOKE, core, 60, grown(0.6), 0.06);
        }

        /**
         * It draws the last heat out of the ground: its own fire close to where it went cold goes
         * out. Fire farther off, and any that isn't its own, stays.
         */
        private void snuff() {
            // Capped, so that the largest leaves some of its own fire to be used against it.
            double within =
                    Math.min(
                            grown(values.get("burnt_out_snuff_radius")),
                            values.get("burnt_out_snuff_max_radius"));
            for (Embers ground : embers()) {
                for (Vec3 spot : ground.snuff(coldAt, within)) {
                    Vec3 at = spot.add(0, 0.3, 0);
                    Fx.burst(level(), ParticleTypes.LARGE_SMOKE, at, 8, 0.3, 0.02);
                    Fx.burst(level(), ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 1, 0.2, 0.01);
                    Fx.sound(level(), at, SoundEvents.FIRE_EXTINGUISH, 0.6, 0.8);
                }
            }
        }

        @Override
        void tick(int age) {
            boolean wet = mob.isInWaterRainOrBubble();
            if (wet && age >= dousedUntil) {
                douse();
            }
            // For a moment no fire can help it, and its own that still lands close goes out too.
            boolean grace = age <= values.ticks("burnt_out_grace_seconds");
            if (grace) {
                snuff();
            }
            if (!grace && !wet && touchesFire()) {
                breakOpen();
                return;
            }
            crawl(age);
            if (fire != null && age % 5 == 1) {
                showPull(fire);
            }
            smoke(age);
        }

        /** Water adds to it, but only so often. */
        private void douse() {
            if (douses >= values.whole("burnout_douse_limit")) {
                return;
            }
            douses++;
            int added = values.ticks("burnout_douse_seconds");
            dousedUntil = age() + added;
            extend(added);
            Vec3 core = core(mob);
            Fx.burst(level(), ParticleTypes.CLOUD, core, 40, grown(0.5), 0.08);
            Fx.sound(level(), core, SoundEvents.LAVA_EXTINGUISH, 2, 0.7);
        }

        private double reach() {
            return grown(TOUCH);
        }

        private boolean touchesFire() {
            if (mob.isOnFire() || mob.isInLava()) {
                return true;
            }
            AABB box = mob.getBoundingBox().inflate(reach(), 0, reach()).expandTowards(0, -0.2, 0);
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            BlockPos.containing(box.minX, box.minY, box.minZ),
                            BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                if (isFire(level().getBlockState(pos))) {
                    return true;
                }
            }
            for (Embers ground : embers()) {
                for (Vec3 spot : ground.spots()) {
                    Vec3 away = mob.position().subtract(spot);
                    if (away.horizontalDistance() <= ground.radius()
                            && Math.abs(away.y) < 1
                            && clear(spot)) {
                        return true;
                    }
                }
            }
            return !level().getEntitiesOfClass(LivingEntity.class, box, this::isTorch).isEmpty();
        }

        private boolean isTorch(LivingEntity other) {
            return other != mob && other.isAlive() && !other.isSpectator() && other.isOnFire();
        }

        private List<Embers> embers() {
            List<Embers> all = mob.getAttachedOrElse(EMBERS, List.of());
            return all.stream().filter(Embers::burning).toList();
        }

        private static boolean isFire(BlockState state) {
            return state.is(BlockTags.FIRE)
                    || state.is(Blocks.MAGMA_BLOCK)
                    || state.getFluidState().is(FluidTags.LAVA)
                    || CampfireBlock.isLitCampfire(state);
        }

        /** No wall between it and a place on the ground. */
        private boolean clear(Vec3 to) {
            Vec3 up = new Vec3(0, 0.6, 0);
            Vec3 end = to.add(up);
            return Aim.stop(mob, mob.position().add(up), end).distanceToSqr(end) < 0.01;
        }

        private void crawl(int age) {
            // A mob's pace grows with the square of this, so the root gives that share of its walk.
            double speed = Math.sqrt(values.get("burnout_crawl_speed"));
            if (age % lookEvery() == 1) {
                findFire();
                if (fire == null) {
                    LivingEntity target = quarry();
                    path = target == null ? null : mob.getNavigation().createPath(target, 1);
                }
                mob.getNavigation().moveTo(path, speed);
            }
            // A path ends beside a block, not against it, so the last steps go straight.
            if (fire != null
                    && fire.subtract(mob.position()).horizontalDistance() < grown(2)
                    && Math.abs(fire.y - mob.getY()) < 1.5
                    && clear(fire)) {
                mob.getNavigation().stop();
                mob.getMoveControl().setWantedPosition(fire.x, fire.y, fire.z, speed);
            }
        }

        /** Ticks between looks for fire. The largest look less often: there is more to look at. */
        private int lookEvery() {
            boolean largest = AffixedMobs.get(mob).tier() == Tier.NETHER_STAR;
            return Math.max(
                    2,
                    values.ticks(
                            largest
                                    ? "burnout_nether_star_search_seconds"
                                    : "burnout_search_seconds"));
        }

        /** Whom to crawl at without a fire. The one place that picks a player. */
        private @Nullable LivingEntity quarry() {
            LivingEntity target = mob.getTarget();
            if (target != null && target.level() == mob.level() && Effects.canAffect(target)) {
                return target;
            }
            double range = grown(values.get("burnout_search_range"));
            return level()
                    .getEntitiesOfClass(
                            Player.class, mob.getBoundingBox().inflate(range), Effects::canAffect)
                    .stream()
                    .min(Comparator.comparingDouble(mob::distanceToSqr))
                    .orElse(null);
        }

        /**
         * @param guards the players close to it, counted only when there are several in the fight
         */
        private record Spot(Vec3 at, BlockPos pos, double distance, long guards) {}

        /**
         * The nearest fire it can walk to among those that players guard least: one behind a wall
         * with no way round doesn't count.
         */
        private void findFire() {
            fire = null;
            path = null;
            // Crawling much farther than this would look aimless, however large it is.
            double range =
                    Math.min(
                            grown(values.get("burnout_search_range")),
                            values.get("burnout_search_max_range"));
            List<Spot> spots = new ArrayList<>();
            BlockPos from = mob.blockPosition();
            int out = Mth.ceil(range);
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            from.offset(-out, -VERTICAL, -out), from.offset(out, VERTICAL, out))) {
                if (!level().isLoaded(pos)) {
                    continue;
                }
                BlockState state = level().getBlockState(pos);
                if (!isFire(state)) {
                    continue;
                }
                boolean inside = state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state);
                // Magma and lava under a floor can't be touched.
                if (!inside
                        && !level().getBlockState(pos.above())
                                .getCollisionShape(level(), pos.above())
                                .isEmpty()) {
                    continue;
                }
                Vec3 at = Vec3.atBottomCenterOf(inside ? pos : pos.above());
                add(spots, at, range);
            }
            for (Embers ground : embers()) {
                ground.spots().forEach(spot -> add(spots, spot, range));
            }
            for (LivingEntity torch :
                    level().getEntitiesOfClass(
                                    LivingEntity.class,
                                    mob.getBoundingBox().inflate(range),
                                    this::isTorch)) {
                add(spots, torch.position(), range);
            }
            spots.sort(Comparator.comparingLong(Spot::guards).thenComparingDouble(Spot::distance));
            List<Vec3> failed = new ArrayList<>();
            for (Spot spot : spots) {
                if (failed.size() >= PATH_TRIES) {
                    return;
                }
                // Its neighbors in a lake of lava or a patch of fire are no easier to reach.
                if (failed.stream().anyMatch(other -> other.closerThan(spot.at, 2))) {
                    continue;
                }
                Path way = mob.getNavigation().createPath(spot.pos, 1);
                if (way != null && way.canReach()) {
                    fire = spot.at;
                    path = way;
                    return;
                }
                failed.add(spot.at);
            }
        }

        private void add(List<Spot> spots, Vec3 at, double range) {
            double distance = at.distanceTo(mob.position());
            if (distance <= range) {
                spots.add(
                        new Spot(at, BlockPos.containing(at.add(0, 0.1, 0)), distance, guards(at)));
            }
        }

        /** Players standing by a fire. Alone, only the distance counts, so that it is 0. */
        private long guards(Vec3 at) {
            List<LivingEntity> fighters = Picks.fighters(mob);
            double near = values.get("burnout_guard_radius");
            return fighters.size() < 2
                    ? 0
                    : fighters.stream()
                            .filter(foe -> !foe.isOnFire() && foe.position().closerThan(at, near))
                            .count();
        }

        /** Flames leaning from the fire to its core: this is what it wants. */
        private void showPull(Vec3 from) {
            Vec3 start = from.add(0, 0.7, 0);
            Vec3 way = core(mob).subtract(start);
            Vec3 speed = way.normalize().scale(0.12);
            for (double far = 0; far < way.length() - 0.5; far += 0.4) {
                Fx.fling(
                        level(), ParticleTypes.FLAME, start.add(way.normalize().scale(far)), speed);
            }
            Fx.ring(level(), Fx.EMBER.dust(1.5), from.add(0, 0.15, 0), 1, 16, 0);
        }

        /** Smoke and cold ash where the fire was. */
        private void smoke(int age) {
            Vec3 core = core(mob);
            // A thin wisp off its back: the dark core has to stay in sight.
            if (age % 5 == 0) {
                Vec3 back = Aim.point(mob, -grown(0.4), grown(1.6), 0);
                Fx.burst(level(), ParticleTypes.LARGE_SMOKE, back, 2, 0.1, 0.01);
                Fx.burst(level(), ParticleTypes.ASH, core, 8, grown(0.8), 0);
            }
            if (age % 16 == 8) {
                Fx.sound(level(), core, SoundEvents.LAVA_EXTINGUISH, 1.5, 0.5);
                Fx.sound(level(), core, SoundEvents.CREEPER_HURT, 1, 0.3);
            }
            if (remaining() == 10) {
                Fx.sound(level(), core, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.7);
            }
            if (remaining() < 10) {
                suck(level(), core, grown(2), 5);
            }
        }

        @Override
        void end(Ending ending) {
            for (int i = 0; i < FEARED.length; i++) {
                mob.setPathfindingMalus(FEARED[i], fear[i]);
            }
            if (ending == Ending.CUT_SHORT) {
                return;
            }
            mob.getNavigation().stop();
            if (ending == Ending.BROKEN) {
                relight();
            } else {
                burst(level(), core(mob), 1);
            }
        }

        /**
         * It caught: after a warning, a flare throws back whoever is close. It stands still and its
         * core glows up meanwhile, and a ring shows how far the flare will reach: a few blocks
         * beyond its body at every size, so there is always a way out.
         */
        private void relight() {
            Mob boss = mob;
            ServerLevel level = level();
            double radius = boss.getBbWidth() / 2 + values.get("burnout_relight_radius");
            double damage = values.get("burnout_relight_damage");
            int warning = Math.max(1, values.ticks("burnout_relight_warning_seconds"));
            // The animation is stretched over the warning.
            playAfter("relight", warning, warning + (worldEnder(boss) ? 30 : 25));
            Fx.sound(level, core(boss), SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 1.2);
            suck(level, core(boss), radius, 30);
            brace(boss, true);
            for (int tick = 0; tick < warning; tick++) {
                float lit = (float) tick / warning;
                boolean ring = tick % RING_EVERY == 0;
                Runnable warn =
                        () -> {
                            if (boss.isAlive() && !boss.isRemoved()) {
                                BossPoses.glow(boss, lit);
                                if (ring) {
                                    Vec3 floor = boss.position().add(0, 0.15, 0);
                                    Fx.warning(() ->
                                            Fx.ring(level, Fx.EMBER.dust(2), floor, radius, 48, 0));
                                }
                            }
                        };
                if (tick == 0) {
                    warn.run();
                } else {
                    Delayed.run(level, tick, warn);
                }
            }
            Delayed.run(
                    level,
                    warning,
                    () -> {
                        brace(boss, false);
                        if (boss.isAlive() && !boss.isRemoved()) {
                            BossPoses.glow(boss, 1);
                            flare(boss, radius, damage);
                        }
                    });
        }

        /** Keeps it where it is, so that the ring stays true. */
        private static void brace(Mob boss, boolean on) {
            AttributeInstance speed = boss.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) {
                return;
            }
            speed.removeModifier(BRACED);
            if (on) {
                speed.addTransientModifier(
                        new AttributeModifier(
                                BRACED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                boss.getNavigation().stop();
            }
        }

        private static void flare(Mob boss, double radius, double damage) {
            ServerLevel level = (ServerLevel) boss.level();
            Vec3 foot = boss.position();
            burst(level, core(boss), 2);
            Fx.shockwave(level, ParticleTypes.FLAME, foot.add(0, 0.3, 0), 40, radius * 0.13);
            Fx.sound(level, foot, SoundEvents.FIRECHARGE_USE, 3, 0.5);
            Fx.sound(level, foot, SoundEvents.GENERIC_EXPLODE.value(), 2, 1.2);
            for (LivingEntity other : Foes.in(boss, boss.getBoundingBox().inflate(radius))) {
                if (other.position().subtract(foot).horizontalDistance() <= radius
                        && boss.hasLineOfSight(other)) {
                    Foes.hurt(boss, other, damage, false);
                    Foes.push(other, foot, 1.1, 0.4);
                }
            }
        }
    }

    /** The roar as the core breaks further open. */
    private static final class Eruption extends Enrage {
        private Eruption() {
            super(Fx.EMBER, SoundEvents.RAVAGER_ROAR, 0.6, 22);
        }

        @Override
        int recovery(Attack attack) {
            return worldEnder(attack.mob) ? 28 : super.recovery(attack);
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            suck(attack.level(), core(attack.mob), 2.5, 4);
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            Mob mob = attack.mob;
            burst(attack.level(), core(mob), 1.5);
            Fx.column(attack.level(), ParticleTypes.FLAME, mob.position(), 4, 0.8, 40, 0.05);
            Fx.sound(attack.level(), mob.position(), SoundEvents.BLAZE_DEATH, 2, 0.5);
        }

        @Override
        void follow(Attack attack, int tick) {
            super.follow(attack, tick);
            if (tick % 2 == 0) {
                Fx.burst(attack.level(), ParticleTypes.LAVA, core(attack.mob), 3, 0.3, 0);
            }
        }
    }

    /** A ring as far out as the blast can hurt. */
    private static void showRadius(Attack attack, double power) {
        double charge = attack.mob instanceof Creeper creeper && creeper.isPowered() ? 2 : 1;
        AreaAttacks.ring(
                attack.level(), attack.mob.position(), ParticleTypes.FLAME, power * charge * 2, 64);
    }

    private static final class Cataclysm extends Move {
        private static final int PULSES = 2;
        // A blast's animation still runs this long after its burst.
        private static final int BLAST_END = 6;

        private Cataclysm() {
            super("cataclysm", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("cataclysm_range");
        }

        @Override
        void begin(Attack attack) {
            // Its swelling and flashing take exactly as long as the blast takes to come.
            ((CreeperAccessor) attack.mob).slop_mob_affixes$setFuse(attack.windUp);
            MobLooks.update(attack.mob);
            attack.mob.playSound(SoundEvents.CREEPER_PRIMED, 2, 0.5F);
            attack.mob.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ((Creeper) attack.mob).setSwellDir(1);
            ServerLevel level = attack.level();
            Vec3 core = core(attack.mob);
            double done = (double) tick / attack.windUp;
            suck(level, core, 3.5, 3 + (int) (done * 9));
            if (tick % 3 == 0) {
                // Rings that close on the core, faster as it fills.
                double radius = 0.4 + 2.6 * (1 - (tick * (1 + done) / 12) % 1);
                Fx.ring(level, Fx.EMBER.dust(0.8), core, radius, 10, tick * 0.2);
                Fx.burst(level, Fx.EMBER.dust(1.5), core, 1 + (int) (done * 3), 0.15, 0);
            }
            if (tick % 8 == 1) {
                Fx.sound(level, core, SoundEvents.WARDEN_HEARTBEAT, 2, 0.6 + done);
            }
            if (tick % 5 == 1) {
                showRadius(attack, attack.get("power"));
            }
        }

        @Override
        void strike(Attack attack) {
            blast(attack, attack.get("power"), 1);
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            burst(level, core(attack.mob), 3);
            Fx.shockwave(level, ParticleTypes.FLAME, foot.add(0, 0.2, 0), 48, 0.7);
            Fx.shockwave(level, ParticleTypes.LARGE_SMOKE, foot.add(0, 0.4, 0), 32, 0.5);
            Fx.column(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, foot, 4, 2, 30, 0.02);
            Fx.debris(level, foot, 60, 2);
            Fx.sound(level, foot, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 3, 0.5);
            Creeper creeper = (Creeper) attack.mob;
            creeper.setSwellDir(-1);
            // All its heat went into this, so it burns out as soon as the move is over.
            MoveSet.countMoves(creeper, attack.values.whole("heat"));
            BossPoses.glow(creeper, 0);
            Behaviors.forEach(creeper, (behavior, other) -> behavior.onBlast(creeper, other));
            if (MoveSet.isEnraged(creeper)) {
                attack.hurt.add(creeper); // marks that pulses follow, even if it heals
            }
        }

        private static boolean pulses(Attack attack) {
            return attack.hurt.contains(attack.mob);
        }

        private static int interval(Attack attack) {
            return Math.max(10, attack.values.ticks("pulse_windup_seconds"));
        }

        /** Until the last blast is over: after the pulses, if there are any. */
        private static int lasts(Attack attack) {
            return (pulses(attack) ? interval(attack) * PULSES : 0) + BLAST_END;
        }

        @Override
        int recovery(Attack attack) {
            return lasts(attack);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick % 3 == 0) {
                // Ash keeps falling where it went off.
                Vec3 above = attack.mob.position().add(0, 2, 0);
                Fx.burst(attack.level(), ParticleTypes.ASH, above, 30, 2.5, 0);
                Fx.burst(attack.level(), ParticleTypes.SMOKE, core(attack.mob), 4, 0.4, 0.02);
            }
            if (!pulses(attack)) {
                return;
            }
            int interval = interval(attack);
            double power = attack.values.get("pulse_power");
            if (tick % interval == 0) {
                blast(attack, power, attack.values.get("pulse_damage"));
                burst(attack.level(), core(attack.mob), 1.5);
                Fx.shockwave(
                        attack.level(),
                        ParticleTypes.FLAME,
                        attack.mob.position().add(0, 0.2, 0),
                        32,
                        0.45);
            }
            if (tick >= interval * PULSES) {
                return;
            }
            // The first pulse starts to build one tick after the main blast.
            if (tick == 1 || tick % interval == 0) {
                BossPoses.play(attack.mob, "pulse", tick == 1 ? interval - 1 : interval);
                attack.mob.playSound(SoundEvents.CREEPER_PRIMED, 2, 0.8F);
            }
            ((Creeper) attack.mob).setSwellDir(1);
            suck(attack.level(), core(attack.mob), 2.5, 4);
            if (tick % 5 == 1) {
                showRadius(attack, power);
            }
        }
    }

    /** Leaps at a marked spot and burns whatever it lands on. */
    static final class Lunge extends Move {
        private static final int LOCK_TICKS = 8;
        private static final int FLIGHT_TICKS = 13;
        private static final double HEIGHT = 0.5;
        // Blocks covered per block a tick of speed, measured for a leap this high. The ground
        // slows its first tick.
        private static final double REACH = 5.5;
        private static final double MAX_SPEED = 2.2;

        private Lunge() {
            super("lunge", 20);
        }

        /** Throws it at a spot on the ground. It is there after about two thirds of a second. */
        static void leap(Mob mob, Vec3 spot) {
            Vec3 way = spot.subtract(mob.position()).multiply(1, 0, 1);
            double speed = Math.min(way.length() / REACH, MAX_SPEED);
            mob.setDeltaMovement(way.normalize().scale(speed).add(0, HEIGHT, 0));
            mob.hasImpulse = true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return mob.onGround()
                    && distance >= values.get("lunge_min_range")
                    && distance <= values.get("lunge_max_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BLAZE_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            if (tick % 4 == 1) {
                AreaAttacks.ring(attack.level(), attack.spot, ParticleTypes.SMALL_FLAME, 1.5, 16);
                Fx.star(
                        attack.level(),
                        Fx.EMBER.dust(1),
                        attack.spot.add(0, 0.15, 0),
                        1.2,
                        3,
                        1,
                        0.4,
                        tick * 0.1);
                Fx.debris(attack.level(), attack.mob.position(), 6, 0.6);
            }
            suck(attack.level(), core(attack.mob), 2, 3);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            leap(mob, attack.spot);
            mob.playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
            burst(attack.level(), mob.position().add(0, 0.3, 0), 1);
            Fx.debris(attack.level(), mob.position(), 30, 0.8);
            // It fills in behind the leap and keeps burning for a moment.
            Smoulder.leave(attack, attack.spots);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick > FLIGHT_TICKS) {
                return;
            }
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Fx.particles(
                    level,
                    ParticleTypes.LAVA,
                    mob.getX(),
                    mob.getY(0.5),
                    mob.getZ(),
                    3,
                    .3,
                    .3,
                    .3,
                    0);
            Fx.burst(level, ParticleTypes.FLAME, mob.position().add(0, 0.8, 0), 10, 0.3, 0.02);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, mob.position().add(0, 0.8, 0), 3, 0.3, 0);
            attack.spots.add(Aim.ground(mob, mob.position()));
            if (tick == FLIGHT_TICKS) {
                burst(level, mob.position().add(0, 0.3, 0), 1.2);
                Fx.shockwave(level, ParticleTypes.FLAME, mob.position().add(0, 0.2, 0), 24, 0.3);
                Fx.debris(level, mob.position(), 40, 1);
                Fx.sound(level, mob.position(), SoundEvents.GENERIC_EXPLODE.value(), 1, 0.6);
            }
            for (LivingEntity victim :
                    level.getEntitiesOfClass(
                            LivingEntity.class,
                            mob.getBoundingBox().inflate(0.4),
                            other -> Foes.isFoe(mob, other))) {
                if (attack.hurt.add(victim)
                        && AreaAttacks.melee(mob, victim, attack.get("damage"))) {
                    victim.igniteForSeconds((float) attack.get("fire_seconds"));
                }
            }
        }
    }

    private static final class Headbutt extends Move {
        private Headbutt() {
            super("headbutt", 20);
        }

        @Override
        int windUp(Mob mob, Values values) {
            return headbuttWarning(AffixedMobs.get(mob).tier(), values);
        }

        @Override
        int recovery(Attack attack) {
            return worldEnder(attack.mob) ? 24 : super.recovery(attack);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.inReach(mob, target, values.get("headbutt_reach"));
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.CREEPER_HURT, 1.5F, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            // Draw embers into the rising or sinking chest. The old mouth position
            // is out in empty air when World-Ender stands up on its hind legs.
            Mob mob = attack.mob;
            double loaded = Math.sin(Math.PI * Math.min(1, tick / (0.8 * attack.windUp)) / 2);
            Vec3 ribs =
                    worldEnder(mob) ? Aim.point(mob, 0.24, 1.4, 0) : Aim.point(mob, 0.08, 0.52, 0);
            suck(attack.level(), core(mob).lerp(ribs, loaded * loaded), 1, 2);
        }

        @Override
        void strike(Attack attack) {
            attack.mob.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.6F);
            attack.mob.playSound(SoundEvents.BLAZE_HURT, 1.5F, 0.5F);
            Vec3 chin = Aim.point(attack.mob, 1.8, worldEnder(attack.mob) ? 0.22 : 0.48, 0);
            burst(attack.level(), Aim.stop(attack.mob, core(attack.mob), chin), 0.6);
            if (attack.reachable()
                    && AreaAttacks.inReach(attack.mob, attack.target, attack.get("reach"))
                    && attack.mob.hasLineOfSight(attack.target)) {
                AreaAttacks.melee(
                        attack.mob,
                        attack.target,
                        headbuttDamage(AffixedMobs.get(attack.mob).tier(), attack.values));
            }
        }
    }

    /**
     * A short, wide cone of fire from its split jaw. It stops turning well before it strikes and
     * stays put, so the way out is to the side or behind.
     */
    private static final class MagmaBreath extends Move {
        private static final int LOCK_TICKS = 10;
        private static final int HURT_TICKS = 10;
        // The animation still runs this long after the fire stops.
        private static final int TAIL = 16;

        private MagmaBreath() {
            super("magma_breath", TAIL);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("magma_breath_range");
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + TAIL;
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void begin(Attack attack) {
            aim(attack);
            attack.mob.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.6F);
            attack.mob.playSound(SoundEvents.BLAZE_AMBIENT, 2, 0.4F);
        }

        /** Level with the ground, toward the target. */
        private static void aim(Attack attack) {
            Vec3 way =
                    attack.reachable()
                            ? attack.target.position().subtract(attack.mob.position())
                            : Vec3.directionFromRotation(0, attack.mob.getYRot());
            attack.aim = way.multiply(1, 0, 1).normalize();
        }

        /** A point on the ground of the cone: from -1 at one edge to 1 at the other. */
        private static Vec3 spot(Attack attack, double across, double far) {
            Vec3 way = Aim.fan(attack.aim, across * attack.get("angle_degrees") / 2);
            return attack.mob.position().add(way.scale(far));
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                aim(attack);
            }
            ServerLevel level = attack.level();
            suck(level, mouth(attack.mob), 1.8, 4);
            if (tick % 4 == 1) {
                double range = attack.get("range");
                for (double far = 1; far <= range; far += 0.6) {
                    for (int edge = -1; edge <= 1; edge += 2) {
                        Vec3 at = Aim.ground(attack.mob, spot(attack, edge, far));
                        Fx.dot(level, Fx.EMBER.dust(1.6), at.add(0, 0.15, 0));
                    }
                }
                for (int i = -4; i <= 4; i++) {
                    Vec3 at = Aim.ground(attack.mob, spot(attack, i / 4.0, range));
                    Fx.dot(level, ParticleTypes.SMALL_FLAME, at.add(0, 0.2, 0));
                }
            }
            if (tick % 6 == 1) {
                double pitch = 0.5 + (double) tick / attack.windUp;
                Fx.sound(level, attack.mob.position(), SoundEvents.FIRE_AMBIENT, 3, pitch);
            }
        }

        @Override
        void strike(Attack attack) {
            attack.mob.playSound(SoundEvents.ENDER_DRAGON_SHOOT, 2, 0.5F);
            pour(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick < attack.ticks("seconds")) {
                pour(attack, tick);
            }
        }

        private static void pour(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            var random = level.getRandom();
            Vec3 mouth = mouth(mob);
            double range = attack.get("range");
            for (int i = 0; i < 12; i++) {
                Vec3 to =
                        spot(attack, random.nextDouble() * 2 - 1, range)
                                .add(0, random.nextDouble() - 0.3, 0);
                Vec3 way = to.subtract(mouth);
                // Fire near the mouth, and more that flies the length of the cone.
                Fx.fling(level, ParticleTypes.FLAME, mouth, way.scale(0.07));
                Vec3 at = mouth.lerp(to, random.nextDouble());
                Fx.fling(level, ParticleTypes.FLAME, at, way.scale(0.02));
            }
            if (tick % 3 == 0) {
                for (int i = 0; i < 4; i++) {
                    Vec3 at =
                            spot(
                                    attack,
                                    random.nextDouble() * 2 - 1,
                                    1 + random.nextDouble() * (range - 1));
                    Fx.burst(level, ParticleTypes.LAVA, at.add(0, 0.2, 0), 1, 0.2, 0);
                    Fx.burst(level, ParticleTypes.LARGE_SMOKE, at.add(0, 0.8, 0), 2, 0.3, 0.02);
                }
            }
            if (tick % 5 == 0) {
                Fx.sound(level, mouth, SoundEvents.FIRECHARGE_USE, 2, 0.5);
                Fx.sound(level, mouth.add(attack.aim.scale(3)), SoundEvents.BLAZE_BURN, 3, 0.6);
            }
            burn(attack);
        }

        private static void burn(Attack attack) {
            Mob mob = attack.mob;
            double range = attack.get("range");
            double half = Math.toRadians(attack.get("angle_degrees") / 2);
            Vec3 inside = core(mob);
            for (LivingEntity victim :
                    Foes.in(mob, mob.getBoundingBox().inflate(range + 1, 2, range + 1))) {
                Vec3 to = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                Vec3 middle = victim.getBoundingBox().getCenter();
                if (to.length() <= range
                        && Math.abs(victim.getY() - mob.getY()) < 2
                        && Math.acos(Mth.clamp(to.normalize().dot(attack.aim), -1, 1)) <= half
                        && Aim.stop(mob, inside, middle).equals(middle)
                        && attack.mayHurt(victim, HURT_TICKS)
                        && Foes.hurt(mob, victim, attack.get("damage"), false)) {
                    victim.igniteForSeconds((float) attack.get("fire_seconds"));
                }
            }
        }
    }

    /** Lobs gobs of magma onto marked places, where they stay as burning pools. */
    static final class EmberSpit extends Move {
        private static final int LOCK_TICKS = 10;
        private static final int BETWEEN = 4;
        // A longer recovery must not launch extra gobs with a custom count.
        private static final int LAST_LAUNCH = 16;
        private static final double GRAVITY = 0.05;

        private EmberSpit() {
            super("ember_spit", 28);
        }

        @Override
        int recovery(Attack attack) {
            return worldEnder(attack.mob) ? 32 : super.recovery(attack);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("ember_spit_min_range")
                    && distance <= values.get("ember_spit_range");
        }

        /** One on the target and the rest to both sides of it, across the line of fire. */
        private static void mark(Attack attack, Vec3 center) {
            Vec3 side =
                    Fx.side(center.subtract(attack.mob.position()).multiply(1, 0, 1).normalize());
            attack.spots.clear();
            // A gob for each player it is shared between, and the rest beside the first.
            List<LivingEntity> players = attack.shared();
            int meant = players.size() < 2 ? 1 : Math.min(players.size(), Picks.SPREAD_MOST);
            for (int i = 0; i < attack.whole("count"); i++) {
                if (i > 0 && i < meant) {
                    attack.spots.add(Aim.ground(attack.mob, players.get(i).position()));
                    continue;
                }
                int place = i == 0 ? 0 : i - meant + 1;
                double out = (place + 1) / 2 * (place % 2 == 0 ? -1 : 1) * attack.get("spread");
                attack.spots.add(Aim.ground(attack.mob, center.add(side.scale(out))));
            }
        }

        @Override
        void begin(Attack attack) {
            mark(attack, attack.spot);
            attack.mob.playSound(SoundEvents.LAVA_AMBIENT, 3, 0.5F);
            attack.mob.playSound(SoundEvents.CREEPER_HURT, 2, 0.4F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                mark(attack, attack.target.position());
            }
            ServerLevel level = attack.level();
            suck(level, mouth(attack.mob), 1.2, 3);
            if (tick % 4 == 1) {
                for (Vec3 spot : attack.spots) {
                    Vec3 at = spot.add(0, 0.15, 0);
                    Fx.ring(level, ParticleTypes.SMALL_FLAME, at, attack.get("zone_radius"), 14, 0);
                    Fx.dot(level, Fx.EMBER.dust(2), at);
                    Fx.ring(level, Fx.EMBER.dust(1.5), at, attack.get("zone_radius"), 14, 0.22);
                }
                Fx.sound(level, attack.mob.position(), SoundEvents.LAVA_POP, 3, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            spit(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= LAST_LAUNCH && tick % BETWEEN == 0) {
                spit(attack, tick / BETWEEN);
            }
        }

        private static void spit(Attack attack, int index) {
            if (index >= attack.spots.size()) {
                return;
            }
            float fire = (float) attack.get("fire_seconds");
            lob(attack, mouth(attack.mob), attack.spots.get(index), fire, 1);
        }

        /** Throws one gob from a mouth onto a spot, where it leaves a pool. */
        static void lob(Attack attack, Vec3 from, Vec3 spot, float poolFire, double size) {
            int flight = Math.max(1, attack.ticks("flight_seconds"));
            // A little under the ground, so that it lands on it and not just above.
            Vec3 way = spot.subtract(from).subtract(0, 0.2, 0);
            double rise = (way.y + GRAVITY * flight * (flight + 1) / 2) / flight;
            Vec3 velocity = new Vec3(way.x / flight, rise, way.z / flight);
            new Gob(attack, from, velocity, spot, flight + 20, poolFire, size).launch();
            burst(attack.level(), from, 0.4 * size);
            Fx.sound(attack.level(), from, SoundEvents.LLAMA_SPIT, 2 * size, 0.5);
            Fx.sound(attack.level(), from, SoundEvents.BLAZE_SHOOT, 1.5 * size, 0.5);
        }
    }

    private static final class Gob extends Bolt {
        private final Vec3 mark;
        private final double damage;
        private final double poolRadius;
        private final double poolDamage;
        private final int poolTicks;
        private final float fireSeconds;
        private final float poolFireSeconds;
        private final double size;

        private Gob(
                Attack attack,
                Vec3 from,
                Vec3 velocity,
                Vec3 mark,
                int life,
                float poolFire,
                double size) {
            super(attack.mob, from, velocity);
            this.gravity = EmberSpit.GRAVITY;
            this.radius = 0.35;
            this.life = life;
            this.mark = mark;
            this.poolFireSeconds = poolFire;
            this.size = size;
            damage = attack.get("damage");
            poolRadius = attack.get("zone_radius");
            poolDamage = attack.get("zone_damage");
            poolTicks = attack.ticks("zone_seconds");
            fireSeconds = (float) attack.get("fire_seconds");
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            Fx.burst(level, Fx.EMBER.fading(3.5 * size), to, (int) (5 * size), 0.12 * size, 0);
            Fx.burst(level, ParticleTypes.FLAME, to, (int) (4 * size), 0.12 * size, 0.01);
            Fx.burst(level, ParticleTypes.LAVA, to, 1, 0, 0);
            Fx.dot(level, ParticleTypes.LARGE_SMOKE, from);
            if (age % 4 == 1) {
                Fx.ring(level, ParticleTypes.SMALL_FLAME, mark.add(0, 0.15, 0), poolRadius, 14, 0);
            }
        }

        @Override
        protected void hit(LivingEntity victim) {
            if (Foes.hurt(caster, victim, damage, true)) {
                victim.igniteForSeconds(fireSeconds);
            }
            splash();
        }

        @Override
        protected void land() {
            splash();
        }

        private void splash() {
            Vec3 at = Aim.ground(caster, position);
            burst(level, at.add(0, 0.2, 0), 0.8 * size);
            Fx.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.6 * size, 1.4);
            Fx.sound(level, at, SoundEvents.LAVA_EXTINGUISH, size, 0.6);
            Pool pool =
                    new Pool(caster, at, poolRadius, poolTicks, poolDamage, poolFireSeconds, size);
            pool.open();
            remember(caster, pool);
        }
    }

    private static final class Pool extends Zone implements Embers {
        private final double damage;
        private final float fireSeconds;
        private long shown;
        private boolean out;
        private final double size;

        private Pool(
                Mob caster,
                Vec3 center,
                double radius,
                int life,
                double damage,
                float fire,
                double size) {
            super(caster, center, radius, life, 10);
            this.damage = damage;
            this.fireSeconds = fire;
            this.size = size;
            this.shown = level.getGameTime();
        }

        @Override
        public boolean burning() {
            return !out && age < life && level.getGameTime() - shown <= 1;
        }

        @Override
        public List<Vec3> snuff(Vec3 from, double within) {
            if (!center.closerThan(from, within)) {
                return List.of();
            }
            out = true;
            age = life; // gone after its next tick
            return List.of(center);
        }

        @Override
        public List<Vec3> spots() {
            return List.of(center);
        }

        @Override
        public double radius() {
            return radius;
        }

        @Override
        protected void show() {
            if (out) {
                return;
            }
            shown = level.getGameTime();
            Vec3 at = center.add(0, 0.1, 0);
            if (age % 4 == 1) {
                Fx.ring(level, Fx.EMBER.fading(1.6 * size), at, radius, 16, age * 0.05);
                Fx.burst(
                        level,
                        ParticleTypes.SMALL_FLAME,
                        at,
                        (int) (8 * size),
                        radius * 0.45,
                        0.005);
                Fx.burst(level, Fx.EMBER.shade(3 * size), at, (int) (6 * size), radius * 0.45, 0);
            }
            if (age % 7 == 0) {
                Fx.burst(level, ParticleTypes.LAVA, at, 1, radius * 0.4, 0);
                Fx.burst(level, ParticleTypes.SMOKE, at, (int) (4 * size), radius * 0.45, 0.02);
                Fx.sound(level, at, SoundEvents.LAVA_POP, size, 0.7);
            }
        }

        @Override
        protected void touch(LivingEntity victim) {
            if (!out && Foes.hurt(caster, victim, damage, false) && fireSeconds > 0) {
                victim.igniteForSeconds(fireSeconds);
            }
        }
    }

    /**
     * Stamps, and a crack runs along the ground toward the target, erupting a block further each
     * tick. Enraged, it forks into several.
     */
    static final class Fissure extends Move {
        private static final int LOCK_TICKS = 10;
        private static final double FIRST = 1.5;

        private Fissure() {
            super("fissure", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return mob.onGround()
                    && distance >= values.get("fissure_min_range")
                    && distance <= values.get("fissure_range");
        }

        @Override
        int recovery(Attack attack) {
            // Long enough for the crack to reach its end.
            return Math.max(super.recovery(attack), (int) attack.get("range") + 1);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        /**
         * Where it will erupt. {@code spot} is where it starts from. It stops at walls, at drops
         * and at the edge of the world's ground.
         */
        private static void trace(Attack attack, Vec3 toward) {
            Mob mob = attack.mob;
            attack.spot = mob.position();
            Vec3 ahead = toward.multiply(1, 0, 1).normalize();
            int cracks = MoveSet.isEnraged(mob) ? attack.whole("enraged_cracks") : 1;
            attack.spots.clear();
            // The forks go toward other players, where there are any.
            List<LivingEntity> others = new ArrayList<>(Picks.fighters(mob));
            others.remove(attack.target);
            others.removeIf(other -> mob.distanceTo(other) > attack.get("range"));
            for (int crack = 0; crack < cracks; crack++) {
                double turn = (crack + 1) / 2 * (crack % 2 == 0 ? -1 : 1);
                Vec3 way =
                        crack > 0 && crack <= others.size()
                                ? others.get(crack - 1)
                                        .position()
                                        .subtract(attack.spot)
                                        .multiply(1, 0, 1)
                                        .normalize()
                                : Aim.fan(ahead, turn * attack.get("fork_degrees"));
                crack(attack, way, FIRST, attack.get("range"));
            }
        }

        /**
         * Adds the spots of one crack, a block apart, from {@code first} to {@code end} blocks from
         * {@code attack.spot} along a level direction.
         */
        static void crack(Attack attack, Vec3 way, double first, double end) {
            Mob mob = attack.mob;
            Vec3 last = attack.spot;
            for (double far = first; far <= end; far++) {
                Vec3 level = attack.spot.add(way.scale(far)).multiply(1, 0, 1);
                Vec3 probe = level.add(0, last.y, 0);
                BlockHitResult ground =
                        mob.level()
                                .clip(
                                        Aim.clip(
                                                probe.add(0, 1.2, 0),
                                                probe.subtract(0, 1.5, 0),
                                                mob));
                if (ground.getType() == HitResult.Type.MISS || ground.isInside()) {
                    break;
                }
                Vec3 next = ground.getLocation();
                Vec3 over = last.add(0, 1.2, 0);
                if (!Aim.stop(mob, over, next.add(0, 1.2, 0)).equals(next.add(0, 1.2, 0))) {
                    break;
                }
                attack.spots.add(next);
                last = next;
            }
        }

        @Override
        void begin(Attack attack) {
            trace(attack, attack.aim);
            attack.mob.playSound(SoundEvents.RAVAGER_ATTACK, 2, 0.5F);
            attack.mob.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 2, 0.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                trace(attack, attack.target.position().subtract(attack.mob.position()));
            }
            ServerLevel level = attack.level();
            suck(level, attack.mob.position().add(0, 0.2, 0), 1.6, 2);
            if (tick % 4 == 1) {
                showCrack(attack, tick, 1);
            }
        }

        /** The marks over the spots, every few ticks of the warning. */
        static void showCrack(Attack attack, int tick, double size) {
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            for (Vec3 spot : attack.spots) {
                Vec3 at = spot.add(0, 0.15, 0);
                Vec3 ahead = spot.subtract(attack.spot).multiply(1, 0, 1).normalize();
                Vec3 side = Fx.side(ahead).scale(radius);
                Vec3 back = at.subtract(ahead.scale(0.5));
                Vec3 on = at.add(ahead.scale(0.5));
                // The edges show how wide it is, the jagged middle where it runs.
                for (Vec3 edge : new Vec3[] {side, side.reverse()}) {
                    Fx.line(level, Fx.EMBER.dust(1.4 * size), back.add(edge), on.add(edge), 0.5);
                }
                Fx.crackle(level, Fx.EMBER.shade(2 * size), back, on, 0.3, 0.25);
                Fx.dot(level, ParticleTypes.SMALL_FLAME, at.offsetRandom(level.getRandom(), 0.6F));
                if (tick % 8 == 1) {
                    Fx.debris(level, spot, 3, 0.3);
                }
            }
            Fx.sound(level, attack.mob.position(), SoundEvents.GRAVEL_BREAK, 3 * size, 0.5);
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            Fx.shockwave(level, ParticleTypes.LARGE_SMOKE, foot.add(0, 0.2, 0), 24, 0.35);
            Fx.debris(level, foot, 40, 1);
            Fx.sound(level, foot, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6);
            // The crack stays hot behind the eruptions.
            Smoulder.leave(attack, new ArrayList<>(attack.spots));
            erupt(attack, 0, FIRST, 1);
        }

        @Override
        void follow(Attack attack, int tick) {
            erupt(attack, tick, FIRST, 1);
        }

        /** The spots that lie {@code step} blocks after the first one go up. */
        static void erupt(Attack attack, int step, double first, double size) {
            ServerLevel level = attack.level();
            boolean heard = false;
            for (Vec3 spot : attack.spots) {
                double far = spot.subtract(attack.spot).horizontalDistance();
                if (Math.round(far - first) != step) {
                    continue;
                }
                Fx.column(level, ParticleTypes.LAVA, spot, size, 0.8 * size, (int) (5 * size), 0);
                Fx.column(
                        level,
                        ParticleTypes.FLAME,
                        spot,
                        3 * size,
                        0.6 * size,
                        (int) (18 * size),
                        0.08);
                Fx.column(
                        level,
                        ParticleTypes.LARGE_SMOKE,
                        spot,
                        2.5 * size,
                        size,
                        (int) (6 * size),
                        0.04);
                Fx.debris(level, spot, (int) (16 * size), 0.5);
                if (!heard) {
                    heard = true;
                    Fx.sound(level, spot, SoundEvents.GENERIC_EXPLODE.value(), 0.8 * size, 0.7);
                    Fx.sound(level, spot, SoundEvents.BASALT_BREAK, 2 * size, 0.5);
                }
                double radius = attack.get("radius");
                for (LivingEntity victim : Foes.within(attack.mob, spot, radius, 1.5)) {
                    // Once a move, though forks overlap near its feet.
                    if (attack.hurt.add(victim)
                            && Foes.hurt(attack.mob, victim, attack.get("damage"), true)) {
                        Foes.push(victim, spot, 0.15, attack.get("lift"));
                    }
                }
            }
        }
    }
}
