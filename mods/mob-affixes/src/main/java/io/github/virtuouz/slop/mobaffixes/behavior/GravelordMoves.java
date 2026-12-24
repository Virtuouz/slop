package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Gravelord: a corpse in rusted plate that carries its own gravestone. The dead it raises leave
 * graves to rise from again, and the stone on its back shields it from behind.
 */
final class GravelordMoves extends MoveSet {
    static final double SIZE = 1.2;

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

    /** Slams the gravestone down in front of it. Enraged, it does so faster and more often. */
    private static final class Cleave extends Move {
        // Ticks of the animation, to keep its pace when the wind-up is changed.
        private static final int ANIMATION_STRIKE = 12;
        private static final int ANIMATION_RECOVERY = 17;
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
            if (enraged) {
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

            double reach = attack.values.get("cleave_reach");
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            AABB area = mob.getBoundingBox().inflate(reach, 1, reach);
            for (LivingEntity victim : Foes.in(mob, area)) {
                Vec3 way = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                if (way.normalize().dot(front) > 0.35 && mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, attack.values.get("cleave_damage"));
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
            // Its two fists land on the stone at these points of the animation.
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
