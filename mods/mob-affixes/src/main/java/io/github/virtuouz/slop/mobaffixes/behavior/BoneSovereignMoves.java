package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.math.Transformation;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ScalableParticleOptionsBase;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Bone Sovereign: a dead king who shoots, commands a guard and raises bone from the ground.
 * When what holds him together gives out, only his frightened skull is left: see {@link Unstrung}.
 */
final class BoneSovereignMoves extends MoveSet {
    static final double SIZE = 1.2;

    // Old bone, for the ribs and skulls that the cold glow alone wouldn't show.
    private static final ParticleOptions BONE =
            new DustParticleOptions(Vec3.fromRGB24(0xD8D0B8).toVector3f(), 1.6F);
    private static final ParticleOptions BONE_CHIPS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

    // The crown that the fleeing skull still wears.
    private static final Vector3f ROSE = Vec3.fromRGB24(0xC8387C).toVector3f();
    private static final ParticleOptions GILT =
            new DustParticleOptions(Vec3.fromRGB24(0xD9B450).toVector3f(), 0.9F);

    private static final ResourceLocation WARD = SlopMobAffixes.id("bone_ward");
    private static final ResourceLocation SIGHT = SlopMobAffixes.id("bone_sight");
    private static final double GUARD_PULL = 0.07; // blocks a tick, added each tick
    private static final int STRAY_TICKS = 60;

    /**
     * How long a guard has been out of reach. In a class of its own, to be made when first used.
     */
    private static final class Strayed {
        private static final AttachmentType<Integer> TICKS =
                AttachmentRegistry.create(SlopMobAffixes.id("guard_strayed"));
    }

    BoneSovereignMoves() {
        super(
                SIZE,
                new Crowning(),
                List.of(
                        new AimedArrow(),
                        new RoyalGuard(),
                        new ArrowRain(),
                        new SoulLance(),
                        new BonePrison()));
    }

    /** Called at start: a saved skull must not be loaded before what it saved is known. */
    static void register() {
        Unstrung.register();
    }

    // The Leviathan heaves itself out of the ground.
    @Override
    protected int arrivalTicks(Mob mob) {
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR ? 50 : 0;
    }

    @Override
    protected void arriving(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        BlockState ground = level.getBlockState(mob.blockPosition().below());
        if (!ground.isAir()) {
            Fx.burst(
                    level,
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    mob.position().add(0, 0.3, 0),
                    160,
                    2,
                    0.2);
        }
        Fx.sound(level, mob.position(), SoundEvents.WARDEN_EMERGE, 3, 0.6);
    }

    @Override
    public void tick(Mob mob, Values values) {
        // A sniper has to see far.
        AttributeInstance sight = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (sight != null && !sight.hasModifier(SIGHT)) {
            sight.addTransientModifier(
                    new AttributeModifier(
                            SIGHT,
                            Math.max(0, values.get("sight_range") - sight.getValue()),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        guard(mob, values);
        super.tick(mob, values);
        // After a restart or an unload that caught him as a skull.
        Unstrung.recover(mob);
    }

    @Override
    protected Exposure newExposure() {
        return new Unstrung();
    }

    /** While a guard of his lives, nothing shot or thrown can harm him. */
    @Override
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        boolean shot =
                source.is(DamageTypeTags.IS_PROJECTILE)
                        || source.getDirectEntity() instanceof Projectile;
        if (!shot || Summons.of(mob).isEmpty()) {
            return 1;
        }
        double let = values.get("ward_projectile_multiplier");
        if (let < 1) {
            ServerLevel level = (ServerLevel) mob.level();
            Entity missile = source.getDirectEntity();
            Vec3 middle = mob.getBoundingBox().getCenter();
            Vec3 at =
                    missile == null
                            ? middle
                            : middle.add(missile.position().subtract(middle).normalize());
            Fx.burst(level, tint(mob, ParticleTypes.ELECTRIC_SPARK), at, 16, 0.1, 0.25);
            Fx.burst(level, tint(mob, Fx.COLD.fading(1.4)), at, 14, 0.25, 0);
            Fx.burst(level, BONE_CHIPS, at, 8, 0.1, 0.1);
            Fx.sound(level, at, SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6);
            Fx.sound(level, at, SoundEvents.SHIELD_BLOCK, 1, 1.6);
        }
        return let;
    }

    /** Shows the ward and keeps the guards close. */
    private static void guard(Mob mob, Values values) {
        List<Mob> guards = Summons.of(mob);
        // The modifier keeps arrows from pushing him, and remembers that the ward was up.
        AttributeInstance steady = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (steady == null) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 middle = mob.getBoundingBox().getCenter();
        // A weak state breaks the ward even while guards live.
        boolean warded = !guards.isEmpty() && !MoveSet.isUnprotected(mob);
        if (!warded && steady.removeModifier(WARD)) {
            Fx.burst(level, tint(mob, Fx.COLD.fading(2)), middle, 50, 0.8, 0);
            Fx.burst(level, tint(mob, ParticleTypes.ELECTRIC_SPARK), middle, 40, 0.6, 0.4);
            Fx.sound(level, middle, SoundEvents.GLASS_BREAK, 3, 0.5);
            Fx.sound(level, middle, SoundEvents.SKELETON_HURT, 3, 0.5);
        }
        if (guards.isEmpty()) {
            return;
        }
        if (warded && !steady.hasModifier(WARD)) {
            steady.addTransientModifier(
                    new AttributeModifier(WARD, 1, AttributeModifier.Operation.ADD_VALUE));
            Fx.sound(level, middle, SoundEvents.BEACON_ACTIVATE, 2, 0.6);
        }
        // His own guards' stray arrows must not turn them on each other.
        if (guards.contains(mob.getTarget())) {
            mob.setTarget(null);
        }
        long time = level.getGameTime();
        double leash = values.get("guard_leash");
        for (Mob guard : guards) {
            if (guard.level() != level) {
                continue;
            }
            if (guard.getTarget() == mob || guard.getTarget() == null) {
                guard.setTarget(mob.getTarget());
            }
            // A guard that jumped to a fleeing skull would take the players' chance away.
            if (MoveSet.exposure(mob, Unstrung.class) == null) {
                recall(mob, guard, leash);
            } else {
                guard.removeAttached(Strayed.TICKS);
            }
            Vec3 back = mob.position().subtract(guard.position()).multiply(1, 0, 1);
            if (back.length() > leash) {
                // Their own AI would walk them off, so the thread drags them back.
                Vec3 pull = back.normalize().scale(GUARD_PULL);
                guard.setDeltaMovement(guard.getDeltaMovement().add(pull));
                if (guard.horizontalCollision && guard.onGround()) {
                    guard.getJumpControl().jump();
                }
            }
            if (warded && time % 4 == 0) {
                Vec3 to = guard.getBoundingBox().getCenter();
                Fx.line(level, tint(mob, Fx.COLD.dust(1)), middle, to, 0.5);
                Fx.dot(
                        level,
                        tint(mob, ParticleTypes.SOUL_FIRE_FLAME),
                        middle.lerp(to, (time % 20) / 20.0));
            }
        }
        if (warded && time % 4 == 0) {
            double turn = time * 0.06;
            double wide = mob.getBbWidth() / 2 + 0.7;
            Fx.ring(
                    level,
                    tint(mob, Fx.COLD.dust(1.2)),
                    middle.add(0, -1, 0),
                    wide * 0.75,
                    10,
                    turn);
            Fx.ring(level, tint(mob, Fx.COLD.dust(1.2)), middle, wide, 14, -turn);
            Fx.ring(
                    level,
                    tint(mob, Fx.COLD.dust(1.2)),
                    middle.add(0, 1, 0),
                    wide * 0.75,
                    10,
                    turn);
            Fx.ring(
                    level,
                    tint(mob, ParticleTypes.ELECTRIC_SPARK),
                    middle.add(0, 0.5, 0),
                    wide,
                    4,
                    turn * 3);
        }
    }

    /**
     * He falls into a heap, and his crowned skull flees while the bones are too weak to follow. The
     * boss himself is the skull: the same mob, shrunk. Then the bones fly to wherever it got to and
     * he stands up there. Enough damage cracks the crown, which makes that take much longer.
     */
    private static final class Unstrung extends Exposure {
        /** Where he last fit at full size, kept in case the world is saved while he is a skull. */
        private static final AttachmentType<Vec3> SAFE =
                AttachmentRegistry.createPersistent(SlopMobAffixes.id("unstrung_safe"), Vec3.CODEC);

        private static final ResourceLocation NO_SHOVE = SlopMobAffixes.id("unstrung_no_shove");
        // Where players are noticed, further than the skull can get from them.
        private static final double NOTICE = 32;
        // Two or more this close on different sides have it surrounded.
        private static final double SURROUND = 4;
        // His guards split between those this close.
        private static final double GUARDED_OFF = 12;
        private static final int LEAP_TICKS = 12;
        private static final int LEAP_REST_TICKS = 60;
        private static final int BONES_FLY_TICKS = 12;

        private final List<Display.BlockDisplay> bones = new ArrayList<>();
        private Vec3 heap;
        private Vec3 safe;
        private Vec3 last;
        private EntityDimensions whole;
        private int rebuildAt;
        private boolean shrunk;
        private boolean rebuilding;
        private boolean cracked;
        // Set as he falls apart, so that it doesn't move while players hit the skull.
        private double groupNeed;
        private boolean running;
        private int beat;
        private int stalls;
        private double walked;
        private int leaping;
        private int leapReady;

        static void register() {
            // Loading the class registers the attachment.
        }

        @Override
        boolean followsAggro() {
            return false; // he only flees, whoever hurts him
        }

        @Override
        Control control() {
            return rebuilding || age() < values.ticks("unstrung_collapse_seconds")
                    ? Control.HELD
                    : Control.STEERED;
        }

        @Override
        int length() {
            return values.ticks("unstrung_collapse_seconds")
                    + values.ticks("vulnerable_seconds")
                    + values.ticks("unstrung_rebuild_seconds");
        }

        /** Once the bones are on their way back, he is only as open as ever unless cracked. */
        @Override
        double damageMultiplier(DamageSource source) {
            return rebuilding && !cracked ? 1 : values.get("vulnerable_damage_multiplier");
        }

        @Override
        void begin() {
            groupNeed = Fight.threshold(mob);
            rebuildAt =
                    values.ticks("unstrung_collapse_seconds") + values.ticks("vulnerable_seconds");
            heap = Aim.ground(mob, mob.position());
            safe = heap;
            whole = mob.getDimensions(mob.getPose());
            mob.setDeltaMovement(Vec3.ZERO);
            int ticks = values.ticks("unstrung_collapse_seconds");
            play("collapse", ticks, ticks);
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.sound(level(), middle, SoundEvents.SKELETON_DEATH, 3, 0.5);
            Fx.sound(level(), middle, SoundEvents.SKELETON_HORSE_DEATH, 2, 0.7);
        }

        @Override
        void tick(int age) {
            int collapse = values.ticks("unstrung_collapse_seconds");
            protect();
            if (age < collapse) {
                // Bones rain off him.
                if (age % 3 == 0) {
                    Vec3 middle = mob.getBoundingBox().getCenter();
                    Fx.burst(level(), BONE_CHIPS, middle, 16, 0.4, 0.1);
                    Fx.sound(level(), middle, SoundEvents.BONE_BLOCK_BREAK, 2, 0.6 + age * 0.03);
                }
                return;
            }
            if (!shrunk && !rebuilding) {
                unstring();
            }
            mark();
            if (age >= rebuildAt) {
                if (!rebuilding) {
                    rebuild();
                }
                knit(age - rebuildAt);
            } else {
                flee();
            }
        }

        /** The body drops as a heap, and what is left of him is the skull. */
        private void unstring() {
            shrunk = true;
            buildHeap();
            mob.getAttribute(Attributes.SCALE)
                    .addTransientModifier(
                            new AttributeModifier(
                                    Behaviors.UNSTRUNG_SIZE,
                                    values.get("unstrung_height") - 1,
                                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.refreshDimensions();
            // A blow would send so small a thing flying, out of reach or into danger.
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE)
                    .addTransientModifier(
                            new AttributeModifier(
                                    NO_SHOVE, 1, AttributeModifier.Operation.ADD_VALUE));
            mob.setAttached(SAFE, safe);
            Vec3 at = mob.position();
            Fx.burst(level(), BONE_CHIPS, at.add(0, 0.5, 0), 60, 0.6, 0.15);
            Fx.burst(level(), tint(mob, ParticleTypes.SOUL), at.add(0, 0.4, 0), 20, 0.4, 0.05);
            Fx.sound(level(), at, SoundEvents.BONE_BLOCK_BREAK, 3, 0.4);
            cackle();
            running = true;
            last = at;
            run();
        }

        private void buildHeap() {
            // Thin bones lying about and a few knuckles, low enough that the skull shows over them.
            // The King's lie on his torn mantle, the Leviathan's among its broken antlers.
            boolean star = AffixedMobs.get(mob).tier() == Tier.NETHER_STAR;
            BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
            BlockState dark =
                    (star ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.STRIPPED_OAK_WOOD)
                            .defaultBlockState();
            BlockState under =
                    (star ? Blocks.SOUL_SOIL : Blocks.RED_NETHER_BRICKS).defaultBlockState();
            piece(under, 0, 0.02, 0, 1.2, 0.04, 1, 20, 0);
            piece(under, 0.4, 0.03, -0.4, 0.5, 0.04, 0.6, -35, 0);
            piece(dark, -0.1, 0.08, 0.05, 0.3, 0.1, 0.22, 30, 0);
            piece(bone, 0.3, 0.07, 0.25, 0.18, 0.1, 0.16, -50, 0);
            piece(bone, -0.35, 0.07, -0.25, 0.16, 0.1, 0.18, 65, 0);
            piece(bone, 0.05, 0.12, 0, 0.09, 0.08, 0.8, 75, 0);
            piece(dark, -0.3, 0.07, 0.2, 0.09, 0.08, 0.7, -20, 0);
            piece(bone, 0.45, 0.06, -0.1, 0.08, 0.07, 0.65, 10, 0);
            piece(dark, -0.45, 0.06, -0.05, 0.08, 0.07, 0.6, 40, 0);
            piece(bone, 0.1, 0.07, -0.45, 0.08, 0.07, 0.65, -75, 0);
            piece(bone, 0.15, 0.06, 0.5, 0.07, 0.06, 0.55, 85, 0);
            piece(dark, -0.15, 0.18, -0.1, 0.07, 0.06, 0.5, -45, 25);
        }

        /** A block display of this size, its middle at this place over the heap. */
        private void piece(
                BlockState state,
                double x,
                double y,
                double z,
                double sizeX,
                double sizeY,
                double sizeZ,
                float yaw,
                float tilt) {
            // Large enough to be seen past a crowd of guards.
            float grow = (float) grown(AffixedMobs.get(mob).tier() == Tier.NETHER_STAR ? 0.8 : 1.3);
            Quaternionf turn =
                    new Quaternionf().rotateY(yaw * Mth.DEG_TO_RAD).rotateX(tilt * Mth.DEG_TO_RAD);
            Vector3f size = new Vector3f((float) sizeX, (float) sizeY, (float) sizeZ).mul(grow);
            Vector3f corner = turn.transform(new Vector3f(size).mul(-0.5F));
            corner.y += (float) y * grow;
            CompoundTag tag = new CompoundTag();
            tag.put("block_state", NbtUtils.writeBlockState(state));
            tag.put(
                    "transformation",
                    Transformation.EXTENDED_CODEC
                            .encodeStart(
                                    NbtOps.INSTANCE,
                                    new Transformation(corner, turn, size, new Quaternionf()))
                            .getOrThrow());
            tag.putInt("teleport_duration", BONES_FLY_TICKS);
            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level());
            display.load(tag);
            display.setPos(heap.add(x * grow, 0, z * grow));
            bones.add(place(display));
        }

        /** Makes the skull and the heap easy to find, with or without the model. */
        private void mark() {
            Vec3 head = mob.position().add(0, mob.getBbHeight() * 0.5, 0);
            if (!rebuilding) {
                Fx.dot(level(), tint(mob, Fx.COLD.fading(1.2)), head);
                if (age() % 3 == 0) {
                    // A ghost of the crown over it.
                    Vec3 over = mob.position().add(0, mob.getBbHeight() + 0.35, 0);
                    Fx.ring(level(), GILT, over, 0.3, 8, age() * 0.2);
                    // Rising high enough to be followed from across the fight.
                    Fx.fling(
                            level(),
                            tint(mob, ParticleTypes.SOUL_FIRE_FLAME),
                            over,
                            new Vec3(0, 0.12, 0));
                }
                if (age() % 10 == 0) {
                    Fx.column(level(), tint(mob, ParticleTypes.SOUL), heap, 1.6, 0.6, 3, 0.02);
                    Fx.ring(
                            level(),
                            tint(mob, Fx.COLD.dust(1)),
                            heap.add(0, 0.1, 0),
                            grown(0.9),
                            14,
                            0);
                }
            }
        }

        /** Whomever it runs from: any player in the fight, and whatever he was fighting. */
        private List<LivingEntity> threats() {
            List<LivingEntity> threats = players();
            LivingEntity target = mob.getTarget();
            if (target != null
                    && target.level() == mob.level()
                    && Effects.canAffect(target)
                    && !threats.contains(target)) {
                threats.add(target);
            }
            return threats;
        }

        @Nullable
        private LivingEntity nearest(List<LivingEntity> threats) {
            return threats.stream()
                    .min(Comparator.comparingDouble(mob::distanceToSqr))
                    .orElse(null);
        }

        /** Runs in bursts and rests in between, when it can be caught. */
        private void flee() {
            beat++;
            double off = mob.position().subtract(heap).horizontalDistance();
            double leash = values.get("unstrung_leash");
            if (off > leash + 2 || mob.isInLava() || mob.isInWall() || mob.getY() < heap.y - 6) {
                vanish();
                return;
            }
            if (mob.onGround() && fits(mob.position())) {
                safe = mob.position();
                mob.setAttached(SAFE, safe);
            }
            if (leaping > 0) {
                if (--leaping == 0) {
                    beat = 0;
                    running = true;
                    run();
                }
                return;
            }
            if (age() >= leapReady && mob.onGround() && leap()) {
                return;
            }
            if (running) {
                if (beat >= values.ticks("unstrung_run_seconds")) {
                    rest();
                    return;
                }
                if (mob.getNavigation().isDone() || off > leash + 0.25) {
                    run(); // a new direction
                }
                if (beat % 3 == 0) {
                    Fx.sound(level(), mob.position(), SoundEvents.BONE_BLOCK_HIT, 1.5, 1.8);
                }
                walked += mob.position().distanceTo(last);
                last = mob.position();
                if (beat % 20 == 0) {
                    // Something is in the way that no path showed.
                    stalls = walked < 0.75 ? stalls + 1 : 0;
                    walked = 0;
                    if (stalls >= 2) {
                        vanish();
                    }
                }
            } else if (beat >= values.ticks("unstrung_rest_seconds")) {
                beat = 0;
                running = true;
                last = mob.position();
                run();
            } else {
                LivingEntity threat = nearest(threats());
                if (threat != null) {
                    mob.getLookControl().setLookAt(threat, 30, 30);
                }
                if (beat % 2 == 0) {
                    // Its teeth chatter, so that it can be found by ear.
                    Fx.sound(level(), mob.position(), SoundEvents.BONE_BLOCK_HIT, 2, 2);
                }
            }
        }

        private void rest() {
            beat = 0;
            running = false;
            mob.getNavigation().stop();
            loop("unstrung_rest");
            cackle();
        }

        private void cackle() {
            Fx.sound(level(), mob.position(), SoundEvents.WITCH_CELEBRATE, 2.5, 1.7);
            Fx.sound(level(), mob.position(), SoundEvents.SKELETON_AMBIENT, 2, 1.8);
        }

        /** Picks where to run next and sets off. It stays put if there is nowhere to go. */
        private void run() {
            loop("unstrung");
            List<LivingEntity> threats = threats();
            Vec3 from = mob.position();
            record Way(Vec3 to, double score) {}
            List<Way> ways = new ArrayList<>();
            double offset = mob.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < 16; i++) {
                for (double far : new double[] {8, 4, 2, 1}) {
                    double angle = offset + Math.PI * 2 * i / 16;
                    Vec3 to = standing(leashed(Fx.around(from, far, angle)));
                    if (to == null || to.distanceTo(from) < 0.75) {
                        continue;
                    }
                    // Far from everyone at the end, and past nobody on the way there.
                    double end = 12;
                    double clear = 4;
                    for (LivingEntity threat : threats) {
                        Vec3 at = threat.position();
                        end = Math.min(end, flat(at, to));
                        clear = Math.min(clear, passing(at, from, to));
                    }
                    // Better where he could stand up, so that he rarely has to break out.
                    double room = BoneSovereignMoves.fits(mob, whole, to) ? 6 : 0;
                    double score = end + clear * 3 + room + mob.getRandom().nextDouble() * 3;
                    ways.add(new Way(to, score));
                }
            }
            ways.sort(Comparator.comparingDouble(Way::score).reversed());
            double speed =
                    values.get("unstrung_speed") / mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
            int tried = 0;
            for (Way way : ways) {
                // Boxed in, the good far places are all out of reach: then only near ones count.
                if (tried >= 6 && flat(way.to(), from) > 2.5) {
                    continue;
                }
                tried++;
                Path path = mob.getNavigation().createPath(BlockPos.containing(way.to()), 0);
                if (path != null && path.canReach() && !path.isDone()) {
                    mob.getNavigation().moveTo(path, speed);
                    return;
                }
            }
        }

        /** Over their heads, out through the widest gap, when they close in from all sides. */
        private boolean leap() {
            Vec3 from = mob.position();
            double[] angles =
                    threats().stream()
                            .filter(threat -> flat(threat.position(), from) <= SURROUND)
                            .mapToDouble(threat ->
                                    Math.atan2(threat.getZ() - from.z, threat.getX() - from.x))
                            .sorted()
                            .toArray();
            if (angles.length < 2) {
                return false; // one alone can never set this off
            }
            double gap = 0;
            double middle = 0;
            for (int i = 0; i < angles.length; i++) {
                double next = i + 1 < angles.length ? angles[i + 1] : angles[0] + Math.PI * 2;
                if (next - angles[i] > gap) {
                    gap = next - angles[i];
                    middle = angles[i] + gap / 2;
                }
            }
            if (gap > Math.PI * 1.4) {
                return false; // they are all on one side, so it can just run
            }
            for (int turn : new int[] {0, 30, -30, 60, -60}) {
                double angle = middle + Math.toRadians(turn);
                Vec3 to = standing(leashed(Fx.around(from, 4.5, angle)));
                if (to == null) {
                    continue;
                }
                Vec3 way = to.subtract(from).multiply(1, 0, 1);
                mob.getNavigation().stop();
                // Air slows it, so this carries it about the length of the way.
                mob.setDeltaMovement(way.scale(0.13).add(0, 0.6, 0));
                loop("unstrung");
                cackle();
                Fx.sound(level(), from, SoundEvents.PHANTOM_FLAP, 2, 1.6);
                Fx.burst(level(), tint(mob, Fx.COLD.fading(1.5)), from.add(0, 0.4, 0), 20, 0.3, 0);
                leaping = LEAP_TICKS;
                leapReady = age() + LEAP_REST_TICKS;
                return true;
            }
            // No room to leap anywhere, so it slips back to its bones, unless they wait there too.
            if (flat(from, heap) > SURROUND
                    && threats().stream()
                            .noneMatch(foe -> flat(foe.position(), heap) <= SURROUND)) {
                leapReady = age() + LEAP_REST_TICKS;
                vanish();
                return true;
            }
            return false;
        }

        /** The nearest place within the leash. */
        private Vec3 leashed(Vec3 to) {
            Vec3 off = to.subtract(heap).multiply(1, 0, 1);
            double leash = values.get("unstrung_leash");
            if (off.length() <= leash) {
                return to;
            }
            Vec3 kept = off.normalize().scale(leash - 0.25);
            return new Vec3(heap.x + kept.x, to.y, heap.z + kept.z);
        }

        private static double flat(Vec3 a, Vec3 b) {
            return a.subtract(b).horizontalDistance();
        }

        /** How close the straight way from one place to another passes this point. */
        private static double passing(Vec3 point, Vec3 from, Vec3 to) {
            Vec3 way = to.subtract(from).multiply(1, 0, 1);
            double along = point.subtract(from).multiply(1, 0, 1).dot(way) / way.lengthSqr();
            return flat(point, from.add(way.scale(Mth.clamp(along, 0, 1))));
        }

        /**
         * The ground here if the skull could stop on it, or null. The king himself needs much more
         * room, and in a cave or a wood there may be none: see {@link #makeWay}.
         */
        @Nullable
        private Vec3 standing(Vec3 at) {
            Vec3 ground = Aim.ground(mob, at);
            return Math.abs(ground.y - mob.getY()) <= 3
                            && BoneSovereignMoves.fits(
                                    mob, mob.getDimensions(mob.getPose()), ground)
                    ? ground
                    : null;
        }

        /**
         * For a king at full size with no room where he is: he breaks out, or where nothing may be
         * broken moves to the nearest place that does fit him.
         */
        private void makeWay() {
            ServerLevel level = level();
            if (level.noCollision(mob)) {
                return;
            }
            if (Breakthrough.allowed(level)
                    && !Breakthrough.shielded(level, mob.getBoundingBox())) {
                AffixedMobs.breakOut(level, mob);
            } else {
                Sizes.settle(level, mob, AffixedMobs.get(mob).tier());
            }
        }

        private boolean fits(Vec3 at) {
            return BoneSovereignMoves.fits(mob, whole, at);
        }

        /** Where he can stand up, as close to the skull as there is room. */
        private Vec3 roomNear(Vec3 at) {
            for (double out : new double[] {0, 0.5, 1, 1.5, 2, 3, 4}) {
                for (int up : new int[] {0, 1, -1, 2, -2}) {
                    for (int i = 0; i < (out == 0 ? 1 : 8); i++) {
                        Vec3 spot = Fx.around(at, out, Math.PI * i / 4).add(0, up, 0);
                        Vec3 ground = Aim.ground(mob, spot);
                        if (Math.abs(ground.y - spot.y) <= 1.5 && fits(ground)) {
                            return ground;
                        }
                    }
                }
            }
            return fits(safe) ? safe : heap;
        }

        /** Lost or stuck, so it turns up at its bones again. */
        private void vanish() {
            Fx.burst(
                    level(),
                    tint(mob, ParticleTypes.SOUL),
                    mob.position().add(0, 0.3, 0),
                    12,
                    0.2,
                    0.05);
            mob.teleportTo(heap.x, heap.y, heap.z);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.clearFire();
            mob.resetFallDistance();
            mob.getNavigation().stop();
            Fx.burst(level(), tint(mob, ParticleTypes.SOUL), heap.add(0, 0.3, 0), 12, 0.2, 0.05);
            Fx.sound(level(), heap, SoundEvents.SOUL_ESCAPE.value(), 3, 1.4);
            stalls = 0;
            last = heap;
            leaping = 0;
        }

        /** His guards put themselves between the skull and whoever is closest to it. */
        private void protect() {
            List<Mob> guards = Summons.of(mob);
            if (guards.isEmpty()) {
                return;
            }
            // Between it and each of those closing in, or else the nearest one.
            List<LivingEntity> threats = new ArrayList<>(threats());
            threats.sort(Comparator.comparingDouble(mob::distanceToSqr));
            int closing =
                    (int)
                            threats.stream()
                                    .filter(foe ->
                                            foe instanceof Player
                                                    && foe.closerThan(mob, GUARDED_OFF))
                                    .count();
            int fronts = Math.min(guards.size(), Math.max(1, closing));
            for (int i = 0; i < guards.size(); i++) {
                Mob guard = guards.get(i);
                if (guard.level() != mob.level()) {
                    continue;
                }
                Steering.hold(guard);
                if (age() % 5 == 1) {
                    // Side by side, a little way out from the skull.
                    int post = i % fronts;
                    Vec3 toward =
                            threats.isEmpty()
                                    ? Vec3.ZERO
                                    : threats.get(post)
                                            .position()
                                            .subtract(mob.position())
                                            .multiply(1, 0, 1);
                    Vec3 front = toward.normalize();
                    int here = (guards.size() - post + fronts - 1) / fronts;
                    double side = (i / fronts - (here - 1) / 2.0) * 0.9;
                    Vec3 spot =
                            mob.position()
                                    .add(front.scale(Math.min(1.8, toward.length() / 2)))
                                    .add(Fx.side(front).scale(side));
                    guard.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.4);
                }
            }
        }

        /** The bones leave the heap for the skull, and he puts himself together there. */
        private void rebuild() {
            rebuilding = true;
            mob.getNavigation().stop();
            mob.setDeltaMovement(Vec3.ZERO);
            Vec3 spot = roomNear(mob.position());
            mob.teleportTo(spot.x, spot.y, spot.z);
            grow();
            makeWay();
            spot = mob.position();
            loop("");
            play(cracked ? "rebuild_cracked" : "rebuild", remaining(), remaining());
            for (Display.BlockDisplay bone : bones) {
                Vec3 to = spot.add(bone.position().subtract(heap).scale(0.3)).add(0, 0.3, 0);
                bone.teleportTo(to.x, to.y, to.z);
            }
            Fx.line(
                    level(),
                    tint(mob, ParticleTypes.SOUL_FIRE_FLAME),
                    heap.add(0, 0.3, 0),
                    spot,
                    0.4);
            Fx.sound(level(), spot, SoundEvents.SOUL_ESCAPE.value(), 3, 0.6);
            Fx.sound(level(), heap, SoundEvents.BONE_BLOCK_BREAK, 3, 0.8);
        }

        private void knit(int since) {
            if (since < BONES_FLY_TICKS) {
                for (Display.BlockDisplay bone : bones) {
                    Vec3 to = bone.position().add(0, 0.3, 0);
                    Fx.dot(
                            level(),
                            tint(mob, Fx.COLD.dust(1)),
                            heap.lerp(to, (since + 1.0) / BONES_FLY_TICKS));
                }
            } else if (since == BONES_FLY_TICKS) {
                bones.forEach(Entity::discard);
                Fx.burst(level(), BONE_CHIPS, mob.position().add(0, 0.6, 0), 40, 0.5, 0.1);
            }
            Vec3 middle = mob.getBoundingBox().getCenter();
            if (since % 4 == 0) {
                Fx.gather(level(), tint(mob, ParticleTypes.SOUL_FIRE_FLAME), middle, 2, 6);
                Fx.sound(level(), middle, SoundEvents.BONE_BLOCK_PLACE, 2, 0.5 + since * 0.015);
            }
            if (cracked && since % 8 == 0) {
                Fx.burst(level(), ParticleTypes.CRIT, mob.getEyePosition(), 14, 0.3, 0.2);
                Fx.sound(level(), middle, SoundEvents.SKELETON_HURT, 2, 0.6);
                Fx.sound(level(), middle, SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.5);
            }
        }

        /** How much damage during the state cracks the crown. */
        private float crackAt() {
            return (float)
                    (mob.getMaxHealth() * values.get("unstrung_crack_percent") / 100 * groupNeed);
        }

        @Override
        void hurt(DamageSource source, float lost) {
            if (lost > 0 && shrunk && !rebuilding) {
                Fx.burst(level(), BONE_CHIPS, mob.position().add(0, 0.4, 0), 10, 0.1, 0.1);
            }
            if (cracked || taken() < crackAt()) {
                return;
            }
            cracked = true;
            extend(
                    values.ticks("unstrung_cracked_rebuild_seconds")
                            - values.ticks("unstrung_rebuild_seconds"));
            if (rebuilding) {
                // It falls apart again and starts over.
                play("rebuild_cracked", remaining(), remaining());
            }
            Vec3 head = mob.getEyePosition();
            Fx.burst(level(), GILT, head, 30, 0.35, 0);
            Fx.burst(level(), ParticleTypes.CRIT, head, 40, 0.2, 0.5);
            Fx.burst(level(), tint(mob, ParticleTypes.END_ROD), head, 16, 0.1, 0.15);
            Fx.sound(level(), head, SoundEvents.ANVIL_LAND, 1.5, 1.8);
            Fx.sound(level(), head, SoundEvents.GLASS_BREAK, 3, 0.7);
            Fx.sound(level(), head, SoundEvents.ITEM_BREAK, 3, 0.6);
        }

        /** Full size again. */
        private void grow() {
            shrunk = false;
            mob.getAttribute(Attributes.SCALE).removeModifier(Behaviors.UNSTRUNG_SIZE);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).removeModifier(NO_SHOVE);
            // The game would push him aside to make room, and nothing may move him as he leaves.
            boolean free = mob.noPhysics;
            mob.noPhysics |= isLeaving();
            mob.refreshDimensions();
            mob.noPhysics = free;
        }

        @Override
        void end(Ending ending) {
            if (shrunk) {
                grow();
            }
            // He is put right when he is back: see recover. In an unloading chunk he isn't removed
            // yet, so that alone doesn't tell.
            if (isLeaving() || mob.isRemoved()) {
                return;
            }
            // He dies where the skull was, and drops his loot there.
            if (mob.isAlive() && mob.hasAttached(SAFE) && !fits(mob.position())) {
                Vec3 spot = roomNear(mob.position());
                mob.teleportTo(spot.x, spot.y, spot.z);
                makeWay();
            }
            mob.removeAttached(SAFE);
            if (ending == Ending.RAN_OUT) {
                turnToTheFight();
                Vec3 middle = mob.getBoundingBox().getCenter();
                Fx.burst(level(), tint(mob, Fx.COLD.fading(2)), middle, 40, 0.6, 0);
                Fx.sound(level(), middle, SoundEvents.SKELETON_AMBIENT, 3, 0.4);
                Fx.sound(level(), middle, SoundEvents.WITHER_AMBIENT, 1.5, 0.7);
            }
        }

        /** Back on his feet, he goes for who hurt him most, or else whoever is nearest. */
        private void turnToTheFight() {
            LivingEntity next =
                    Aggro.fight(mob).stream()
                            .<LivingEntity>map(Aggro.Fighter::player)
                            .findFirst()
                            .orElseGet(() -> nearest(players()));
            if (next != null) {
                Aggro.turnTo(mob, next);
            }
        }

        private List<LivingEntity> players() {
            List<LivingEntity> players = new ArrayList<>();
            for (Player player : level().players()) {
                if (Effects.canAffect(player) && player.distanceTo(mob) <= NOTICE) {
                    players.add(player);
                }
            }
            return players;
        }

        /** Moves him out of anything he was saved inside of as a skull. */
        static void recover(Mob mob) {
            Vec3 safe = mob.getAttached(SAFE);
            if (safe == null || MoveSet.isExposed(mob)) {
                return;
            }
            mob.removeAttached(SAFE);
            if (!BoneSovereignMoves.fits(mob, mob.getDimensions(mob.getPose()), mob.position())) {
                mob.teleportTo(safe.x, safe.y, safe.z);
            }
        }
    }

    /**
     * Whom a guard may fight when something tells it to fight this one. Never the king or another
     * guard, whose stray arrows would otherwise turn them on each other: the king's target instead,
     * unless a player has already drawn this one off.
     */
    @Nullable
    static LivingEntity guardTarget(Mob guard, @Nullable LivingEntity wanted) {
        UUID caller = Summons.callerOf(guard);
        if (caller == null
                || wanted == null
                || !ofTheCourt(caller, wanted)
                || !(guard.level() instanceof ServerLevel level)
                || !(level.getEntity(caller) instanceof Mob king)
                || !AffixedMobs.get(king).keywords().contains(Keywords.BONE_SOVEREIGN)) {
            return wanted;
        }
        if (guard.getTarget() instanceof Player drawn && Effects.canAffect(drawn)) {
            return drawn;
        }
        LivingEntity target = king.getTarget();
        return target == null || ofTheCourt(caller, target) ? null : target;
    }

    private static boolean ofTheCourt(UUID king, Entity entity) {
        return king.equals(entity.getUUID()) || king.equals(Summons.callerOf(entity));
    }

    /**
     * Brings a guard that has been out of reach for a while back to the king: the leash only pulls
     * sideways, so it can't get one up a ledge it blinked below.
     */
    private static void recall(Mob king, Mob guard, double leash) {
        if (guard.distanceTo(king) <= leash + 1) {
            guard.removeAttached(Strayed.TICKS);
            return;
        }
        int ticks = guard.getAttachedOrElse(Strayed.TICKS, 0) + 1;
        guard.setAttached(Strayed.TICKS, ticks);
        if (ticks < STRAY_TICKS) {
            return;
        }
        ServerLevel level = (ServerLevel) king.level();
        double turn = king.getRandom().nextDouble() * Math.PI * 2;
        for (double out : new double[] {1.5, 2.5, 0}) {
            for (int i = 0; i < 8; i++) {
                Vec3 spot = Fx.around(king.position(), out, turn + Math.PI * i / 4);
                Vec3 ground = Aim.ground(guard, spot);
                if (Math.abs(ground.y - king.getY()) <= 1.5
                        && fits(guard, guard.getDimensions(guard.getPose()), ground)) {
                    Fx.burst(
                            level, tint(king, ParticleTypes.SOUL), guard.position(), 10, 0.3, 0.02);
                    guard.teleportTo(ground.x, ground.y, ground.z);
                    guard.setDeltaMovement(Vec3.ZERO);
                    guard.resetFallDistance();
                    guard.getNavigation().stop();
                    Fx.burst(
                            level,
                            tint(king, ParticleTypes.SOUL),
                            ground.add(0, 1, 0),
                            14,
                            0.3,
                            0.02);
                    Fx.sound(level, ground, SoundEvents.SOUL_ESCAPE.value(), 2, 1.2);
                    guard.removeAttached(Strayed.TICKS);
                    return;
                }
            }
        }
    }

    /** Room for a mob of this size, with footing and nothing that burns. */
    private static boolean fits(Mob mob, EntityDimensions whole, Vec3 at) {
        Level level = mob.level();
        AABB body = whole.makeBoundingBox(at).deflate(1.0E-4);
        AABB under = new AABB(body.minX, at.y - 0.2, body.minZ, body.maxX, at.y, body.maxZ);
        return level.noCollision(mob, body)
                && !level.noCollision(mob, under)
                && !level.containsAnyLiquid(body)
                && level.getBlockStates(under.minmax(body))
                        .noneMatch(
                                state -> state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK));
    }

    /**
     * Where a shot leaves the model, in blocks from the feet of a boss of its tier's usual size.
     */
    private record Muzzle(double ahead, double up, double right) {}

    // The King's arrow tip and the point of his lance. The Leviathan shoots from the sinew between
    // its antlers, which it draws back over its neck.
    private static final Muzzle ARROW = new Muzzle(2.35, 2.8, -0.6);
    private static final Muzzle LANCE = new Muzzle(1.7, 2.85, -0.55);
    private static final Muzzle STRING = new Muzzle(-3.5, 3.05, -0.5);
    private static final Muzzle LANCE_STRING = new Muzzle(-4.1, 2.1, -0.45);
    // The scales those numbers were measured at.
    private static final double KING = 2.2;
    private static final double LEVIATHAN = 3.4;

    /** Where the nocked arrow is in the drawing pose, kept out of walls. */
    private static Vec3 bow(Mob mob) {
        return muzzle(mob, ARROW, STRING);
    }

    private static Vec3 lance(Mob mob) {
        return muzzle(mob, LANCE, LANCE_STRING);
    }

    private static Vec3 muzzle(Mob mob, Muzzle king, Muzzle leviathan) {
        boolean star = AffixedMobs.get(mob).tier() == Tier.NETHER_STAR;
        Muzzle at = star ? leviathan : king;
        // Aim grows the distances from the size the moves were made at.
        double size = Behaviors.designSize(Keywords.BONE_SOVEREIGN) / (star ? LEVIATHAN : KING);
        Vec3 eye = mob.getEyePosition();
        Vec3 point = Aim.point(mob, at.ahead() * size, at.up() * size, at.right() * size);
        Vec3 open = Aim.stop(mob, eye, point);
        return open.equals(point) ? point : eye.lerp(open, 0.8);
    }

    /** The King's magic is rose, as his body burns; the Leviathan's stays cold. */
    private static ParticleOptions tint(Mob mob, ParticleOptions cold) {
        if (AffixedMobs.get(mob).tier() != Tier.NETHERITE) {
            return cold;
        }
        float size = cold instanceof ScalableParticleOptionsBase dust ? dust.getScale() : 1;
        return new DustParticleOptions(ROSE, size);
    }

    /** Cold motes drawn into something, for every wind-up. */
    private static void gather(Attack attack, Vec3 to, double radius) {
        Fx.gather(attack.level(), tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME), to, radius, 2);
    }

    /** An arrow that only hits foes, is never saved, and doesn't litter the ground for long. */
    private static final class RoyalArrow extends Arrow {
        private final Mob caster;
        private final boolean harmless;
        private final int flightTicks;

        /**
         * @param flightTicks when it vanishes if it hasn't hit anything
         */
        private RoyalArrow(Mob caster, Vec3 from, boolean harmless, int flightTicks) {
            super(caster.level(), caster, new ItemStack(Items.ARROW), null);
            this.caster = caster;
            this.harmless = harmless;
            this.flightTicks = flightTicks;
            setPos(from);
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return !harmless
                    && entity instanceof LivingEntity living
                    && Foes.isFoe(caster, living)
                    && super.canHitEntity(entity);
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (level() instanceof ServerLevel level && !inGround) {
                // Without a trail, a falling arrow is too thin to see.
                Fx.dot(level, tint(caster, Fx.COLD.dust(0.7)), position());
            }
            if (!level().isClientSide && (inGround ? inGroundTime > 40 : tickCount > flightTicks)) {
                discard();
            }
        }
    }

    private static final class AimedArrow extends Move {
        private static final int LOCK_TICKS = 6;

        private AimedArrow() {
            super("aimed_arrow", 16);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("aimed_arrow_range");
        }

        @Override
        void begin(Attack attack) {
            if (attack.target != null) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            } else {
                attack.spot = bow(attack.mob).add(attack.aim.scale(10));
            }
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.5F, 0.5F);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            }
            Vec3 from = bow(attack.mob);
            gather(attack, from, 1.5);
            if (tick == attack.windUp - LOCK_TICKS) {
                attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 2, 0.6F);
            }
            if (tick % 2 == 0) {
                for (Vec3 way : ways(attack, from)) {
                    Vec3 to = from.add(way.scale(from.distanceTo(attack.spot)));
                    Fx.line(
                            attack.level(),
                            tint(attack.mob, Fx.COLD.dust(0.5)),
                            from,
                            Aim.stop(attack.mob, from, to),
                            0.7);
                }
            }
        }

        /** The directions of the arrows: one, or a fan of them when enraged. */
        private static Vec3[] ways(Attack attack, Vec3 from) {
            int count =
                    MoveSet.isEnraged(attack.mob) ? Math.max(1, attack.whole("enraged_count")) : 1;
            Vec3 ahead = attack.spot.subtract(from).normalize();
            Vec3[] ways = new Vec3[count];
            for (int i = 0; i < count; i++) {
                ways[i] = Aim.fan(ahead, (i - (count - 1) / 2.0) * attack.get("spread_degrees"));
            }
            return ways;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = bow(mob);
            double speed = Math.max(0.5, attack.get("speed"));
            double distance = from.distanceTo(attack.spot);
            // Arrows fall 0.05 blocks a tick faster every tick. Aim that much high.
            double flight = distance / speed;
            double drop = 0.025 * flight * flight;
            for (Vec3 way : ways(attack, from)) {
                Vec3 to = way.scale(distance).add(0, drop, 0);
                RoyalArrow arrow = new RoyalArrow(mob, from, false, 100);
                arrow.shoot(to.x, to.y, to.z, (float) speed, 0);
                // An arrow's damage is its base damage times its speed.
                arrow.setBaseDamage(attack.get("damage") / speed);
                arrow.setCritArrow(false);
                attack.level().addFreshEntity(arrow);
            }
            Fx.sound(attack.level(), from, SoundEvents.SKELETON_SHOOT, 2, 0.5);
            Fx.sound(attack.level(), from, SoundEvents.TRIDENT_THROW.value(), 1.5, 0.7);
            Fx.burst(
                    attack.level(),
                    tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                    from,
                    12,
                    0.1,
                    0.08);
            Fx.burst(attack.level(), tint(attack.mob, Fx.COLD.fading(1.5)), from, 10, 0.3, 0);
        }
    }

    private static final class RoyalGuard extends Move {
        private RoyalGuard() {
            super("royal_guard", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return Summons.of(mob).size() < values.whole("royal_guard_max");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F);
            attack.mob.playSound(SoundEvents.WITHER_AMBIENT, 1.5F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position().add(0, 0.15, 0);
            if (tick % 3 == 0) {
                double turn = tick * 0.08;
                Fx.ring(level, tint(attack.mob, Fx.COLD.fading(1.5)), foot, 3, 28, turn);
                Fx.star(level, tint(attack.mob, Fx.COLD.dust(0.8)), foot, 3, 7, 3, 0.7, -turn);
            }
            // Graves stir where the guard may rise.
            Vec3 grave = Fx.around(foot, 2.5, level.getRandom().nextDouble() * Math.PI * 2);
            Fx.burst(level, tint(attack.mob, ParticleTypes.SOUL), grave, 1, 0.2, 0.02);
            Fx.debris(level, grave, 4, 0.3);
            if (tick % 8 == 0) {
                Fx.sound(level, foot, SoundEvents.SOUL_SAND_BREAK, 2, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            List<Skeleton> guards =
                    Summons.call(
                            attack.mob,
                            EntityType.SKELETON,
                            attack.whole("count"),
                            attack.whole("max"),
                            guard -> {
                                // Against daylight, and not to be farmed.
                                guard.setItemSlot(
                                        EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                                guard.setDropChance(EquipmentSlot.HEAD, 0);
                            });
            Picks.share(attack, guards);
            for (Skeleton guard : guards) {
                Vec3 at = guard.position();
                Fx.column(
                        level,
                        tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                        at,
                        2.4,
                        0.6,
                        30,
                        0.02);
                Fx.column(level, BONE_CHIPS, at, 1, 0.8, 20, 0.1);
                Fx.ring(
                        level,
                        tint(attack.mob, Fx.COLD.fading(1.5)),
                        at.add(0, 0.15, 0),
                        0.9,
                        14,
                        0);
            }
            Vec3 middle = attack.mob.getBoundingBox().getCenter();
            Fx.sound(level, middle, SoundEvents.SKELETON_CONVERTED_TO_STRAY, 3, 0.6);
            Fx.shockwave(
                    level,
                    tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                    attack.mob.position().add(0, 0.2, 0),
                    24,
                    0.25);
        }
    }

    /** Arrows fall on a marked circle, a few waves of them. */
    private static final class ArrowRain extends Move {
        private static final int LOCK_TICKS = 12;

        private ArrowRain() {
            super("arrow_rain", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("arrow_rain_min_range")
                    && distance <= values.get("arrow_rain_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            gather(attack, bow(attack.mob).add(0, 0.6, 0), 1.5);
            if (tick % 3 == 0) {
                Fx.ring(
                        level,
                        tint(attack.mob, Fx.COLD.dust(1.3)),
                        mark,
                        radius,
                        (int) (radius * 9),
                        tick * 0.05);
                // Closes in as the arrows come.
                double left = 1 - (double) tick / attack.windUp;
                Fx.ring(
                        level,
                        tint(attack.mob, Fx.COLD.dust(0.7)),
                        mark,
                        radius * left,
                        16,
                        -tick * 0.1);
                Fx.burst(
                        level,
                        tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                        mark.add(0, 4, 0),
                        4,
                        radius / 3,
                        0);
            }
            if (tick % 10 == 1) {
                Fx.sound(level, mark, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = bow(mob).add(0, 0.4, 0);
            RandomSource random = mob.getRandom();
            // The volley leaves the bow. It is only for show: what falls on the mark hurts.
            for (int i = 0; i < 7; i++) {
                RoyalArrow arrow = new RoyalArrow(mob, from, true, 14);
                arrow.shoot(
                        (random.nextDouble() - 0.5) * 0.3,
                        1,
                        (random.nextDouble() - 0.5) * 0.3,
                        1.8F,
                        0);
                level.addFreshEntity(arrow);
            }
            Fx.sound(level, from, SoundEvents.SKELETON_SHOOT, 3, 0.5);
            Fx.sound(level, from, SoundEvents.ARROW_SHOOT, 3, 0.5);
            Fx.burst(
                    level,
                    tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                    from.add(0, 0.8, 0),
                    20,
                    0.2,
                    0.1);
            Spells.cast(
                    mob,
                    new Downpour(
                            mob,
                            attack.spot,
                            attack.get("radius"),
                            attack.get("damage"),
                            attack.whole("waves")));
        }

        private static final class Downpour implements Spells.Spell {
            private static final int WAVE_TICKS = 10; // no shorter than a victim's hurt time
            private static final int FALL_TICKS = 6;
            private static final double HEIGHT = 9;
            // Anything this close over a head shelters it. Higher ceilings have room for arrows.
            private static final double ROOF = 3;

            private final Mob caster;
            private final ServerLevel level;
            private final Vec3 center;
            private final double radius;
            private final double damage;
            private final int waves;
            private int age;

            private Downpour(Mob caster, Vec3 center, double radius, double damage, int waves) {
                this.caster = caster;
                this.level = (ServerLevel) caster.level();
                this.center = center;
                this.radius = radius;
                this.damage = damage;
                this.waves = waves;
            }

            @Override
            public boolean tick() {
                age++;
                Vec3 mark = center.add(0, 0.15, 0);
                if (age % 3 == 0) {
                    Fx.ring(
                            level,
                            tint(caster, Fx.COLD.dust(1.3)),
                            mark,
                            radius,
                            (int) (radius * 8),
                            0);
                }
                int wave = age / WAVE_TICKS;
                if (age % WAVE_TICKS == WAVE_TICKS - FALL_TICKS && wave < waves) {
                    loose();
                }
                if (age % WAVE_TICKS == 0) {
                    land();
                }
                return age < waves * WAVE_TICKS;
            }

            private void loose() {
                RandomSource random = caster.getRandom();
                for (int i = 0; i < (int) (radius * 4); i++) {
                    Vec3 under =
                            Fx.around(
                                    center,
                                    radius * Math.sqrt(random.nextDouble()),
                                    random.nextDouble() * Math.PI * 2);
                    // Below a roof, if there is one.
                    Vec3 low = under.add(0, 0.5, 0);
                    Vec3 top = Aim.stop(caster, low, under.add(0, HEIGHT, 0)).subtract(0, 0.2, 0);
                    RoyalArrow arrow = new RoyalArrow(caster, top, true, 30);
                    arrow.shoot(0, -1, 0, 1.5F, 3);
                    level.addFreshEntity(arrow);
                }
                Fx.sound(level, center, SoundEvents.ARROW_SHOOT, 2, 0.6);
            }

            private void land() {
                Fx.sound(level, center, SoundEvents.ARROW_HIT, 2.5, 0.5);
                Fx.burst(
                        level,
                        tint(caster, ParticleTypes.SOUL),
                        center.add(0, 0.4, 0),
                        10,
                        radius / 2.5,
                        0.02);
                Fx.burst(
                        level,
                        tint(caster, Fx.COLD.fading(1.5)),
                        center.add(0, 0.6, 0),
                        20,
                        radius / 2.5,
                        0);
                Fx.debris(level, center, 25, radius / 2.5);
                for (LivingEntity victim : Foes.within(caster, center, radius, 3)) {
                    Vec3 head = victim.getEyePosition();
                    if (Aim.stop(caster, head, head.add(0, ROOF, 0)).y >= head.y + ROOF - 0.01) {
                        Foes.hurt(caster, victim, damage, true);
                    }
                }
            }
        }
    }

    /**
     * A sniper's shot: a thin line follows the target, visibly locks, and then one ray pierces
     * everything along it. Any block in the way stops it.
     */
    private static final class SoulLance extends Move {
        private SoulLance() {
            super("soul_lance", 18);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("soul_lance_min_range")
                    && distance <= values.get("soul_lance_range");
        }

        private static int lockTick(Attack attack) {
            return Math.max(0, attack.windUp - attack.ticks("lock_seconds"));
        }

        /** Where the ray ends from here: a little past its range, or at the first block. */
        private static Vec3 end(Attack attack, Vec3 from) {
            Vec3 far = from.add(attack.aim.scale(attack.get("range") * 1.25));
            return Aim.stop(attack.mob, from, far);
        }

        @Override
        void begin(Attack attack) {
            attack.spot = lance(attack.mob); // where the shot will leave from
            attack.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.2F);
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 2, 0.5F);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= lockTick(attack);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            int lock = lockTick(attack);
            if (tick <= lock) {
                attack.spot = lance(attack.mob);
                if (attack.reachable()) {
                    attack.aim = Aim.at(attack.spot, attack.target);
                }
            }
            Vec3 from = attack.spot;
            Vec3 to = end(attack, from);
            gather(attack, from, 1.5);
            // The Leviathan's is far off and pale against the sky: thicker from the second stage.
            boolean star = AffixedMobs.get(attack.mob).tier() == Tier.NETHER_STAR;
            if (tick < lock) {
                if (tick % 2 == 0) {
                    float size = star && tick >= attack.windUp / 3 ? 1.6F : 0.5F;
                    Fx.line(level, tint(attack.mob, Fx.COLD.dust(size)), from, to, 0.6);
                }
                return;
            }
            if (tick == lock) {
                // The moment to get out of the line: a flash and two sharp sounds.
                Fx.sound(level, from, SoundEvents.CROSSBOW_LOADING_END.value(), 3, 0.6);
                Fx.sound(level, to, SoundEvents.AMETHYST_BLOCK_HIT, 3, 1.6);
                Fx.burst(level, tint(attack.mob, ParticleTypes.END_ROD), from, 8, 0.05, 0.08);
                Fx.burst(level, tint(attack.mob, ParticleTypes.ELECTRIC_SPARK), to, 20, 0.2, 0.3);
            }
            if (tick % 2 == 0) {
                Fx.line(level, tint(attack.mob, ParticleTypes.ELECTRIC_SPARK), from, to, 0.5);
                Fx.line(level, tint(attack.mob, Fx.COLD.dust(star ? 2.4F : 1)), from, to, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = attack.spot;
            Vec3 to = end(attack, from);
            Fx.line(level, tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME), from, to, 0.25);
            Fx.line(level, tint(attack.mob, ParticleTypes.END_ROD), from, to, 1.2);
            Fx.helix(level, tint(attack.mob, Fx.COLD.fading(1)), from, to, 0.35, 0.8, 2, 0);
            Fx.burst(level, tint(attack.mob, ParticleTypes.SNOWFLAKE), to, 30, 0.1, 0.2);
            Fx.burst(level, tint(attack.mob, ParticleTypes.SCULK_SOUL), to, 8, 0.2, 0.05);
            Fx.burst(level, tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME), from, 20, 0.1, 0.15);
            Fx.sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, 3, 1.6);
            Fx.sound(level, to, SoundEvents.GLASS_BREAK, 2, 0.5);

            double width = attack.get("width") / 2;
            for (LivingEntity victim : Foes.in(mob, new AABB(from, to).inflate(width + 1))) {
                AABB box = victim.getBoundingBox().inflate(width);
                if ((box.contains(from) || box.clip(from, to).isPresent())
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Effects.give(
                            victim,
                            MobEffects.MOVEMENT_SLOWDOWN,
                            attack.ticks("slow_seconds"),
                            attack.whole("slow_level"),
                            mob);
                    if (victim.canFreeze()) {
                        // The frosted screen, without the freezing damage of powder snow.
                        victim.setTicksFrozen(victim.getTicksRequiredToFreeze() - 1);
                    }
                }
            }
        }
    }

    /**
     * For whoever gets close: a ring of ribs bursts around them with a gap in it, and the king
     * steps back out of reach. Those on the ring are hurt, those inside are slowed and held in
     * until it snaps shut.
     */
    private static final class BonePrison extends Move {
        private static final int LOCK_TICKS = 12;
        private static final double BAND = 0.6;

        private BonePrison() {
            super("bone_prison", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("bone_prison_trigger_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            // Where the gap will be. Any side, so it has to be looked for.
            double angle = attack.mob.getRandom().nextDouble() * Math.PI * 2;
            attack.aim = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            if (MoveSet.isEnraged(attack.mob)) {
                attack.hurt.add(attack.mob); // so the gap stays as marked, even if it heals
            }
            attack.mob.playSound(SoundEvents.SKELETON_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            gather(attack, Aim.point(attack.mob, 0.8, 0.3, 0.5), 1.2);
            if (tick % 3 == 0) {
                int points = (int) (radius * 12);
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                        Fx.dot(level, BONE, Fx.around(mark, radius, angle));
                        if (i % 2 == 0) {
                            Fx.dot(
                                    level,
                                    tint(attack.mob, Fx.COLD.dust(1)),
                                    Fx.around(mark, radius - BAND, angle));
                        }
                    }
                }
            }
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                Fx.debris(level, Fx.around(attack.spot, radius, angle), 6, 0.2);
            }
            if (tick % 7 == 1) {
                Fx.sound(level, mark, SoundEvents.BONE_BLOCK_BREAK, 2, 0.5);
            }
        }

        /** Enraged, the way out is narrower. */
        private static double gapDegrees(Attack attack) {
            return attack.get(
                    attack.hurt.contains(attack.mob) ? "enraged_gap_degrees" : "gap_degrees");
        }

        private static boolean inGap(double angle, Vec3 gap, double degrees) {
            double off = Mth.wrapDegrees(Math.toDegrees(angle - Math.atan2(gap.z, gap.x)));
            return Math.abs(off) < degrees / 2;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Cage cage = new Cage(attack);
            double radius = attack.get("radius");
            for (LivingEntity victim : Foes.within(mob, attack.spot, radius + BAND, 2.5)) {
                Vec3 off = victim.position().subtract(attack.spot);
                double distance = off.horizontalDistance();
                if (distance >= radius - BAND) {
                    if (inGap(Math.atan2(off.z, off.x), attack.aim, gapDegrees(attack))) {
                        continue;
                    }
                    Foes.hurt(mob, victim, attack.get("damage"), true);
                }
                cage.trap(victim);
            }
            cage.draw(radius, 1);
            for (int i = 0; i < 12; i++) {
                double angle = Math.PI * 2 * i / 12;
                if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                    Fx.column(
                            level,
                            BONE_CHIPS,
                            Fx.around(attack.spot, radius, angle),
                            2,
                            0.3,
                            12,
                            0.2);
                }
            }
            Fx.burst(
                    level,
                    tint(attack.mob, ParticleTypes.SOUL),
                    attack.spot.add(0, 0.5, 0),
                    20,
                    radius / 2,
                    0.04);
            Fx.sound(level, attack.spot, SoundEvents.BONE_BLOCK_PLACE, 3, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.SKELETON_HORSE_DEATH, 2, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.6);
            Spells.cast(mob, cage);
            stepBack(attack);
        }

        /**
         * Away from the attacker to open ground: as far as fits, never through a wall or over a
         * drop.
         */
        private static void stepBack(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = mob.position();
            Vec3 away = from.subtract(attack.spot).multiply(1, 0, 1).normalize();
            if (away.lengthSqr() < 0.5) {
                away = Vec3.directionFromRotation(0, mob.getYRot()).reverse();
            }
            for (double distance = attack.get("step_back"); distance >= 2; distance--) {
                for (int turn : new int[] {0, 35, -35, 70, -70}) {
                    Vec3 to = landing(mob, from.add(Aim.fan(away, turn).scale(distance)));
                    if (to == null) {
                        continue;
                    }
                    Fx.column(
                            level, tint(attack.mob, ParticleTypes.SOUL), from, 2.4, 0.7, 14, 0.02);
                    Fx.column(level, tint(attack.mob, Fx.COLD.fading(1.8)), from, 2.4, 0.7, 30, 0);
                    Fx.line(level, tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME), from, to, 0.4);
                    mob.teleportTo(to.x, to.y, to.z);
                    mob.getNavigation().stop();
                    Fx.column(level, ParticleTypes.LARGE_SMOKE, to, 1.5, 0.6, 12, 0.02);
                    Fx.sound(level, to, SoundEvents.SOUL_ESCAPE.value(), 3, 0.8);
                    Fx.sound(level, to, SoundEvents.PHANTOM_FLAP, 2, 0.5);
                    return;
                }
            }
        }

        /** Where it would stand near this spot, or null if it can't or may not. */
        @Nullable
        private static Vec3 landing(Mob mob, Vec3 spot) {
            Vec3 ground = Aim.ground(mob, spot);
            // No ground found, or a step too high or low.
            if (Math.abs(ground.y - mob.getY()) > 1.6
                    || mob.level()
                            .noCollision(new AABB(ground, ground).inflate(0.1).move(0, -0.2, 0))) {
                return null;
            }
            AABB body = mob.getBoundingBox().move(ground.subtract(mob.position()));
            Vec3 up = new Vec3(0, 1.5, 0);
            boolean open =
                    mob.level().noCollision(mob, body)
                            && !mob.level().containsAnyLiquid(body.move(0, -0.5, 0))
                            && Aim.stop(mob, mob.position().add(up), ground.add(up))
                                    .equals(ground.add(up));
            return open ? ground : null;
        }

        private static final class Cage implements Spells.Spell {
            private static final int RISE_TICKS = 4;
            private static final int SNAP_TICKS = 5;

            private final Mob caster;
            private final ServerLevel level;
            private final Vec3 center;
            private final Vec3 gap;
            private final double gapDegrees;
            private final double radius;
            private final double damage;
            private final int life;
            private final int slowLevel;
            private final Set<LivingEntity> trapped = new HashSet<>();
            private int age;

            private Cage(Attack attack) {
                caster = attack.mob;
                level = attack.level();
                center = attack.spot;
                gap = attack.aim;
                gapDegrees = gapDegrees(attack);
                radius = attack.get("radius");
                damage = attack.get("collapse_damage");
                life = Math.max(SNAP_TICKS + 1, attack.ticks("seconds"));
                slowLevel = attack.whole("slow_level");
            }

            private void trap(LivingEntity victim) {
                trapped.add(victim);
                Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, life - age, slowLevel, caster);
            }

            /** Ribs that lean inward at the top. */
            private void draw(double at, double height) {
                int ribs = (int) (radius * 5);
                for (int i = 0; i < ribs; i++) {
                    double angle = Math.PI * 2 * i / ribs;
                    if (inGap(angle, gap, gapDegrees)) {
                        continue;
                    }
                    for (int step = 0; step <= 6; step++) {
                        double up = step / 6.0;
                        Vec3 point =
                                Fx.around(center, at * (1 - 0.4 * up * up * up), angle)
                                        .add(0, up * 2.4 * height + 0.1, 0);
                        Fx.dot(level, step == 6 ? tint(caster, Fx.COLD.dust(1.2)) : BONE, point);
                    }
                }
            }

            @Override
            public boolean tick() {
                age++;
                int left = life - age;
                if (left > SNAP_TICKS) {
                    hold();
                    if (age % 3 == 0) {
                        draw(radius, Math.min(1, (double) age / RISE_TICKS));
                    }
                    if (age % 3 == 0) {
                        Fx.burst(
                                level,
                                tint(caster, ParticleTypes.SOUL),
                                center.add(0, 0.2, 0),
                                2,
                                radius / 2.5,
                                0.02);
                    }
                    if (left == SNAP_TICKS + 15) {
                        Fx.sound(level, center, SoundEvents.SKELETON_HURT, 3, 0.5);
                        Fx.sound(level, center, SoundEvents.WARDEN_TENDRIL_CLICKS, 3, 0.5);
                    }
                } else if (left > 0) {
                    draw(radius * left / SNAP_TICKS, 1);
                } else {
                    snap();
                }
                return left > 0;
            }

            /** The ribs don't let anyone pass, except through the gap. */
            private void hold() {
                for (LivingEntity foe : Foes.within(caster, center, radius - BAND, 2.5)) {
                    if (!trapped.contains(foe)) {
                        trap(foe);
                    }
                }
                trapped.removeIf(victim -> {
                    Vec3 off = victim.position().subtract(center);
                    double distance = off.horizontalDistance();
                    if (!Effects.canAffect(victim)
                            || victim.level() != level
                            || distance > radius + BAND) {
                        return true;
                    }
                    if (distance > radius - BAND
                            && !inGap(Math.atan2(off.z, off.x), gap, gapDegrees)) {
                        Vec3 in = off.multiply(-1, 0, -1).normalize().scale(0.2);
                        victim.setDeltaMovement(in.x, victim.getDeltaMovement().y, in.z);
                        victim.hurtMarked = true;
                    }
                    return false;
                });
            }

            private void snap() {
                for (LivingEntity victim : Foes.within(caster, center, radius, 2.5)) {
                    Foes.hurt(caster, victim, damage, true);
                }
                Vec3 middle = center.add(0, 1, 0);
                Fx.column(level, BONE_CHIPS, center, 2.4, 1.2, 60, 0.3);
                Fx.burst(level, tint(caster, ParticleTypes.SCULK_SOUL), middle, 12, 0.5, 0.06);
                Fx.burst(level, tint(caster, Fx.COLD.fading(2)), middle, 30, 0.7, 0);
                Fx.shockwave(
                        level,
                        tint(caster, ParticleTypes.SOUL_FIRE_FLAME),
                        center.add(0, 0.2, 0),
                        20,
                        0.2);
                Fx.sound(level, center, SoundEvents.BONE_BLOCK_BREAK, 3, 0.5);
                Fx.sound(level, center, SoundEvents.SKELETON_DEATH, 3, 0.5);
            }
        }
    }

    /** The enrage: a king's scream, and souls torn from the ground around it. */
    private static final class Crowning extends Enrage {
        private Crowning() {
            super(Fx.COLD, SoundEvents.SKELETON_HORSE_DEATH, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 crown = attack.mob.position().add(0, attack.mob.getBbHeight() + 0.5, 0);
            Fx.gather(attack.level(), tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME), crown, 2, 4);
            if (tick == 1) {
                attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            Fx.sound(level, foot, SoundEvents.WITHER_SPAWN, 1, 1.4);
            for (int i = 0; i < 10; i++) {
                Vec3 at = Fx.around(foot, 3, Math.PI * 2 * i / 10);
                Fx.column(
                        level,
                        tint(attack.mob, ParticleTypes.SOUL_FIRE_FLAME),
                        at,
                        2.5,
                        0.2,
                        12,
                        0.02);
                Fx.column(level, tint(attack.mob, ParticleTypes.SOUL), at, 2, 0.3, 3, 0.02);
            }
        }
    }
}
