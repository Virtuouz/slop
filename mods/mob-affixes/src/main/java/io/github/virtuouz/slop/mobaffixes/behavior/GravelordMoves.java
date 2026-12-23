package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The Gravelord: a corpse in rusted plate that carries its own gravestone. */
final class GravelordMoves extends MoveSet {
    static final double SIZE = 1.2;

    private static final ParticleOptions IRON = dust(0x6E6A6C, 1);
    private static final ParticleOptions BIG_IRON = dust(0x8C888A, 1.4F);
    private static final ParticleOptions RUST = dust(0x8A4A28, 1);
    private static final ParticleOptions ROT = dust(0x56683E, 2.2F);
    private static final ParticleOptions BONE = dust(0xD6CCA6, 1.2F);
    private static final ParticleOptions STONE =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState());

    GravelordMoves() {
        super(
                SIZE,
                new Beating(),
                List.of(
                        new Cleave("cleave", false),
                        new Cleave("enraged_cleave", true),
                        new RaiseDead(),
                        new ChainDrag(),
                        new GraveBreath(),
                        new NailVolley(),
                        new GraspingDead()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        // A child would be half the size of its model.
        if (mob instanceof Zombie zombie && zombie.isBaby()) {
            zombie.setBaby(false);
        }
        super.tick(mob, values);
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
                            zombie -> {
                                equip(zombie, EquipmentSlot.HEAD, Items.IRON_HELMET);
                                equip(zombie, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
                                equip(zombie, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
                                equip(zombie, EquipmentSlot.FEET, Items.IRON_BOOTS);
                            });
            for (Zombie zombie : risen) {
                Vec3 feet = zombie.position();
                Fx.debris(level, feet, 30, 0.4);
                Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, feet, 2.5, 0.6, 20, 0.02);
                Fx.column(level, ParticleTypes.SOUL, feet, 2, 0.8, 6, 0.04);
            }
        }

        /** Equipment that never drops, so it can't be farmed. */
        private static void equip(Mob mob, EquipmentSlot slot, Item item) {
            mob.setItemSlot(slot, new ItemStack(item));
            mob.setDropChance(slot, 0);
        }
    }

    /** Flings its chain along a marked line and hauls in the first one it catches. */
    private static final class ChainDrag extends Move {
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
                if (entity instanceof LivingEntity victim && !drag(attack, victim, from)) {
                    attack.hurt.remove(victim);
                    attack.spot = victim.position();
                }
            }
        }

        /** Pulls one step closer, unless that would go through a wall or over a drop. */
        private static boolean drag(Attack attack, LivingEntity victim, Vec3 from) {
            Mob mob = attack.mob;
            if (victim.level() != mob.level()
                    || !Effects.canAffect(victim)
                    || !mob.hasLineOfSight(victim)) {
                return false;
            }
            Vec3 way = mob.position().subtract(victim.position()).multiply(1, 0, 1);
            double speed =
                    Math.min(attack.get("pull_speed"), (way.length() - STOP_DISTANCE) * 0.35);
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
        private static void chain(ServerLevel level, Vec3 from, Vec3 to) {
            int links = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 0.25));
            for (int i = 0; i <= links; i++) {
                Fx.dot(level, i % 4 == 3 ? RUST : IRON, from.lerp(to, (double) i / links));
            }
        }
    }

    /** Vomits corpse-light and rot that slowly follows its target. */
    private static final class GraveBreath extends BeamMove {
        private GraveBreath() {
            super("grave_breath", 14);
        }

        @Override
        Vec3 origin(Mob mob) {
            return Aim.point(mob, 0.85, 1.8, 0);
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.5F, 0.6F);
            attack.mob.playSound(SoundEvents.ZOMBIE_INFECT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            ServerLevel level = attack.level();
            Vec3 mouth = origin(attack.mob);
            Fx.gather(level, ParticleTypes.SOUL_FIRE_FLAME, mouth, 1.6, 3);
            if (tick % 4 == 1) {
                Fx.burst(level, Fx.GRAVE.fading(1 + tick * 0.05), mouth, 5, 0.15, 0);
            }
            if (tick % 10 == 5) {
                Fx.sound(level, mouth, SoundEvents.SOUL_ESCAPE.value(), 2.5, 0.5);
            }
        }

        @Override
        void showAim(Attack attack, Vec3 from, Vec3 to, int tick) {
            Fx.line(attack.level(), Fx.GRAVE.shade(0.8), from, to, 0.6);
        }

        @Override
        void strike(Attack attack) {
            attack.mob.playSound(SoundEvents.ZOGLIN_ANGRY, 2, 0.5F);
            attack.mob.playSound(SoundEvents.WITHER_SHOOT, 1, 0.5F);
            super.strike(attack);
        }

        @Override
        void show(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            Vec3 way = to.subtract(from);
            double length = way.length();
            Vec3 ahead = way.normalize();
            double width = attack.get("width") / 2;
            // Corpse-light that pours out of the mouth and spreads.
            for (int i = 0; i < 10; i++) {
                Vec3 spray = Vec3.ZERO.offsetRandom(level.getRandom(), 0.16F);
                if (i < 4) {
                    Fx.fling(
                            level,
                            ParticleTypes.SOUL_FIRE_FLAME,
                            from,
                            ahead.add(spray).scale(Math.min(0.9, length * 0.09)));
                } else {
                    double along = level.getRandom().nextDouble();
                    Vec3 at = from.add(ahead.add(spray.scale(0.8)).scale(length * along));
                    Fx.dot(level, Fx.GRAVE.fading(1 + along * 2), at);
                }
            }
            // Souls and rot along the whole stream, so its reach is plain to see.
            for (int i = 0; i < 6; i++) {
                double along = level.getRandom().nextDouble();
                Vec3 at =
                        from.lerp(to, along)
                                .offsetRandom(level.getRandom(), (float) (width * (0.5 + along)));
                Fx.dot(level, i < 2 ? ParticleTypes.SOUL : i < 3 ? ROT : Fx.GRAVE.fading(2), at);
            }
            if (tick % 2 == 0) {
                Fx.helix(level, Fx.GRAVE.fading(1.3), from, to, width, 0.7, 1, tick * 0.6);
            }
            if (tick % 3 == 0) {
                Fx.burst(level, ParticleTypes.ITEM_SLIME, from, 3, 0.2, 0);
                Fx.burst(level, ParticleTypes.LARGE_SMOKE, to, 3, 0.3, 0.02);
            }
            if (tick % 8 == 0) {
                Fx.sound(level, from, SoundEvents.SOUL_ESCAPE.value(), 3, 0.5);
                Fx.sound(level, from, SoundEvents.WITHER_AMBIENT, 0.6, 0.6);
            }
        }

        @Override
        void burned(Attack attack, LivingEntity victim) {
            victim.addEffect(
                    new MobEffectInstance(
                            MobEffects.WITHER,
                            attack.ticks("wither_seconds"),
                            attack.whole("wither_level") - 1),
                    attack.mob);
        }
    }

    /** Tears coffin nails from its crown and throws them in a fan. */
    private static final class NailVolley extends Move {
        private static final int LOCK_TICKS = 6;
        private static final int TEAR_TICK = 9;

        private NailVolley() {
            super("nail_volley", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("nail_volley_min_range")
                    && distance <= values.get("nail_volley_range");
        }

        /** Its right hand as it lets go. */
        private static Vec3 hand(Mob mob) {
            return Aim.point(mob, 0.9, 1.9, 0.45);
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 1.5F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.aim = Aim.at(hand(mob), attack.target);
            }
            Vec3 crown = Aim.point(mob, 0.4, mob.getBbHeight() + 0.2, 0);
            if (tick == TEAR_TICK) {
                Fx.sound(level, crown, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1, 1.4);
                Fx.sound(level, crown, SoundEvents.CHAIN_BREAK, 1.5, 1.4);
                Fx.burst(level, ParticleTypes.CRIT, crown, 16, 0.3, 0.3);
                Fx.burst(level, RUST, crown, 10, 0.25, 0);
            }
            if (tick > TEAR_TICK && tick % 3 == 0) {
                // Short lines show where each nail will go.
                for (Vec3 way : ways(attack)) {
                    Vec3 from = hand(mob).add(way);
                    Vec3 to = Aim.stop(mob, from, from.add(way.scale(4)));
                    Fx.line(level, Fx.GRAVE.shade(0.7), from, to, 0.7);
                }
                Fx.burst(level, Fx.GRAVE.dust(0.9), hand(mob), 4, 0.2, 0);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        private static List<Vec3> ways(Attack attack) {
            int count = attack.whole("count");
            double spread = attack.get("spread_degrees");
            return java.util.stream.IntStream.range(0, count)
                    .mapToObj(i -> Aim.fan(attack.aim, (i - (count - 1) / 2.0) * spread))
                    .toList();
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            mob.playSound(SoundEvents.ARROW_SHOOT, 2, 0.5F);
            mob.playSound(SoundEvents.TRIDENT_THROW.value(), 1.5F, 1.2F);
            for (Vec3 way : ways(attack)) {
                new Nail(attack, hand(mob), way.scale(attack.get("speed"))).launch();
            }
        }
    }

    private static final class Nail extends Bolt {
        private final double damage;
        private final int witherTicks;
        private final int slowTicks;

        private Nail(Attack attack, Vec3 from, Vec3 velocity) {
            super(attack.mob, from, velocity);
            this.damage = attack.get("damage");
            this.witherTicks = attack.ticks("wither_seconds");
            this.slowTicks = attack.ticks("slow_seconds");
            this.life = 30;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            Vec3 point = to.add(velocity.normalize().scale(0.35));
            Fx.line(level, BIG_IRON, to.subtract(velocity.normalize().scale(0.35)), point, 0.18);
            Fx.dot(level, Fx.GRAVE.dust(0.8), from.lerp(to, 0.5));
            Fx.dot(level, RUST, point);
            Fx.dot(level, ParticleTypes.SOUL_FIRE_FLAME, from);
        }

        @Override
        protected void hit(LivingEntity victim) {
            if (Foes.hurt(caster, victim, damage, true)) {
                victim.addEffect(new MobEffectInstance(MobEffects.WITHER, witherTicks, 0), caster);
                victim.addEffect(
                        new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 0), caster);
            }
            Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, position, 4, 0.2, 0.1);
            fade();
        }

        @Override
        protected void fade() {
            Fx.sound(level, position, SoundEvents.CHAIN_HIT, 1, 1.5);
            Fx.burst(level, IRON, position, 6, 0.15, 0);
            Fx.burst(level, ParticleTypes.SMOKE, position, 3, 0.1, 0.02);
        }
    }

    /** Marks circles from which rotting hands burst and hold on. */
    private static final class GraspingDead extends Move {
        private static final int LOCK_TICKS = 12;
        private static final double SPREAD = 3.5;

        private GraspingDead() {
            super("grasping_dead", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("grasping_dead_range");
        }

        @Override
        void begin(Attack attack) {
            // Which way the circles around the first one lie.
            double angle = attack.mob.getRandom().nextDouble() * Math.PI * 2;
            attack.aim = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            mark(attack);
            attack.mob.playSound(SoundEvents.ZOMBIE_AMBIENT, 2, 0.4F);
        }

        /** One circle on the target, and the others around it. */
        private static void mark(Attack attack) {
            int count = attack.whole(MoveSet.isEnraged(attack.mob) ? "enraged_circles" : "circles");
            double base = Math.atan2(attack.aim.z, attack.aim.x);
            attack.spots.clear();
            for (int i = 0; i < count; i++) {
                Vec3 at =
                        i == 0
                                ? attack.spot
                                : Fx.around(
                                        attack.spot,
                                        SPREAD,
                                        base + Math.PI * 2 * (i - 1) / (count - 1));
                attack.spots.add(Aim.ground(attack.mob, at));
            }
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.position();
                mark(attack);
            }
            double radius = attack.get("radius");
            for (Vec3 spot : attack.spots) {
                if (tick % 3 == 0) {
                    Vec3 flat = spot.add(0, 0.12, 0);
                    Fx.ring(level, Fx.GRAVE.dust(1.1), flat, radius, 18, tick * 0.05);
                }
                if (tick % 6 == 0) {
                    Fx.debris(level, spot, 8, radius / 2);
                    Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, spot, 3, radius / 3, 0.01);
                }
            }
            if (tick % 7 == 1) {
                Fx.sound(level, attack.spot, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.8, 0.5);
                Fx.sound(level, attack.spot, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            int hold = attack.ticks("hold_seconds");
            for (Vec3 spot : attack.spots) {
                Fx.debris(level, spot, 40, radius / 2);
                Fx.column(level, ParticleTypes.SOUL, spot, 1.5, radius, 8, 0.03);
                Fx.sound(level, spot, SoundEvents.WARDEN_DIG, 1, 1.5);
                Fx.sound(level, spot, SoundEvents.ZOMBIE_HURT, 1.5, 0.5);
                for (LivingEntity victim : Foes.within(attack.mob, spot, radius, 2)) {
                    if (attack.hurt.add(victim)
                            && Foes.hurt(attack.mob, victim, attack.get("damage"), true)) {
                        victim.addEffect(
                                new MobEffectInstance(
                                        MobEffects.MOVEMENT_SLOWDOWN,
                                        hold,
                                        attack.whole("slow_level") - 1),
                                attack.mob);
                    }
                }
            }
            Hands hands = new Hands(level, List.copyOf(attack.spots), radius, hold);
            hands.draw(1);
            Spells.cast(attack.mob, hands);
        }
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
