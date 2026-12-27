package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Gravelord: a corpse in rusted plate that carries its own gravestone. The dead it raises leave
 * graves to rise from again, and the stone on its back shields it from behind. Its weak state is
 * {@link Unburdened}: the stone tears off, and its bare back is where to hit it.
 */
final class GravelordMoves extends MoveSet {
    static final double SIZE = 1.2;
    // The length of the spawn animation.
    private static final int ARRIVAL_TICKS = 50;

    static final ParticleOptions IRON = dust(0x6E6A6C, 1);
    static final ParticleOptions RUST = dust(0x8A4A28, 1);
    private static final ParticleOptions ROT = dust(0x56683E, 1.4F);
    private static final ParticleOptions BONE = dust(0xD6CCA6, 0.8F);
    private static final ParticleOptions STONE =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState());

    // Saved, so that the dead still leave graves after a restart. The graves themselves are not.
    private static final AttachmentType<Boolean> RAISED =
            AttachmentRegistry.create(
                    SlopMobAffixes.id("raised"),
                    builder -> builder.persistent(Codec.BOOL).copyOnDeath());
    private static final AttachmentType<Set<Mob>> THRALLS =
            AttachmentRegistry.create(SlopMobAffixes.id("thralls"));
    private static final AttachmentType<List<Grave>> GRAVES =
            AttachmentRegistry.create(SlopMobAffixes.id("graves"));

    GravelordMoves() {
        super(
                SIZE,
                new Beating(),
                List.of(
                        new Cleave("cleave", false),
                        new Cleave("enraged_cleave", true),
                        new RaiseDead(),
                        new ChainDrag(),
                        new GraspingDead()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        // A child would be half the size of its model.
        if (mob instanceof Zombie zombie && zombie.isBaby()) {
            zombie.setBaby(false);
        }
        AttributeInstance weight = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        ResourceLocation id = SlopMobAffixes.id("gravestone_weight");
        if (weight != null && !weight.hasModifier(id)) {
            weight.addTransientModifier(
                    new AttributeModifier(
                            id,
                            values.get("knockback_resistance"),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        super.tick(mob, values);
        tickGraves(mob, values);
    }

    @Override
    protected Exposure newExposure() {
        return new Unburdened();
    }

    /** Only the Grave of Nations has a body that draws itself together. */
    @Override
    protected int arrivalTicks(Mob mob) {
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR ? ARRIVAL_TICKS : 0;
    }

    @Override
    protected void arriving(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 feet = mob.position().add(0, 0.2, 0);
        Fx.sound(level, feet, SoundEvents.WARDEN_EMERGE, 2, 0.6);
        Fx.sound(level, feet, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 2, 0.4);
        Fx.sound(level, feet, SoundEvents.CHAIN_PLACE, 2, 0.5);
        Fx.debris(level, feet, 60, 2.5);
        Fx.burst(level, ParticleTypes.SOUL, feet.add(0, 0.5, 0), 20, 2, 0.02);
    }

    /** The chains that hold the stone complain more with each move, until they give. */
    @Override
    protected void specialFinished(Mob mob, Values values, int done, int limit) {
        ServerLevel level = (ServerLevel) mob.level();
        double strain = Math.min(1, (double) done / limit);
        Vec3 stone = onBack(mob, 0.5, 1.6);
        int links = (int) Math.round(4 + 26 * strain * strain);
        Fx.burst(level, IRON, stone, links, 0.45, 0);
        Fx.burst(level, RUST, stone, links / 2, 0.45, 0);
        Fx.sound(level, stone, SoundEvents.CHAIN_STEP, 1 + strain, 0.9 - 0.4 * strain);
        if (strain >= 0.6) {
            Fx.sound(level, stone, SoundEvents.CHAIN_BREAK, 1 + strain, 0.5);
            Fx.sound(level, stone, SoundEvents.LADDER_STEP, 2 * strain, 0.5);
            Fx.burst(level, STONE, stone, (int) (16 * strain), 0.35, 0.05);
        }
    }

    /** A place on its back, or in front with a negative distance. Heights grow with the boss. */
    private Vec3 onBack(Mob mob, double behind, double up) {
        double size = growth(mob);
        Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
        return mob.position().add(front.scale(-behind * size)).add(0, up * size, 0);
    }

    /** The stone on its back takes most of a blow or a shot that comes from behind. */
    @Override
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        if (!isFromBehind(mob, source, values.get("gravestone_arc_degrees"))) {
            return 1;
        }
        // Not while it can't be hurt anyway, or a flurry would ring without end.
        if (mob.invulnerableTime <= 10) {
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 stone = Aim.point(mob, -0.6, 1.6, 0);
            Fx.burst(level, STONE, stone, 20, 0.3, 0.1);
            Fx.burst(level, ParticleTypes.CRIT, stone, 6, 0.2, 0.2);
            Fx.sound(level, stone, SoundEvents.ANVIL_LAND, 0.5, 1.6);
            Fx.sound(level, stone, SoundEvents.DEEPSLATE_BREAK, 1.5, 0.8);
        }
        return values.get("gravestone_damage");
    }

    /** Whether a blow or a shot comes at the mob's body from behind, within this arc. */
    static boolean isFromBehind(Mob mob, DamageSource source, double arcDegrees) {
        Entity direct = source.getDirectEntity();
        boolean aimed =
                direct instanceof Projectile
                        || direct instanceof LivingEntity && direct == source.getEntity();
        if (!aimed || source.is(DamageTypes.THORNS) || source.is(DamageTypes.INDIRECT_MAGIC)) {
            return false;
        }
        // A projectile comes from where it flies from, not from where it happens to be.
        Vec3 from =
                direct instanceof Projectile && direct.getDeltaMovement().lengthSqr() > 1.0E-4
                        ? direct.getDeltaMovement().scale(-1)
                        : direct.position().subtract(mob.position());
        Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
        double half = Math.toRadians(arcDegrees / 2);
        return from.multiply(1, 0, 1).normalize().dot(front) <= -Math.cos(half);
    }

    private static ParticleOptions dust(int color, float size) {
        Vector3f rgb = Vec3.fromRGB24(color).toVector3f();
        return new DustParticleOptions(rgb, size);
    }

    /**
     * A time of the weak state. Slop Combat has its own, because staggering starts the state more
     * often.
     */
    private static int stateTicks(Values values, String name) {
        return values.ticks(CombatSignals.isActive() ? "combat_" + name : name);
    }

    /**
     * The chains snap and the gravestone crashes down. It fights on without it, its bare back the
     * weak spot, then walks back and heaves it up again, its back to the fight.
     *
     * <p>The stone on the ground is made of block displays, which the engine removes when the state
     * ends in any way, and after a crash.
     */
    private static final class Unburdened extends Exposure {
        private enum Stage {
            /** The chains are giving way. The stone is still on its back. */
            TEARING,
            FIGHTING,
            RETURNING,
            LIFTING
        }

        private static final double FLOOR_SEARCH = 12;
        private static final int REPATH_TICKS = 10;
        private static final ParticleOptions RAW = dust(0xC4221A, 1.5F);
        // Falls from the wound, so it is seen from a distance and from the side.
        private static final ParticleOptions DRIPS =
                new BlockParticleOption(
                        ParticleTypes.FALLING_DUST, Blocks.REDSTONE_BLOCK.defaultBlockState());

        private final List<Display.BlockDisplay> stone = new ArrayList<>();
        // Blows to its back since it last turned, by who struck them.
        private final Map<LivingEntity, Integer> backHits = new LinkedHashMap<>();
        private Stage stage = Stage.TEARING;
        private Vec3 stoneAt = Vec3.ZERO;
        private Vec3 last = Vec3.ZERO;
        private int still;
        private double nearest = Double.MAX_VALUE;
        private int stalled;
        private float liftYaw;
        private int liftStart;
        private int liftEnd;

        @Override
        Control control() {
            return switch (stage) {
                case TEARING, LIFTING -> Control.HELD;
                case FIGHTING -> Control.FREE;
                case RETURNING -> Control.STEERED;
            };
        }

        @Override
        int length() {
            return stateTicks(values, "unburdened_max_seconds");
        }

        @Override
        boolean mayUseBasics() {
            return stage == Stage.FIGHTING;
        }

        @Override
        double basicSpeed() {
            return values.get("unburdened_cleave_speed");
        }

        /** Only its back is weak. */
        @Override
        double damageMultiplier(DamageSource source) {
            return stage != Stage.TEARING
                            && isFromBehind(mob, source, values.get("gravestone_arc_degrees"))
                    ? values.get("unburdened_back_multiplier")
                    : super.damageMultiplier(source);
        }

        @Override
        boolean keepsProtection() {
            return stage == Stage.TEARING;
        }

        @Override
        void begin() {
            last = mob.position();
            Vec3 floor = floor();
            if (floor == null) {
                breakOpen(); // nothing for the stone to land on: the chains hold
                return;
            }
            stoneAt = floor;
            loop("unburdened");
            // A new cleave can interrupt the recoil once the stone has landed.
            play("stone_falls", fallTicks(), fallTicks() + 13);
            Fx.sound(level(), mob.position(), SoundEvents.CHAIN_BREAK, 3, 0.5);
            Fx.sound(level(), mob.position(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5, 0.5);
        }

        private int fallTicks() {
            return values.ticks("unburdened_fall_windup_seconds");
        }

        @Override
        void tick(int age) {
            switch (stage) {
                case TEARING -> tearing(age);
                case FIGHTING -> fighting(age);
                case RETURNING -> returning(age);
                case LIFTING -> lifting(age);
            }
            if (stage == Stage.FIGHTING || stage == Stage.RETURNING) {
                stride();
            }
            if (stage != Stage.TEARING && age % 3 == 0) {
                // The raw back, which shows where to strike.
                Vec3 back = back(0.4, 1.45);
                Fx.burst(level(), RAW, back, 5, grown(0.22), 0);
                Fx.burst(level(), DRIPS, back, 3, grown(0.18), 0);
            }
        }

        private void tearing(int age) {
            double radius = grown(values.get("unburdened_fall_radius"));
            if (age % 3 == 1) {
                Vec3 flat = stoneAt.add(0, 0.15, 0);
                Fx.ring(level(), Fx.GRAVE.dust(1.6), flat, radius, 28, age * 0.1);
                Fx.ring(level(), RUST, flat, radius * age / fallTicks(), 20, 0);
                Fx.burst(level(), IRON, back(0.5, 1.7), 10, grown(0.4), 0);
                Fx.sound(level(), stoneAt, SoundEvents.CHAIN_HIT, 2, 0.5 + 0.03 * age);
            }
            if (age >= fallTicks()) {
                fall();
            }
        }

        private void fall() {
            Vec3 floor = floor();
            if (floor == null) {
                breakOpen();
                return;
            }
            stage = Stage.FIGHTING;
            stoneAt = restingPlace(floor);
            raise();
            double radius = grown(values.get("unburdened_fall_radius"));
            for (LivingEntity victim : Foes.within(mob, floor, radius, grown(2))) {
                if (Foes.hurt(mob, victim, values.get("unburdened_fall_damage"), true)) {
                    Foes.push(victim, floor, 1.1, 0.4);
                }
            }
            Fx.sound(level(), stoneAt, SoundEvents.ANVIL_LAND, 1.5, 0.5);
            Fx.sound(level(), stoneAt, SoundEvents.DEEPSLATE_BREAK, 3, 0.5);
            Fx.sound(level(), stoneAt, SoundEvents.CHAIN_BREAK, 3, 0.8);
            Fx.debris(level(), stoneAt, 60, grown(0.8));
            Fx.shockwave(level(), ParticleTypes.CLOUD, floor.add(0, 0.2, 0), 24, radius * 0.12);
        }

        /** The ground it stands on, or below it. Null over a pit too deep to reach into. */
        @Nullable
        private Vec3 floor() {
            Vec3 feet = mob.position();
            if (!level().noCollision(mob, mob.getBoundingBox().move(0, -0.5, 0))) {
                return feet;
            }
            HitResult hit = level().clip(Aim.clip(feet, feet.subtract(0, FLOOR_SEARCH, 0), mob));
            return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
        }

        /**
         * Where the stone topples to: clear of the body, which is longer than its box, so behind it
         * or beside it. Where there is no room for that, close behind it or where it stands, so it
         * can always get back.
         */
        private Vec3 restingPlace(Vec3 floor) {
            // Across and back, as it faces. The first places are within reach for lifting it again.
            double side;
            double[][] places;
            if (AffixedMobs.get(mob).tier() == Tier.NETHER_STAR) {
                // Too long to throw it behind the tail at once: beside the body, or else past it.
                double tail = SlopMobAffixes.CONFIG.get().bodies().centipedeLength() + grown(0.6);
                side = mob.getBbWidth() / 2 + grown(0.75);
                places =
                        new double[][] {
                            {side, grown(0.5)},
                            {-side, grown(0.5)},
                            {side, grown(1.6)},
                            {-side, grown(1.6)},
                            {0, tail}
                        };
            } else {
                side = mob.getBbWidth() / 2 + grown(0.75);
                places =
                        new double[][] {
                            {side, grown(0.35)},
                            {-side, grown(0.35)},
                            {0, mob.getBbWidth() / 2 + grown(1.25)},
                            {side, grown(1.4)},
                            {-side, grown(1.4)}
                        };
            }
            Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
            Vec3 right = new Vec3(-front.z, 0, front.x);
            for (double[] place : places) {
                Vec3 spot = floor.add(right.scale(place[0])).subtract(front.scale(place[1]));
                if (canLie(floor, spot) && clearOfBody(spot)) {
                    return spot;
                }
            }
            Vec3 near = floor.subtract(front.scale(grown(1)));
            return canLie(floor, near) ? near : floor;
        }

        /** On the same ground, in the open and with nothing in between. */
        private boolean canLie(Vec3 floor, Vec3 spot) {
            HitResult under =
                    level().clip(Aim.clip(spot.add(0, 0.5, 0), spot.subtract(0, 0.1, 0), mob));
            double half = grown(0.55);
            AABB room =
                    new AABB(
                            spot.x - half,
                            spot.y + 0.01,
                            spot.z - half,
                            spot.x + half,
                            spot.y + grown(1.4),
                            spot.z + half);
            return under.getType() != HitResult.Type.MISS
                    && level().noCollision(mob, room)
                    && clear(floor.add(0, 0.5, 0), spot.add(0, 0.5, 0));
        }

        /** Whether the stone would stand in none of the parts that trail behind it. */
        private boolean clearOfBody(Vec3 spot) {
            return Bodies.parts(mob).stream()
                    .allMatch(part ->
                            part.position().subtract(spot).horizontalDistance()
                                    >= part.getBbWidth() / 2 + grown(0.55));
        }

        private boolean clear(Vec3 from, Vec3 to) {
            return level().clip(Aim.clip(from, to, mob)).getType() == HitResult.Type.MISS;
        }

        /** Builds the gravestone: a slab with a rounded top on a mossy foot, and a green cross. */
        private void raise() {
            part(Blocks.MOSSY_COBBLESTONE, 1.1, 0.18, 0.44, 0, false);
            part(Blocks.ANDESITE, 0.94, 1.08, 0.24, 0.16, false);
            part(Blocks.ANDESITE, 0.68, 0.14, 0.24, 1.24, false);
            part(Blocks.ANDESITE, 0.4, 0.12, 0.24, 1.38, false);
            part(Blocks.POLISHED_BLACKSTONE, 1, 0.09, 0.3, 0.42, false);
            part(Blocks.VERDANT_FROGLIGHT, 0.12, 0.6, 0.28, 0.62, true);
            part(Blocks.VERDANT_FROGLIGHT, 0.46, 0.12, 0.27, 0.94, true);
        }

        /**
         * One block of the stone, centered over its place.
         *
         * @param up where its underside is
         */
        private void part(
                Block block, double width, double height, double depth, double up, boolean lit) {
            CompoundTag shape = new CompoundTag();
            shape.put("translation", floats(grown(-width / 2), grown(up), grown(-depth / 2)));
            shape.put("scale", floats(grown(width), grown(height), grown(depth)));
            shape.put("left_rotation", floats(0, 0, 0, 1));
            shape.put("right_rotation", floats(0, 0, 0, 1));
            CompoundTag data = new CompoundTag();
            data.put("transformation", shape);
            data.put("block_state", NbtUtils.writeBlockState(block.defaultBlockState()));
            data.putInt("teleport_duration", 3);
            if (lit) {
                CompoundTag light = new CompoundTag();
                light.putInt("sky", 15);
                light.putInt("block", 15);
                data.put("brightness", light);
            }
            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level());
            display.load(data);
            display.moveTo(stoneAt.x, stoneAt.y, stoneAt.z, mob.yBodyRot, 0);
            stone.add(place(display));
        }

        private static ListTag floats(double... numbers) {
            ListTag list = new ListTag();
            for (double number : numbers) {
                list.add(FloatTag.valueOf((float) number));
            }
            return list;
        }

        /**
         * With several players, it whirls now and then on whoever has been at its back the most, so
         * that one player can't keep it turned away for the others.
         */
        private void turnOnBack(int age) {
            int every = Math.max(1, values.ticks("unburdened_turn_seconds"));
            if (age % every != 0 || MoveSet.isAttacking(mob)) {
                return;
            }
            backHits.keySet().removeIf(foe -> !Effects.canAffect(foe) || foe.level() != level());
            backHits.remove(mob.getTarget());
            Map.Entry<LivingEntity, Integer> most =
                    backHits.entrySet().stream().max(Map.Entry.comparingByValue()).orElse(null);
            if (most != null && Picks.fighters(mob).size() > 1) {
                LivingEntity striker = most.getKey();
                Aggro.claim(
                        mob,
                        striker,
                        every,
                        () ->
                                stage == Stage.FIGHTING
                                        && MoveSet.exposure(mob, Unburdened.class) == this);
                Picks.call(striker);
                Fx.sound(level(), mob.position(), SoundEvents.ZOMBIE_AMBIENT, 2, 0.4);
            }
            backHits.clear();
        }

        private void fighting(int age) {
            turnOnBack(age);
            if (age >= stateTicks(values, "vulnerable_seconds") && !MoveSet.isAttacking(mob)) {
                stage = Stage.RETURNING;
                mob.getNavigation().stop();
                Fx.sound(level(), mob.position(), SoundEvents.ZOMBIE_AMBIENT, 2, 0.4);
                Fx.sound(level(), stoneAt, SoundEvents.BELL_RESONATE, 2, 0.6);
            }
        }

        private void returning(int age) {
            if (atStone()) {
                startLifting(age);
                return;
            }
            double distance = mob.position().distanceTo(stoneAt);
            // Going around something counts as getting there, even while it leads away.
            Path path = mob.getNavigation().getPath();
            boolean onTheWay = path != null && path.canReach() && !path.isDone() && still == 0;
            if (distance < nearest - 0.5 || onTheWay) {
                nearest = Math.min(nearest, distance);
                stalled = 0;
            } else if (++stalled >= values.ticks("unburdened_give_up_seconds")) {
                breakOpen(); // no way there: the chains drag the stone back
                return;
            }
            if (mob.getNavigation().isDone() || age % REPATH_TICKS == 0) {
                double speed = values.get("unburdened_return_speed");
                mob.getNavigation().moveTo(stoneAt.x, stoneAt.y, stoneAt.z, speed);
            }
            if (age % 4 == 0) {
                // A faint chain shows where it is heading.
                Fx.line(level(), IRON, back(0.4, 1.4), stoneAt.add(0, grown(0.8), 0), 0.45);
                Fx.ring(level(), Fx.GRAVE.dust(1), stoneAt.add(0, 0.15, 0), grown(0.9), 14, 0);
            }
        }

        private boolean atStone() {
            Vec3 way = stoneAt.subtract(mob.position());
            return way.horizontalDistance() <= mob.getBbWidth() / 2 + grown(0.9)
                    && Math.abs(way.y) <= grown(1.5)
                    && clear(mob.position().add(0, grown(1), 0), stoneAt.add(0, grown(0.8), 0));
        }

        private void startLifting(int age) {
            stage = Stage.LIFTING;
            mob.getNavigation().stop();
            loop("unburdened");
            // Its back to whoever it fights.
            LivingEntity target = rival();
            Vec3 away =
                    target == null
                            ? Vec3.directionFromRotation(0, mob.yBodyRot)
                            : mob.position().subtract(target.position());
            liftYaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
            liftStart = age;
            liftEnd = age + values.ticks("unburdened_lift_seconds");
            face();
            heave(age);
        }

        /**
         * The one it is fighting: its target, or else the nearest player. With several players the
         * others may be anywhere, which is what lets them get at its back.
         */
        @Nullable
        private LivingEntity rival() {
            LivingEntity target = mob.getTarget();
            if (target != null && target.level() == mob.level() && Effects.canAffect(target)) {
                return target;
            }
            return level().players().stream()
                    .filter(Effects::canAffect)
                    .filter(player -> player.distanceToSqr(mob) < 32 * 32)
                    .min(Comparator.comparingDouble(player -> player.distanceToSqr(mob)))
                    .orElse(null);
        }

        /** Plays the lift over the time it now takes, which may not pass the state's limit. */
        private void heave(int age) {
            setRemaining(Math.min(liftEnd, length()) - age);
            play("stone_lift", liftEnd - age, liftEnd - age + 4);
            Fx.sound(level(), stoneAt, SoundEvents.CHAIN_PLACE, 2, 0.5);
            Fx.sound(level(), mob.position(), SoundEvents.ZOMBIE_HURT, 1, 0.4);
        }

        private void face() {
            mob.setYRot(liftYaw);
            mob.setYBodyRot(liftYaw);
            mob.setYHeadRot(liftYaw);
        }

        /** The stone leaves the ground and rises to its back. */
        private void lifting(int age) {
            face();
            double done = Math.clamp((double) (age - liftStart) / (liftEnd - liftStart), 0, 1);
            // Up to its shoulders, where the model carries it.
            Vec3 at = stoneAt.lerp(back(0.45, 1.5), done);
            for (Display.BlockDisplay part : stone) {
                part.setPos(at);
            }
            if (age % 3 == 0) {
                Vec3 middle = at.add(0, grown(0.8), 0);
                Fx.line(level(), IRON, back(0.3, 1.8), middle, 0.2);
                Fx.line(level(), RUST, back(0.3, 1.2), middle, 0.35);
                // A ring closes as the stone comes up.
                Vec3 feet = mob.position().add(0, 0.2, 0);
                for (int i = 0; i < done * 24; i++) {
                    double angle = Math.PI * 2 * i / 24;
                    Fx.dot(
                            level(),
                            ParticleTypes.SOUL_FIRE_FLAME,
                            Fx.around(feet, grown(1.1), angle));
                }
            }
        }

        /** Its back, at a height that grows with it. */
        private Vec3 back(double behind, double up) {
            Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
            return mob.position().add(front.scale(-grown(behind))).add(0, grown(up), 0);
        }

        /** A loop takes the place of walking, so it chooses between two. */
        private void stride() {
            still = mob.position().subtract(last).horizontalDistanceSqr() > 1.0E-4 ? 0 : still + 1;
            last = mob.position();
            loop(still < 4 ? "unburdened_walk" : "unburdened");
        }

        @Override
        void hurt(DamageSource source, float lost) {
            if (stage == Stage.TEARING
                    || !isFromBehind(mob, source, values.get("gravestone_arc_degrees"))) {
                return;
            }
            if (source.getEntity() instanceof Player player) {
                backHits.merge(player, 1, Integer::sum);
            }
            Vec3 back = back(0.45, 1.45);
            Fx.burst(level(), RAW, back, 24, grown(0.3), 0);
            Fx.burst(level(), ParticleTypes.CRIT, back, 14, grown(0.2), 0.35);
            Fx.sound(level(), back, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.7, 1.5);
            if (stage == Stage.LIFTING) {
                // It loses its grip: the stone drops back and it starts to heave again.
                liftStart = age();
                liftEnd += values.ticks("unburdened_lift_delay_seconds");
                Fx.sound(level(), back, SoundEvents.CHAIN_BREAK, 2, 0.7);
                Fx.debris(level(), stoneAt, 20, grown(0.5));
                heave(age());
            }
        }

        @Override
        void end(Ending ending) {
            // The engine removes the stone itself.
            if (ending == Ending.CUT_SHORT) {
                return;
            }
            mob.getNavigation().stop();
            if (stone.isEmpty()) {
                return;
            }
            Vec3 from = stone.getFirst().position().add(0, grown(0.8), 0);
            Vec3 back = back(0.5, 1.5);
            Fx.line(level(), IRON, from, back, 0.2);
            Fx.burst(level(), STONE, from, 30, grown(0.4), 0.05);
            Fx.burst(level(), STONE, back, 30, grown(0.4), 0.05);
            Fx.sound(level(), back, SoundEvents.CHAIN_PLACE, 3, 0.5);
            Fx.sound(level(), back, SoundEvents.ANVIL_LAND, 1, 0.7);
        }
    }

    /** Brings its weight down on its fists. Enraged, it does so faster and more often. */
    private static final class Cleave extends Move {
        // Ticks of the animation, to keep its pace when the wind-up is changed.
        private static final int ANIMATION_STRIKE = 22;
        private static final int ANIMATION_RECOVERY = 22;
        private static final int LOCK_TICKS = 4;

        private final boolean enraged;

        private Cleave(String name, boolean enraged) {
            super(name, ANIMATION_RECOVERY);
            this.enraged = enraged;
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return MoveSet.isEnraged(mob) == enraged
                    && AreaAttacks.inReach(mob, target, values.get("cleave_reach"));
        }

        @Override
        void begin(Attack attack) {
            if (MoveSet.exposure(attack.mob, Unburdened.class) != null) {
                // With the stone gone, it strikes with its fists.
                BossPoses.play(attack.mob, "unburdened_cleave", attack.windUp);
            } else if (enraged) {
                // The faster swing is still the same animation.
                BossPoses.play(attack.mob, "cleave", attack.windUp);
            }
            attack.mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 1.5F, 0.5F);
            attack.mob.playSound(SoundEvents.CHAIN_PLACE, 1.5F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            // Souls stream up to the raised stone.
            Vec3 stone = Aim.point(attack.mob, -0.1, 3, 0);
            Fx.gather(attack.level(), ParticleTypes.SOUL_FIRE_FLAME, stone, 1.2, 2);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp - LOCK_TICKS;
        }

        @Override
        int recovery(Attack attack) {
            return Math.max(1, ANIMATION_RECOVERY * attack.windUp / ANIMATION_STRIKE);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 ground = Aim.ground(mob, Aim.point(mob, 1.6, 0.1, 0));
            Fx.sound(level, ground, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 1.5, 0.6);
            Fx.sound(level, ground, SoundEvents.ANVIL_LAND, 0.7, 0.5);
            Fx.debris(level, ground, 30, 0.6);
            Fx.shockwave(level, ParticleTypes.SOUL_FIRE_FLAME, ground.add(0, 0.1, 0), 14, 0.18);
            Fx.burst(level, Fx.GRAVE.fading(1.8), ground.add(0, 0.3, 0), 16, 0.5, 0);
            Fx.burst(level, ParticleTypes.SOUL, ground.add(0, 0.3, 0), 5, 0.4, 0.03);

            String prefix = MoveSet.exposure(mob, Unburdened.class) == null ? "" : "unburdened_";
            String kind = prefix + name() + "_";
            double damage =
                    attack.values.get("cleave_damage")
                            * switch (AffixedMobs.get(mob).tier()) {
                                case NETHERITE -> attack.values.get(kind + "netherite_multiplier");
                                case NETHER_STAR ->
                                        attack.values.get(kind + "nether_star_multiplier");
                                default -> 1;
                            };
            double reach = attack.values.get("cleave_reach");
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            AABB area = mob.getBoundingBox().inflate(reach, 1, reach);
            for (LivingEntity victim : Foes.in(mob, area)) {
                Vec3 way = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                if (way.normalize().dot(front) > 0.35 && mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, damage);
                }
            }
        }
    }

    /** Calls iron-clad dead out of the earth. */
    private static final class RaiseDead extends Move {
        private RaiseDead() {
            super("raise_dead", 15);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("raise_dead_range")
                    && Summons.of(mob).size() < values.whole("raise_dead_max");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5F, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 feet = attack.mob.position().add(0, 0.15, 0);
            if (tick % 3 == 0) {
                double radius = 1 + 2.0 * tick / attack.windUp;
                Fx.ring(level, Fx.GRAVE.fading(1.2), feet, radius, 20, tick * 0.1);
                Vec3 grave = Fx.around(feet, 1 + attack.mob.getRandom().nextDouble() * 2, tick);
                Fx.debris(level, grave, 10, 0.3);
                Fx.burst(level, ParticleTypes.SOUL, grave.add(0, 0.2, 0), 2, 0.2, 0.02);
            }
            Fx.gather(level, ParticleTypes.SCULK_SOUL, feet.add(0, 0.3, 0), 2.5, 1);
            if (tick % 8 == 4) {
                Fx.sound(level, feet, SoundEvents.SOUL_SAND_BREAK, 1.5, 0.5);
                Fx.sound(level, feet, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            attack.mob.playSound(SoundEvents.WARDEN_EMERGE, 1.5F, 1.3F);
            List<Zombie> risen =
                    Summons.call(
                            attack.mob,
                            EntityType.ZOMBIE,
                            attack.whole("count"),
                            attack.whole("max"),
                            GravelordMoves::arm);
            Picks.share(attack, risen);
            for (Zombie zombie : risen) {
                Vec3 feet = zombie.position();
                Fx.debris(level, feet, 30, 0.4);
                Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, feet, 2.5, 0.6, 20, 0.02);
                Fx.column(level, ParticleTypes.SOUL, feet, 2, 0.8, 6, 0.04);
            }
        }
    }

    /** Flings its chain along a marked line and hauls in the first one it catches. */
    static final class ChainDrag extends Move {
        private static final int LOCK_TICKS = 8;
        private static final double STOP_DISTANCE = 2.2;
        private static final double DROP_LIMIT = 4;

        private ChainDrag() {
            super("chain_drag", 18);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("chain_drag_min_range")
                    && distance <= values.get("chain_drag_range");
        }

        /** Its left hand, which holds the chain. */
        private static Vec3 hand(Mob mob) {
            return Aim.point(mob, 0.8, 1.5, -0.6);
        }

        private static Vec3 end(Attack attack, Vec3 from) {
            // A little further than it can be started from.
            double reach = attack.get("range") * 1.15;
            return Aim.stop(attack.mob, from, from.add(attack.aim.scale(reach)));
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 from = hand(attack.mob);
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.aim = Aim.at(from, attack.target);
            }
            if (tick % 3 == 0) {
                Fx.line(level, Fx.GRAVE.shade(0.9), from, end(attack, from), 0.5);
                Fx.line(level, Fx.GRAVE.dust(0.6), from, end(attack, from), 1.5);
            }
            // The chain whirls overhead, faster and faster.
            Vec3 above = attack.mob.position().add(0, attack.mob.getBbHeight() + 0.7, 0);
            double turn = tick * tick * 0.025;
            for (int i = 0; i < 3; i++) {
                Fx.dot(level, i == 1 ? RUST : IRON, Fx.around(above, 1.3, turn - i * 0.3));
            }
            if (tick % 6 == 1) {
                Fx.sound(level, above, SoundEvents.CHAIN_HIT, 2, 0.5 + 0.02 * tick);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = hand(mob);
            Vec3 to = end(attack, from);
            double width = attack.get("width") / 2;
            LivingEntity caught = null;
            double nearest = Double.MAX_VALUE;
            for (LivingEntity foe : Foes.in(mob, new AABB(from, to).inflate(width + 1))) {
                AABB box = foe.getBoundingBox().inflate(width);
                double distance = foe.distanceToSqr(from);
                if (distance < nearest && (box.contains(from) || box.clip(from, to).isPresent())) {
                    nearest = distance;
                    caught = foe;
                }
            }
            attack.spot = to;
            mob.playSound(SoundEvents.TRIDENT_THROW.value(), 2, 0.5F);
            mob.playSound(SoundEvents.CHAIN_BREAK, 2, 0.6F);
            // A raised shield stops it.
            if (caught != null && Foes.hurt(mob, caught, attack.get("damage"), true)) {
                attack.hurt.add(caught);
                Vec3 at = caught.getBoundingBox().getCenter();
                Fx.burst(attack.level(), ParticleTypes.SOUL, at, 8, 0.3, 0.05);
                Fx.burst(attack.level(), ParticleTypes.CRIT, at, 12, 0.3, 0.3);
                Fx.sound(attack.level(), at, SoundEvents.ANVIL_LAND, 0.6, 1.4);
            } else {
                chain(attack.level(), from, to);
                Fx.sound(attack.level(), to, SoundEvents.CHAIN_PLACE, 1.5, 0.5);
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            Vec3 from = hand(attack.mob);
            if (attack.hurt.isEmpty()) {
                // A miss: the chain lies taut for a moment, then comes back.
                if (tick <= 6) {
                    double out = tick <= 3 ? 1 : (7 - tick) / 4.0;
                    chain(attack.level(), from, from.lerp(attack.spot, out));
                }
                return;
            }
            if (tick > attack.ticks("pull_seconds")) {
                return;
            }
            for (var entity : List.copyOf(attack.hurt)) {
                if (entity instanceof LivingEntity victim
                        && !drag(attack, victim, from, STOP_DISTANCE)) {
                    attack.hurt.remove(victim);
                    attack.spot = victim.position();
                }
            }
        }

        /**
         * Pulls one step closer, unless that would go through a wall or over a drop.
         *
         * @param stop how close to the mob's middle it pulls
         */
        static boolean drag(Attack attack, LivingEntity victim, Vec3 from, double stop) {
            Mob mob = attack.mob;
            if (victim.level() != mob.level()
                    || !Effects.canAffect(victim)
                    || !mob.hasLineOfSight(victim)) {
                return false;
            }
            Vec3 way = mob.position().subtract(victim.position()).multiply(1, 0, 1);
            double speed = Math.min(attack.get("pull_speed"), (way.length() - stop) * 0.35);
            chain(attack.level(), from, victim.position().add(0, victim.getBbHeight() * 0.55, 0));
            if (speed <= 0) {
                return true;
            }
            Vec3 step = way.normalize().scale(speed);
            Vec3 ahead = victim.position().add(step);
            HitResult floor =
                    mob.level()
                            .clip(
                                    Aim.clip(
                                            ahead.add(0, 0.5, 0),
                                            ahead.subtract(0, DROP_LIMIT, 0),
                                            victim));
            if (floor.getType() == HitResult.Type.MISS) {
                victim.setDeltaMovement(0, victim.getDeltaMovement().y, 0);
                victim.hurtMarked = true;
                return false;
            }
            double up = victim.onGround() ? 0.1 : victim.getDeltaMovement().y;
            victim.setDeltaMovement(step.x, up, step.z);
            victim.hurtMarked = true; // or players' own games don't move them
            return true;
        }

        /** Iron links with patches of rust. */
        static void chain(ServerLevel level, Vec3 from, Vec3 to) {
            int links = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.25));
            for (int i = 0; i <= links; i++) {
                Fx.dot(level, i % 4 == 3 ? RUST : IRON, from.lerp(to, (double) i / links));
            }
        }
    }

    /** Makes every open grave burst: hands seize those beside it, and its dead climb out again. */
    private static final class GraspingDead extends Move {
        private GraspingDead() {
            super("grasping_dead", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !graves(mob).isEmpty()
                    && mob.distanceTo(target) <= values.get("grasping_dead_range");
        }

        @Override
        void begin(Attack attack) {
            // Only these burst: a grave that opens during the warning had none of its own.
            graves(attack.mob).forEach(grave -> attack.spots.add(grave.at));
            attack.mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 2, 0.4F);
        }

        private static double radius(Attack attack) {
            return attack.get(MoveSet.isEnraged(attack.mob) ? "enraged_radius" : "radius");
        }

        /** Those of the marked graves that nobody has sealed since. */
        private static List<Grave> marked(Attack attack) {
            return graves(attack.mob).stream()
                    .filter(grave -> attack.spots.contains(grave.at))
                    .toList();
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            double radius = radius(attack);
            for (Grave grave : marked(attack)) {
                Vec3 spot = grave.at;
                if (tick % 3 == 0) {
                    Vec3 flat = spot.add(0, 0.15, 0);
                    Fx.ring(level, Fx.GRAVE.dust(1.3), flat, radius, 20, tick * 0.05);
                }
                if (tick % 5 == 0) {
                    Fx.debris(level, spot, 10, radius / 2);
                    Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, spot, 4, radius / 3, 0.02);
                }
                if (tick % 7 == 1) {
                    Fx.sound(level, spot, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8, 0.5);
                    Fx.sound(level, spot, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.5);
                }
                // Somebody is close enough to be seized: make it impossible to miss.
                if (tick % 4 == 1 && !Foes.within(attack.mob, spot, radius, 2).isEmpty()) {
                    Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, spot, 2.5, 0.4, 14, 0.02);
                    Fx.sound(level, spot, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.5, 1.6);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            double radius = radius(attack);
            int hold = attack.ticks("hold_seconds");
            List<Grave> bursting = marked(attack);
            for (Grave grave : bursting) {
                Vec3 spot = grave.at;
                Fx.debris(level, spot, 40, radius / 2);
                Fx.column(level, ParticleTypes.SOUL, spot, 1.5, radius, 8, 0.03);
                Fx.sound(level, spot, SoundEvents.WARDEN_DIG, 1, 1.5);
                Fx.sound(level, spot, SoundEvents.ZOMBIE_HURT, 1.5, 0.5);
                for (LivingEntity victim : Foes.within(mob, spot, radius, 2)) {
                    if (attack.hurt.add(victim)
                            && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                        victim.addEffect(
                                new MobEffectInstance(
                                        MobEffects.MOVEMENT_SLOWDOWN,
                                        hold,
                                        attack.whole("slow_level") - 1),
                                mob);
                    }
                }
                // With no room left in its army, the grave stays open.
                if (!Summons.call(
                                mob,
                                EntityType.ZOMBIE,
                                1,
                                attack.values.whole("raise_dead_max"),
                                zombie -> {
                                    arm(zombie);
                                    zombie.moveTo(spot.x, spot.y, spot.z, mob.getYRot(), 0);
                                })
                        .isEmpty()) {
                    graves(mob).remove(grave);
                }
            }
            if (!bursting.isEmpty()) {
                List<Vec3> spots = bursting.stream().map(grave -> grave.at).toList();
                Hands hands = new Hands(level, spots, radius, hold);
                hands.draw(1);
                Spells.cast(mob, hands);
            }
        }
    }

    /** Where one of its dead fell. It stays open until somebody stands on it long enough. */
    static final class Grave {
        private final Vec3 at;
        private final double size;
        private int age;
        private int sealing;
        @Nullable private ServerPlayer sealer;

        private Grave(Vec3 at) {
            this(at, 0, 1);
        }

        /**
         * @param age in ticks, for one that was open before a restart
         * @param size how tall its cross is and how loud it is, next to the boss's
         */
        Grave(Vec3 at, int age, double size) {
            this.at = at;
            this.age = age;
            this.size = size;
        }

        int age() {
            return age;
        }

        /** Who sealed it, or null. */
        @Nullable
        ServerPlayer sealer() {
            return sealer;
        }

        /** Returns false when it is gone. */
        boolean tick(ServerLevel level, Values values) {
            double radius = values.get("seal_radius");
            ServerPlayer on =
                    level.players().stream()
                            .filter(player -> stands(player, radius))
                            .findFirst()
                            .orElse(null);
            boolean stoodOn = on != null;
            sealing = stoodOn ? sealing + 1 : 0;
            int needed = Math.max(1, values.ticks("seal_seconds"));
            if (sealing >= needed) {
                sealer = on;
                seal(level);
                return false;
            }
            if (++age >= values.ticks("grave_seconds")) {
                Fx.burst(level, ParticleTypes.SMOKE, at.add(0, 0.4, 0), 8, 0.3, 0.02);
                return false;
            }
            if (age % 4 == 1) {
                draw(level, radius, stoodOn);
            }
            if (stoodOn && sealing % 3 == 1) {
                // A white ring closes around it as the seal takes hold.
                double done = (double) sealing / needed;
                Vec3 flat = at.add(0, 0.25, 0);
                for (int i = 0; i < done * 20; i++) {
                    double angle = Math.PI * 2 * i / 20;
                    Fx.dot(level, ParticleTypes.END_ROD, Fx.around(flat, radius, angle));
                }
                Fx.sound(level, at, SoundEvents.SOUL_SAND_PLACE, 1.5 * size, 0.6 + done);
            }
            return true;
        }

        private boolean stands(ServerPlayer player, double radius) {
            Vec3 way = player.position().subtract(at);
            return player.isAlive()
                    && !Downed.is(player)
                    && !player.isSpectator()
                    && way.horizontalDistance() <= radius
                    && Math.abs(way.y) < 1.5;
        }

        /**
         * A ring on the ground and a glowing cross. The cross stays below eye height, and isn't
         * drawn while somebody stands there, so that it doesn't block their view.
         */
        private void draw(ServerLevel level, double radius, boolean stoodOn) {
            Fx.ring(level, Fx.GRAVE.dust(1), at.add(0, 0.1, 0), radius, 16, age * 0.02);
            if (age % 8 == 1) {
                Fx.dot(level, ParticleTypes.SOUL, at.add(0, 0.2, 0));
            }
            if (stoodOn) {
                return;
            }
            ParticleOptions glow = Fx.GRAVE.dust(1.2);
            Fx.line(level, glow, at.add(0, 0.15, 0), at.add(0, 1.2 * size, 0), 0.15);
            for (double side : new double[] {-0.36, -0.18, 0.18, 0.36}) {
                Fx.dot(level, glow, at.add(side * size, 0.85 * size, 0));
                Fx.dot(level, glow, at.add(0, 0.85 * size, side * size));
            }
        }

        private void seal(ServerLevel level) {
            Fx.sound(level, at, SoundEvents.BELL_BLOCK, 1.5 * size, 1.4);
            Fx.sound(level, at, SoundEvents.BEACON_DEACTIVATE, 1.5 * size, 1.6);
            Fx.burst(level, ParticleTypes.END_ROD, at.add(0, 0.4, 0), 30, 0.3, 0.08);
            Fx.debris(level, at, 30, 0.4);
        }
    }

    private static List<Grave> graves(Mob mob) {
        return mob.getAttachedOrCreate(GRAVES, ArrayList::new);
    }

    /** Opens graves where its raised dead have fallen, and keeps the open ones. */
    private static void tickGraves(Mob mob, Values values) {
        Set<Mob> thralls = mob.getAttachedOrCreate(THRALLS, HashSet::new);
        for (Mob called : Summons.of(mob)) {
            if (called.hasAttached(RAISED)) {
                thralls.add(called);
            }
        }
        List<Grave> graves = graves(mob);
        for (Iterator<Mob> it = thralls.iterator(); it.hasNext(); ) {
            Mob thrall = it.next();
            if (thrall.isDeadOrDying() && thrall.level() == mob.level()) {
                graves.add(new Grave(Aim.ground(thrall, thrall.position())));
                it.remove();
            } else if (thrall.isRemoved()) {
                it.remove(); // unloaded or discarded, not killed
            }
        }
        while (graves.size() > values.whole("grave_max")) {
            graves.removeFirst();
        }
        ServerLevel level = (ServerLevel) mob.level();
        graves.removeIf(grave -> !grave.tick(level, values));
    }

    /** Iron that never drops, so it can't be farmed. */
    private static void arm(Zombie zombie) {
        Item[] iron = {
            Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET
        };
        EquipmentSlot[] slots = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
        };
        for (int i = 0; i < slots.length; i++) {
            zombie.setItemSlot(slots[i], new ItemStack(iron[i]));
            zombie.setDropChance(slots[i], 0);
        }
        zombie.setAttached(RAISED, true);
    }

    /** The hands that stay up while they hold. Only for show. */
    private static final class Hands implements Spells.Spell {
        private static final int PER_CIRCLE = 3;

        private final ServerLevel level;
        private final List<Vec3> spots;
        private final double radius;
        private final int life;
        private int age;

        private Hands(ServerLevel level, List<Vec3> spots, double radius, int life) {
            this.level = level;
            this.spots = spots;
            this.radius = radius;
            this.life = life;
        }

        @Override
        public boolean tick() {
            age++;
            if (age == 3 || age % 6 == 0) {
                draw(Math.min(1, 0.5 + age / 6.0));
            }
            return age < life;
        }

        /**
         * @param risen how far out of the ground they are, up to 1
         */
        private void draw(double risen) {
            for (Vec3 spot : spots) {
                for (int i = 0; i < PER_CIRCLE; i++) {
                    hand(spot, Math.PI * 2 * i / PER_CIRCLE + spot.x + spot.z, risen);
                }
            }
        }

        /** A forearm out of the ground, with fingers clawing toward the middle. */
        private void hand(Vec3 middle, double angle, double risen) {
            Vec3 foot = Fx.around(middle, radius * 0.6, angle);
            Vec3 in = middle.subtract(foot).normalize();
            Vec3 across = Fx.side(in);
            Vec3 wrist = foot.add(in.scale(-0.1)).add(0, 1.2 * risen, 0);
            // Two strands make an arm as thick as a corpse's.
            for (double edge : new double[] {-0.08, 0.08}) {
                Vec3 offset = across.scale(edge);
                Fx.line(level, ROT, foot.add(offset), wrist.add(offset), 0.2);
            }
            for (int finger = -1; finger <= 1; finger++) {
                Vec3 knuckle = wrist.add(across.scale(finger * 0.28)).add(0, 0.35 * risen, 0);
                Vec3 tip = knuckle.add(in.scale(0.35)).add(0, -0.08, 0);
                Fx.line(level, BONE, wrist, knuckle, 0.15);
                Fx.line(level, BONE, knuckle, tip, 0.15);
            }
        }
    }

    /** Beats its gravestone until it tolls, then roars. */
    private static final class Beating extends Enrage {
        private Beating() {
            super(Fx.GRAVE, SoundEvents.ZOGLIN_ANGRY, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            // Each downstroke makes the stone toll.
            if (tick == attack.windUp * 11 / 20 || tick == attack.windUp * 16 / 20) {
                ServerLevel level = attack.level();
                Vec3 stone = Aim.point(attack.mob, 0.9, 1.5, 0);
                Fx.sound(level, stone, SoundEvents.ANVIL_LAND, 1, 0.5);
                Fx.sound(level, stone, SoundEvents.DEEPSLATE_BREAK, 2, 0.5);
                Fx.burst(level, STONE, stone, 24, 0.35, 0.1);
                Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, stone, 10, 0.2, 0.08);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            ServerLevel level = attack.level();
            Vec3 feet = attack.mob.position();
            Fx.sound(level, feet, SoundEvents.BELL_BLOCK, 3, 0.5);
            Fx.sound(level, feet, SoundEvents.BELL_RESONATE, 3, 0.5);
            Fx.column(level, ParticleTypes.SOUL, feet, 4, 1.5, 30, 0.05);
            Fx.shockwave(level, ParticleTypes.SOUL_FIRE_FLAME, feet.add(0, 0.2, 0), 32, 0.3);
        }
    }
}
