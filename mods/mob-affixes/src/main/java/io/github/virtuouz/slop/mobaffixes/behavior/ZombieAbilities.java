package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The zombie's lesser abilities (#15), smaller and quieter forms of what {@link GravelordMoves}
 * does. See {@link Ability} for how to add one.
 */
final class ZombieAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    // Any smaller and the arms of the cross over its grave run together.
    private static final double GRAVE_SIZE = 0.8;

    private ZombieAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "zombie", new GraveSlam(), 1, 8)
                        .value("damage", 1.25)
                        .value("reach", 2.5)
                        .value("arc_degrees", 120)
                        .testedAt(1.5)
                        .build(),
                Ability.passive(Tier.IRON, "zombie", RustPlate.ID, new RustPlate())
                        .value("damage_multiplier", 0.6)
                        .value("arc_degrees", 140)
                        .value("hits", 3)
                        .build(),
                Ability.active(Tier.DIAMOND, "zombie", new ShortChain(), 1.5, 14)
                        .value("damage", 4)
                        .value("min_range", 5)
                        .value("range", 10)
                        .value("width", 1)
                        .value("pull_speed", 0.9)
                        .value("pull_seconds", 0.8)
                        .testedAt(7)
                        .build(),
                Ability.passive(Tier.DIAMOND, "zombie", ShallowGrave.ID, new ShallowGrave())
                        .value("health", 0.35)
                        .value("grave_seconds", 8)
                        .value("seal_seconds", 1)
                        .value("seal_radius", 0.9)
                        .build());
    }

    /**
     * At mod start. What is saved with a mob must be known before the first one loads, and can't be
     * made while the ability lists load.
     */
    static void register() {
        ShallowGrave.State.register();
    }

    /** A two-handed blow at what is in front of it. */
    private static final class GraveSlam extends Move {
        private static final int LOCK_TICKS = 4;

        private GraveSlam() {
            super("grave_slam", 17);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.gap(mob, target) <= values.get("grave_slam_reach")
                    && Math.abs(target.getY() - mob.getY()) < mob.getBbHeight();
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 1, 0.6F);
            attack.mob.playSound(SoundEvents.CHAIN_PLACE, 1, 0.7F);
        }

        @Override
        void warn(Attack attack, int tick) {
            // Souls stream up to its raised hands.
            Mob mob = attack.mob;
            Vec3 hands = Aim.point(mob, 0, mob.getBbHeight() + 0.35, 0);
            Fx.gather(attack.level(), ParticleTypes.SOUL_FIRE_FLAME, hands, 0.8, 1);
            if (tick % 4 == 1) {
                Fx.burst(attack.level(), Fx.GRAVE.dust(1), hands, 3, 0.15, 0);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            mob.swing(InteractionHand.MAIN_HAND);
            Vec3 ground = Aim.ground(mob, Aim.point(mob, mob.getBbWidth() / 2 + 0.8, 0.1, 0));
            Fx.sound(level, ground, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 1, 0.8);
            Fx.sound(level, ground, SoundEvents.ANVIL_LAND, 0.4, 0.7);
            Fx.debris(level, ground, 16, 0.4);
            Fx.shockwave(level, ParticleTypes.SOUL_FIRE_FLAME, ground.add(0, 0.1, 0), 8, 0.1);
            Fx.burst(level, Fx.GRAVE.fading(1.2), ground.add(0, 0.2, 0), 8, 0.3, 0);

            double reach = attack.get("reach");
            double least = Math.cos(Math.toRadians(attack.get("arc_degrees") / 2));
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            AABB area = mob.getBoundingBox().inflate(reach + 1, 1, reach + 1);
            for (LivingEntity victim : Foes.in(mob, area)) {
                Vec3 way = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                if (AreaAttacks.gap(mob, victim) <= reach
                        && way.normalize().dot(front) >= least
                        && mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, attack.get("damage"));
                }
            }
        }
    }

    /**
     * A plate on its back that takes a few hits from behind, then falls off. {@link #isWorn} tells
     * whether it is still there.
     */
    static final class RustPlate implements Behavior {
        static final String ID = "rust_plate";
        static final String HITS = "rust_plate_hits";
        // Takes the plate off its model.
        private static final String LOST = "plate_lost";

        /** Whether the plate is still on a mob that has this ability. */
        static boolean isWorn(Mob mob, Values values) {
            return Tally.get(mob, HITS) < values.whole("hits");
        }

        private static boolean takes(Mob mob, DamageSource source, Values values) {
            return isWorn(mob, values)
                    && GravelordMoves.isFromBehind(mob, source, values.get("arc_degrees"));
        }

        @Override
        public double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
            return takes(mob, source, values) ? values.get("damage_multiplier") : 1;
        }

        // Counted here, as only hits that hurt come this far.
        @Override
        public void onHurt(Mob mob, DamageSource source, float damage, Values values) {
            if (damage <= 0 || !takes(mob, source, values)) {
                return;
            }
            Tally.add(mob, HITS);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 back = back(mob);
            // Not a constant: blocks can't be used while the ability lists load.
            ParticleOptions flakes =
                    new BlockParticleOption(
                            ParticleTypes.BLOCK, Blocks.GRANITE.defaultBlockState());
            Fx.burst(level, flakes, back, 8, 0.15, 0.1);
            Fx.burst(level, ParticleTypes.CRIT, back, 4, 0.15, 0.2);
            Fx.sound(level, back, SoundEvents.ANVIL_LAND, 0.3, 1.8);
            if (!isWorn(mob, values)) {
                Fx.sound(level, back, SoundEvents.ANVIL_LAND, 0.8, 1.2);
                Fx.sound(level, back, SoundEvents.ITEM_BREAK, 1.2, 0.6);
                Fx.burst(level, flakes, back, 40, 0.3, 0.15);
                Fx.burst(level, GravelordMoves.RUST, back, 20, 0.35, 0);
            }
        }

        @Override
        public void tick(Mob mob, Values values) {
            // Here rather than at the last hit, as marks are not saved.
            if (!isWorn(mob, values)) {
                MobLooks.mark(mob, LOST, true);
            }
            // Dust would give away a Phantom one.
            if (mob.tickCount % 5 != 0 || mob.isInvisible() || !isWorn(mob, values)) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 back = back(mob);
            Vec3 across = Fx.side(Vec3.directionFromRotation(0, mob.yBodyRot));
            double width = mob.getBbWidth() / 0.6;
            // Three strips of rusted iron across its shoulders.
            for (int row = -1; row <= 1; row++) {
                ParticleOptions metal = dust(row == 0 ? 0x8A4A28 : 0x6E6A6C);
                Vec3 middle = back.add(0, row * 0.17 * width, 0);
                Vec3 edge = across.scale(0.2 * width);
                Fx.line(level, metal, middle.subtract(edge), middle.add(edge), 0.2 * width);
            }
        }

        private static ParticleOptions dust(int color) {
            return new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 1.1F);
        }

        private static Vec3 back(Mob mob) {
            Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
            return mob.position()
                    .add(front.scale(-mob.getBbWidth() / 2))
                    .add(0, mob.getBbHeight() * 0.62, 0);
        }
    }

    /** The boss's chain, shorter. */
    private static final class ShortChain extends Move {
        private static final int LOCK_TICKS = 8;

        private ShortChain() {
            super("short_chain", 18);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.gap(mob, target);
            return distance >= values.get("short_chain_min_range")
                    && distance <= values.get("short_chain_range");
        }

        /** Its left hand, lower on a child. */
        private static Vec3 hand(Mob mob) {
            double height = mob.getBbHeight();
            return Aim.point(mob, height * 0.25, height * 0.65, -height * 0.25);
        }

        private static Vec3 end(Attack attack, Vec3 from) {
            // A little further than it can be started from.
            double reach = attack.get("range") * 1.15 + attack.mob.getBbWidth() / 2;
            return Aim.stop(attack.mob, from, from.add(attack.aim.scale(reach)));
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = hand(mob);
            // Out of sight, it throws at where its target was last seen.
            if (tick <= attack.windUp - LOCK_TICKS
                    && attack.reachable()
                    && mob.hasLineOfSight(attack.target)) {
                attack.aim = Aim.at(from, attack.target);
            }
            if (tick % 3 == 0) {
                Fx.line(level, Fx.GRAVE.shade(0.7), from, end(attack, from), 0.6);
                Fx.line(level, Fx.GRAVE.dust(0.5), from, end(attack, from), 1.5);
            }
            // The chain whirls overhead, faster and faster.
            Vec3 above = mob.position().add(0, mob.getBbHeight() + 0.5, 0);
            double turn = tick * tick * 0.025;
            for (int i = 0; i < 3; i++) {
                Fx.dot(
                        level,
                        i == 1 ? GravelordMoves.RUST : GravelordMoves.IRON,
                        Fx.around(above, 1.3 * SIZE, turn - i * 0.4));
            }
            if (tick % 6 == 1) {
                Fx.sound(level, above, SoundEvents.CHAIN_HIT, 2 * SIZE, 0.7 + 0.02 * tick);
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
                if (distance < nearest
                        && (box.contains(from) || box.clip(from, to).isPresent())
                        && mob.hasLineOfSight(foe)) {
                    nearest = distance;
                    caught = foe;
                }
            }
            attack.spot = to;
            mob.playSound(SoundEvents.TRIDENT_THROW.value(), 1.2F, 0.7F);
            mob.playSound(SoundEvents.CHAIN_BREAK, 1.2F, 0.8F);
            // A raised shield stops it.
            if (caught != null && Foes.hurt(mob, caught, attack.get("damage"), true)) {
                attack.hurt.add(caught);
                Vec3 at = caught.getBoundingBox().getCenter();
                Fx.burst(attack.level(), ParticleTypes.SOUL, at, 4, 0.3, 0.05);
                Fx.burst(attack.level(), ParticleTypes.CRIT, at, 8, 0.3, 0.3);
                Fx.sound(attack.level(), at, SoundEvents.ANVIL_LAND, 0.4, 1.6);
            } else {
                GravelordMoves.ChainDrag.chain(attack.level(), from, to);
                Fx.sound(attack.level(), to, SoundEvents.CHAIN_PLACE, 1, 0.6);
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            Mob mob = attack.mob;
            Vec3 from = hand(mob);
            if (attack.hurt.isEmpty()) {
                // A miss, or a catch that got away: the chain comes back.
                if (tick <= 6) {
                    double out = tick <= 3 ? 1 : (7 - tick) / 4.0;
                    GravelordMoves.ChainDrag.chain(
                            attack.level(), from, from.lerp(attack.spot, out));
                }
                return;
            }
            if (tick > attack.ticks("pull_seconds")) {
                return;
            }
            double stop = Math.max(2.2, mob.getBbWidth() / 2 + 1.9);
            for (var entity : List.copyOf(attack.hurt)) {
                if (entity instanceof LivingEntity victim
                        && !GravelordMoves.ChainDrag.drag(attack, victim, from, stop)) {
                    attack.hurt.remove(victim);
                    // One who died or left has no place for the chain to come back from.
                    attack.spot =
                            victim.isAlive() && victim.level() == mob.level()
                                    ? victim.position()
                                    : from;
                }
            }
        }
    }

    /**
     * The first time it would die, it falls into a grave and gets up again, unless somebody stands
     * on the grave long enough. The marks are {@link #isBuried} and the saved {@link Tally} {@code
     * shallow_grave_used}.
     */
    static final class ShallowGrave implements Behavior {
        static final String ID = "shallow_grave";
        static final String USED = "shallow_grave_used";
        // As long as the getting up of its model takes.
        private static final int RISING_TICKS = 44;
        private static final String LYING = "buried";
        private static final String RISING = "rise";

        /** Where it lies, for how many ticks, and whether it had no AI before. */
        private record Buried(Vec3 at, int age, boolean noAi) {
            private static final Codec<Buried> CODEC =
                    RecordCodecBuilder.create(instance ->
                            instance.group(
                                            Vec3.CODEC.fieldOf("at").forGetter(Buried::at),
                                            Codec.INT.fieldOf("age").forGetter(Buried::age),
                                            Codec.BOOL.fieldOf("no_ai").forGetter(Buried::noAi))
                                    .apply(instance, Buried::new));
        }

        /** In a class of its own, so that it is made after the ability lists have loaded. */
        private static final class State {
            private static final AttachmentType<Buried> BURIED =
                    AttachmentRegistry.createPersistent(
                            SlopMobAffixes.id("shallow_grave"), Buried.CODEC);
            // The grave itself, made again from the above after a restart.
            private static final AttachmentType<GravelordMoves.Grave> GRAVE =
                    AttachmentRegistry.create(SlopMobAffixes.id("shallow_grave_open"));

            private static void register() {
                // Loading the class registers the attachments.
            }
        }

        static boolean isBuried(Mob mob) {
            return mob.isAlive() && mob.hasAttached(State.BURIED);
        }

        @Override
        public boolean preventDeath(Mob mob, DamageSource source, Values values) {
            if (Tally.get(mob, USED) > 0) {
                return false;
            }
            HitResult floor =
                    mob.level()
                            .clip(
                                    Aim.clip(
                                            mob.position().add(0, 0.5, 0),
                                            mob.position().add(0, -6, 0),
                                            mob));
            // No grave in thin air: over a great drop it just dies.
            if (floor.getType() == HitResult.Type.MISS) {
                return false;
            }
            Tally.add(mob, USED);
            Buried buried = new Buried(floor.getLocation(), 0, mob.isNoAi());
            mob.setAttached(State.BURIED, buried);
            mob.setHealth(1);
            mob.stopRiding();
            mob.ejectPassengers();
            // Nothing but /kill, the void and a player in creative can reach it now. Without AI it
            // isn't pushed about, and doesn't turn into a drowned down there.
            mob.setInvulnerable(true);
            mob.setNoAi(true);
            // It falls the way its body faces. The client turns the body to match these.
            mob.setYRot(mob.yBodyRot);
            AbilityMoves.hold(mob, values.ticks("grave_seconds"));
            lie(mob, buried);
            BossPoses.loop(mob, LYING);
            ServerLevel level = (ServerLevel) mob.level();
            Fx.sound(level, buried.at, SoundEvents.ZOMBIE_DEATH, 1, 0.6);
            Fx.sound(level, buried.at, SoundEvents.ROOTED_DIRT_BREAK, 1.5, 0.6);
            Fx.debris(level, buried.at, 30, 0.5);
            Fx.column(level, ParticleTypes.SOUL, buried.at, 1.2, 0.4, 8, 0.03);
            return true;
        }

        @Override
        public void tick(Mob mob, Values values) {
            Buried buried = mob.getAttached(State.BURIED);
            if (buried == null) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            GravelordMoves.Grave grave = mob.getAttached(State.GRAVE);
            if (grave == null) {
                grave = new GravelordMoves.Grave(buried.at, buried.age, GRAVE_SIZE);
                mob.setAttached(State.GRAVE, grave);
            }
            int ticks = values.ticks("grave_seconds");
            lie(mob, buried);
            if (grave.tick(level, values)) {
                mob.setAttached(State.BURIED, new Buried(buried.at, grave.age(), buried.noAi));
                int left = ticks - grave.age();
                if (!AbilityMoves.isHeld(mob)) {
                    AbilityMoves.hold(mob, left); // a restart forgets it
                }
                BossPoses.loop(mob, LYING); // a restart forgets this too
                if (left <= RISING_TICKS && !BossPoses.pose(mob, null).move().equals(RISING)) {
                    BossPoses.play(mob, RISING, left);
                }
                stir(level, buried.at, left);
                return;
            }
            mob.removeAttached(State.BURIED);
            mob.removeAttached(State.GRAVE);
            BossPoses.loop(mob, "");
            BossPoses.stop(mob);
            mob.setInvulnerable(false);
            mob.setNoAi(buried.noAi);
            mob.setPos(buried.at);
            if (grave.sealer() == null) {
                rise(mob, values);
            } else {
                die(mob, grave.sealer());
            }
        }

        /** Flat on its back, with its middle where it fell. */
        private static void lie(Mob mob, Buried buried) {
            mob.setPose(Pose.SLEEPING);
            float yaw = mob.getYRot();
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            // Where the client draws the head of a sleeping body with no bed, seen from its feet.
            double turn = Math.toRadians(yaw);
            Vec3 head = new Vec3(-Math.cos(turn), 0, Math.sin(turn));
            double half = mob.getDimensions(Pose.STANDING).height() / 2;
            mob.setPos(buried.at.subtract(head.scale(half)));
            mob.setDeltaMovement(Vec3.ZERO);
            mob.clearFire();
        }

        /** The warning that it is about to get up. */
        private static void stir(ServerLevel level, Vec3 at, int left) {
            if (left > RISING_TICKS) {
                return;
            }
            if (left == RISING_TICKS) {
                Fx.sound(level, at, SoundEvents.ZOMBIE_AMBIENT, 1.5, 0.5);
            }
            if (left % 4 == 0) {
                Fx.debris(level, at, 8, 0.4);
                Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, at.add(0, 0.3, 0), 3, 0.3, 0.02);
                Fx.sound(level, at, SoundEvents.ROOTED_DIRT_BREAK, 1, 0.5);
            }
        }

        private static void rise(Mob mob, Values values) {
            mob.setPose(Pose.STANDING);
            mob.setHealth((float) (mob.getMaxHealth() * values.get("health")));
            AbilityMoves.release(mob);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 feet = mob.position();
            Fx.sound(level, feet, SoundEvents.WARDEN_EMERGE, SIZE, 1.5);
            Fx.debris(level, feet, 30, 0.4);
            Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, feet, 2, 0.4, 12, 0.02);
            hunt(mob);
        }

        /** Gets up going for who has hurt it most, or else whoever is nearest. */
        private static void hunt(Mob mob) {
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            Aggro.fight(mob).stream()
                    .filter(fighter -> fighter.distance() <= range)
                    .map(Aggro.Fighter::player)
                    .findFirst()
                    .or(() ->
                            Effects.playersNear(mob, range).stream()
                                    .min(Comparator.comparingDouble(mob::distanceToSqr)))
                    .ifPresent(player -> Aggro.turnTo(mob, player));
        }

        /** Sealed: it dies for good, as that player's kill. */
        private static void die(Mob mob, ServerPlayer sealer) {
            DamageSource source = mob.damageSources().playerAttack(sealer);
            mob.setLastHurtByPlayer(sealer);
            mob.getCombatTracker().recordDamage(source, mob.getHealth());
            mob.setHealth(0);
            mob.die(source);
        }
    }
}
