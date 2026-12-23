package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Archsummoner: a blood priest who fights with his chained grimoire and his flock. */
final class ArchsummonerMoves extends MoveSet {
    static final double SIZE = 1.25;

    private static final Fx.Theme BLOOD = Fx.BLOOD;
    private static final Fx.Theme IRON = new Fx.Theme(0x6E625C, 0x2A2220);
    private static final Fx.Theme PAPER = new Fx.Theme(0xE8DCB4, 0x8C7A58);

    private static final ParticleOptions PAPER_SCRAP =
            new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PAPER));

    // The evoker's own AI only flees or strolls, so it has to be told to come closer.
    private static final int WALK_TICKS = 10;
    private static final double WALK_SPEED = 0.6;
    // The resistance lasts twice this, so it ends within a second of the last mob dying.
    private static final int CHECK_TICKS = 10;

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
    }

    @Override
    public void tick(Mob mob, Values values) {
        super.tick(mob, values);
        if (Cooldowns.use(mob, "archsummoner.check", CHECK_TICKS)) {
            int resistance = values.whole("dark_congregation_resistance_level");
            if (resistance > 0 && !Summons.of(mob).isEmpty()) {
                mob.addEffect(
                        new MobEffectInstance(
                                MobEffects.DAMAGE_RESISTANCE,
                                CHECK_TICKS * 2,
                                resistance - 1,
                                false,
                                false,
                                false));
            }
        }
        LivingEntity target = mob.getTarget();
        if (!isAttacking(mob)
                && target != null
                && target.level() == mob.level()
                && Effects.canAffect(target)
                && (mob.distanceTo(target) > values.get("approach_range")
                        || !mob.hasLineOfSight(target))
                && Cooldowns.use(mob, "archsummoner.walk", WALK_TICKS)) {
            mob.getNavigation().moveTo(target, WALK_SPEED);
        }
    }

    /** Where the open grimoire floats while he reads from it. */
    private static Vec3 book(Mob mob) {
        return Aim.point(mob, 1, 1.9, 0);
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

    /** A row of bites toward the target, or for an enraged one now and then rings around it. */
    private static final class FangLine extends Move {
        private static final int LOCK_TICKS = 8;
        private static final double GAP = 1.25;
        private static final int RING_STEP_TICKS = 4;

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
            aim(attack);
            Fx.sound(attack.level(), mob.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6);
        }

        private static void aim(Attack attack) {
            if (attack.reachable()) {
                attack.spot = attack.target.position();
            }
            fangs(attack);
        }

        /** Works out where the bites will come and keeps the places in the attack. */
        private static void fangs(Attack attack) {
            Mob mob = attack.mob;
            attack.spots.clear();
            if (attack.hurt.contains(mob)) {
                Vec3 center = Aim.ground(mob, attack.spot);
                attack.spots.add(center);
                double radius = attack.get("ring_radius");
                for (int i = 0; i < 6; i++) {
                    attack.spots.add(
                            Aim.ground(mob, Fx.around(center, radius / 2, Math.PI * i / 3)));
                }
                for (int i = 0; i < 11; i++) {
                    attack.spots.add(
                            Aim.ground(mob, Fx.around(center, radius, Math.PI * 2 * i / 11)));
                }
                return;
            }
            Vec3 way = attack.spot.subtract(mob.position()).multiply(1, 0, 1).normalize();
            if (way.lengthSqr() < 0.5) {
                way = Vec3.directionFromRotation(0, mob.getYRot());
            }
            Vec3 at = mob.position();
            int count = (int) (attack.get("range") / GAP);
            for (int i = 0; i < count; i++) {
                Vec3 next = mob.position().add(way.scale(1.2 + i * GAP));
                at = Aim.ground(mob, new Vec3(next.x, at.y, next.z));
                attack.spots.add(at);
            }
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                if (tick % 2 == 0) {
                    aim(attack);
                }
            }
            ServerLevel level = attack.level();
            if (tick % 4 == 1) {
                for (Vec3 spot : attack.spots) {
                    Fx.ring(level, BLOOD.dust(0.9), above(spot, 0.15), 0.35, 5, tick * 0.3);
                }
            }
            Fx.gather(level, ParticleTypes.CRIMSON_SPORE, book(attack.mob), 1.2, 2);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            boolean ring = attack.hurt.contains(mob);
            List<Fang> fangs = new ArrayList<>();
            for (int i = 0; i < attack.spots.size(); i++) {
                int delay = ring ? (i == 0 ? 0 : i <= 6 ? 1 : 2) * RING_STEP_TICKS : i;
                fangs.add(new Fang(attack.spots.get(i), delay));
            }
            ServerLevel level = attack.level();
            Fx.sound(level, mob.position(), SoundEvents.EVOKER_CAST_SPELL, 2, 0.6);
            // One at a time, so that none come after he dies.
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
            // Real fangs bite anything that isn't a raider, so none open under a bystander.
            AABB jaws = new AABB(at, at).inflate(0.5, 0, 0.5).expandTowards(0, 1, 0);
            if (!level.getEntitiesOfClass(
                            LivingEntity.class,
                            jaws,
                            other ->
                                    !(other instanceof Player)
                                            && !Foes.isFoe(mob, other)
                                            && !mob.isAlliedTo(other))
                    .isEmpty()) {
                return;
            }
            Vec3 way = at.subtract(mob.position());
            float yaw = (float) Mth.atan2(way.z, way.x);
            level.addFreshEntity(new EvokerFangs(level, at.x, at.y, at.z, yaw, 0, mob));
            Fx.burst(level, BLOOD.fading(1.2), above(at, 0.3), 5, 0.2, 0);
            Fx.debris(level, at, 4, 0.2);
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
                    && Summons.of(mob).size() < values.whole("dark_congregation_max");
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
            Vec3 foot = attack.mob.position();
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
            int max = attack.whole("max");
            List<Mob> called = new ArrayList<>();
            called.addAll(
                    Summons.call(
                            mob,
                            EntityType.VINDICATOR,
                            attack.whole("vindicators"),
                            max,
                            DarkCongregation::giveKeyword));
            called.addAll(
                    Summons.call(
                            mob,
                            EntityType.VEX,
                            attack.whole("vexes"),
                            max,
                            vex -> serve(vex, mob)));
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
            Vec3 foot = attack.mob.position();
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
            Vec3 foot = mob.position();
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
                Vec3 foot = attack.mob.position();
                double reach = attack.get("radius") * tick / BURST_TICKS;
                Fx.ring(attack.level(), IRON.dust(1.3), above(foot, 1.2), reach, 28, tick);
                Fx.ring(attack.level(), BLOOD.fading(1.4), above(foot, 0.9), reach, 20, -tick);
            }
        }
    }

    /** A braided ray of blood out of the open book. */
    private static final class CrimsonVerdict extends BeamMove {
        private CrimsonVerdict() {
            super("crimson_verdict", 16);
        }

        @Override
        Vec3 origin(Mob mob) {
            return book(mob);
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.BOOK_PAGE_TURN, 3, 0.5);
            Fx.sound(
                    attack.level(),
                    attack.mob.position(),
                    SoundEvents.EVOKER_PREPARE_ATTACK,
                    2.5,
                    0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 from = origin(attack.mob);
            Fx.gather(attack.level(), ParticleTypes.CRIMSON_SPORE, from, 2, 3);
            Fx.burst(attack.level(), BLOOD.fading(0.5 + tick * 0.05), from, 3, 0.15, 0);
            if (tick % 8 == 0) {
                Fx.sound(
                        attack.level(),
                        from,
                        SoundEvents.RESPAWN_ANCHOR_CHARGE,
                        1.5,
                        0.5 + tick * 0.015);
            }
        }

        @Override
        void showAim(Attack attack, Vec3 from, Vec3 to, int tick) {
            Fx.line(attack.level(), BLOOD.dust(0.6), from, to, 0.7);
        }

        @Override
        void strike(Attack attack) {
            Fx.sound(
                    attack.level(), attack.mob.position(), SoundEvents.WARDEN_SONIC_BOOM, 1.2, 0.6);
            Fx.burst(attack.level(), BLOOD.fading(2.5), origin(attack.mob), 20, 0.4, 0);
            super.strike(attack);
        }

        @Override
        void show(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            if (tick % 2 == 0) {
                Fx.line(level, BLOOD.dust(1.6), from, to, 0.5);
            } else {
                Fx.helix(level, BLOOD.fading(1.1), from, to, 0.35, 0.7, 2, tick * 0.6);
            }
            Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, to, 2, 0.2, 0.1);
            Fx.burst(level, ParticleTypes.SMOKE, to, 3, 0.2, 0.02);
            Fx.burst(level, ParticleTypes.CRIMSON_SPORE, from.lerp(to, 0.5), 3, 1, 0);
            if (tick % 10 == 0) {
                Fx.sound(level, from, SoundEvents.FIRECHARGE_USE, 1.5, 0.5);
                Fx.sound(level, from, SoundEvents.SOUL_ESCAPE.value(), 3, 0.6);
            }
        }
    }

    /** Pages torn from the grimoire, sharp as razors, in waves. */
    private static final class GrimoirePages extends Move {
        private static final int WAVE_TICKS = 8;
        private static final int LAST_RECOVERY = 14;
        private static final int PAGES = 3;

        private GrimoirePages() {
            super("grimoire_pages", LAST_RECOVERY + WAVE_TICKS);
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
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 from = book(attack.mob);
            // Loose pages circle the book before they are thrown.
            if (tick % 2 == 0) {
                for (int i = 0; i < PAGES; i++) {
                    double angle = tick * 0.35 + Math.PI * 2 * i / PAGES;
                    Fx.dot(level, PAPER.dust(1.4), Fx.around(from, 0.8, angle));
                }
                Fx.burst(level, BLOOD.dust(0.8), from, 2, 0.3, 0);
            }
            if (tick % 5 == 0) {
                Fx.sound(level, from, SoundEvents.BOOK_PAGE_TURN, 2, 0.8 + tick * 0.02);
            }
        }

        @Override
        void strike(Attack attack) {
            volley(attack);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick % WAVE_TICKS == 0 && tick < WAVE_TICKS * waves(attack)) {
                volley(attack);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp + WAVE_TICKS * (waves(attack) - 1);
        }

        private static void volley(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = book(mob);
            if (attack.reachable()) {
                attack.aim = Aim.at(from, attack.target);
            }
            double speed = attack.get("speed");
            double spread = attack.get("spread_degrees");
            for (int i = 0; i < PAGES; i++) {
                Vec3 way = Aim.fan(attack.aim, (i - PAGES / 2) * spread).scale(speed);
                Page page = new Page(mob, from, way, attack.get("damage"));
                page.life = (int) Math.ceil(attack.get("range") * 1.25 / speed);
                page.launch();
            }
            Fx.sound(attack.level(), from, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 1.4);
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
                Vec3 side = Fx.side(velocity.normalize()).scale(0.35);
                Vec3 tilt = side.add(0, Math.sin(age * 1.1) * 0.3, 0);
                Fx.line(level, PAPER.dust(1.1), to.subtract(tilt), to.add(tilt), 0.18);
                Fx.dot(level, BLOOD.dust(1), from.lerp(to, 0.3));
                Fx.burst(level, PAPER_SCRAP, to, 2, 0.1, 0.02);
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
                Fx.burst(level, PAPER_SCRAP, position, 6, 0.1, 0.05);
            }
        }
    }

    /** A turning pentagram under the target that erupts and feeds him. */
    private static final class BloodSigil extends Move {
        // He has a second to get out from the middle once it stops.
        private static final int LOCK_TICKS = 22;
        private static final int LINGER_TICKS = 10;
        private static final double HEIGHT = 3;

        private BloodSigil() {
            super("blood_sigil", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("blood_sigil_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            Fx.sound(attack.level(), attack.spot, SoundEvents.EVOKER_PREPARE_WOLOLO, 2.5, 0.5);
            Fx.sound(attack.level(), attack.spot, SoundEvents.BELL_RESONATE, 2, 0.7);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            boolean locked = tick > attack.windUp - LOCK_TICKS;
            if (!locked && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            double radius = attack.get("radius");
            // Glows brighter once it has stopped. It turns slowly, as dust lingers and a fast
            // star would blur into a disc.
            if (tick % 6 == 1) {
                sigil(level, BLOOD.dust(locked ? 1.2 : 0.8), attack.spot, radius, tick * 0.006);
            }
            Fx.burst(level, ParticleTypes.CRIMSON_SPORE, above(attack.spot, 0.5), 3, radius / 2, 0);
            if (locked) {
                Fx.gather(level, ParticleTypes.SOUL_FIRE_FLAME, above(attack.spot, 0.3), 2, 2);
                Fx.burst(
                        level,
                        ParticleTypes.DAMAGE_INDICATOR,
                        above(attack.spot, 0.2),
                        1,
                        radius / 2,
                        0.1);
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
            Fx.column(level, BLOOD.fading(2.5), spot, 6, radius, 110, 0);
            Fx.column(level, ParticleTypes.DAMAGE_INDICATOR, spot, 3, radius, 30, 0.2);
            Fx.column(level, ParticleTypes.LARGE_SMOKE, spot, 4, radius, 30, 0.05);
            Fx.burst(level, ParticleTypes.SOUL, above(spot, 1.5), 16, radius / 2, 0.08);
            Fx.shockwave(level, ParticleTypes.CRIMSON_SPORE, above(spot, 0.3), 24, 0.4);
            Fx.debris(level, spot, 40, radius / 2);
            Fx.sound(level, spot, SoundEvents.GENERIC_EXPLODE.value(), 1.5, 0.5);
            Fx.sound(level, spot, SoundEvents.WITHER_SHOOT, 1.5, 0.5);
            for (LivingEntity victim : Foes.within(mob, spot, radius, HEIGHT)) {
                if (Foes.hurt(mob, victim, attack.get("damage"), true)
                        && victim instanceof Player) {
                    drain(attack, victim);
                }
            }
        }

        /** Life flows from the victim back to him. */
        private static void drain(Attack attack, LivingEntity victim) {
            Mob mob = attack.mob;
            mob.heal((float) attack.get("heal"));
            Vec3 from = victim.getBoundingBox().getCenter();
            Vec3 to = mob.getBoundingBox().getCenter();
            Fx.crackle(attack.level(), BLOOD.dust(1.2), from, to, 0.5, 0.5);
            Fx.burst(attack.level(), ParticleTypes.HEART, above(to, 1.5), 3, 0.4, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= LINGER_TICKS && tick % 2 == 0) {
                double radius = attack.get("radius");
                Fx.column(
                        attack.level(),
                        BLOOD.fading(2),
                        above(attack.spot, tick * 0.3),
                        3,
                        radius,
                        30,
                        0);
                sigil(attack.level(), BLOOD.shade(1), attack.spot, radius, 0);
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
            Vec3 foot = attack.mob.position();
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
            Vec3 foot = attack.mob.position();
            Fx.column(attack.level(), ParticleTypes.SOUL, foot, 4, 2, 40, 0.08);
            Fx.column(attack.level(), ParticleTypes.DAMAGE_INDICATOR, foot, 3, 2, 20, 0.2);
            Fx.sound(attack.level(), foot, SoundEvents.BELL_BLOCK, 3, 0.5);
            Fx.sound(attack.level(), foot, SoundEvents.WARDEN_ROAR, 1.5, 1.3);
        }
    }
}
