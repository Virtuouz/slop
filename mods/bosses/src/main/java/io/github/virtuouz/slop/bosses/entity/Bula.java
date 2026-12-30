package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.bula.BulaNumbers;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.Locale;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Bula hovers over the land and drifts across it, day and night. He passes through trees and hills
 * rather than walking around them. Weak, he comes down to the ground.
 *
 * <p>For his fight: {@link #peel} takes him from the worn state he wanders in to the second one, in
 * which he flakes off our world, and any value between. {@link #wake} gives one of his instruments
 * its color and light back, and {@link #sleep} takes them again. His model's scripts say which
 * boxes belong to what.
 */
public class Bula extends BossBehavior {
    /** What he fights with. The names in small letters are those in {@code wear/bula_worn.json}. */
    public enum Instrument {
        EYE,
        STAFF,
        MOON,
        SUN,
        HORSES,
        SKULLS,
        FLOWERS,
        STARS,
        HANDS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        private int bit() {
            return 1 << ordinal();
        }

        /** The one of that name, or null. */
        @Nullable
        public static Instrument of(String id) {
            for (Instrument instrument : values()) {
                if (instrument.id().equals(id)) {
                    return instrument;
                }
            }
            return null;
        }
    }

    /** How long an instrument takes to wake, and to fall asleep again. */
    public static final int WAKE_TICKS = 26;

    public static final int SLEEP_TICKS = 44;

    /** How long he cries out at a new phase. */
    private static final int CRY_TICKS = 30;

    /** How long the whole change to his second state takes, with the animation {@code peel}. */
    public static final int PEEL_TICKS = 180;

    /** How long his surface takes to close again when he gives up a fight. */
    public static final int HEAL_TICKS = 100;

    // In that animation his surface breaks from here to there.
    private static final int PEEL_FROM = 44;
    private static final int PEEL_TO = 146;

    // When his body comes apart in his death and together in his arrival, in ticks.
    private static final float SCATTER_FROM = 26;
    private static final float SCATTER_TO = 66;
    private static final float GATHER_FROM = 8;
    private static final float GATHER_TO = 62;

    /** How high the lowest of his cloud hovers. */
    private static final double HOVER = 6;

    /** Between two attacks he sinks this fast to where a sword reaches his cloud and his feet. */
    private static final double SETTLE = 0.25;

    /** In blocks a tick. */
    private static final double DRIFT = 0.07;

    private static final double CLOSE_IN = 0.12;
    private static final double LIFT = 0.15;

    /** On his way to his knees he sinks faster, and so much of him goes into the ground. */
    private static final double SINK = 0.4;

    private static final double SUNK = 0.5;

    /** He keeps this far from the one he is after. */
    private static final double APART = 9;

    private static final float TURN = 3;

    // From his middle to his surface, to the front and to the side.
    private static final double DEEP = 5;
    private static final double WIDE = 6;

    /** Nobody sees him leave. */
    private static final double OUT_OF_SIGHT = 160;

    // While he looks hard: the model's bone that the game turns to his target, and from there how
    // far ahead the eye is.
    private static final Vec3 LOOK = new Vec3(0, 14.6, 1.9);
    private static final double EYE_AHEAD = 3.5;

    /** Where he drifts to while nobody is there, and for how much longer. */
    private Vec3 goal;

    private int goalTicks;

    // The change that is going on: until when it waits, and where to and how long it still goes.
    private float peelTo;
    private int peelWait;
    private int peelLeft;

    // Ticks until he falls weak, after his cry at a new phase.
    private int fallsIn;

    // Game time after which he wanders off, if nobody fights him; 0 for never.
    private long leavesAt;

    // Not saved: the attack that needs it is gone after a restart.
    private boolean kneels;

    // Not saved either: the last time he used his hands, he swept.
    private boolean swept;

    /**
     * Changes how far he is in his second state.
     *
     * @param to 0 for as he wanders, 1 for all of him flaking off, or anything between
     * @param ticks how long that takes, or 0 for at once
     */
    public void peel(Boss boss, float to, int ticks) {
        peelTo = Math.clamp(to, 0, 1);
        peelWait = 0;
        peelLeft = ticks;
        if (ticks <= 0) {
            boss.setWear(peelTo);
        }
    }

    /** The whole change as a scene of its own, of {@link #PEEL_TICKS}. */
    public void peel(Boss boss) {
        boss.play("peel", PEEL_TICKS);
        peel(boss, 1, PEEL_TO - PEEL_FROM);
        peelWait = PEEL_FROM;
    }

    /** One who came by himself doesn't stay for ever. */
    public void leaveAt(long time) {
        leavesAt = time;
    }

    /** Takes him down to the ground for an attack with his hands, or lets him rise again. */
    public void kneel(boolean down) {
        kneels = down;
    }

    /** Whether his last attack with his hands was a sweep, which leaves no hand on the ground. */
    public boolean swept() {
        return swept;
    }

    public void swept(boolean sweep) {
        swept = sweep;
    }

    /** Up there his crust is hard: what comes from afar is worth all of it only when he is down. */
    @Override
    public float damageTaken(Boss boss, DamageSource source, float amount) {
        if (!fromAfar(source)) {
            return amount;
        }
        boolean glances = !kneels && !boss.isWeak();
        if (boss.level() instanceof ServerLevel level) {
            showShot(level, boss, source, glances);
        }
        return glances ? (float) (amount * BulaNumbers.of(boss).shotWorth()) : amount;
    }

    /** As all their blows count, two do twice as much as one. */
    @Override
    public GroupRules rules(Boss boss, GroupRules usual) {
        double more = BulaNumbers.of(boss).healthPercentPerExtraPlayer();
        return new GroupRules(
                more, more, usual.maxExtraPlayers(), usual.calmSeconds(), usual.healPercent());
    }

    /** Arrows, tridents, potions, blasts and spells: all but a blow by hand. */
    private static boolean fromAfar(DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.getEntity() != null
                        && (!source.isDirect() || source.is(DamageTypeTags.WITCH_RESISTANT_TO));
    }

    /** So that nobody has to guess: it glances off with a dull sound, or it bites. */
    private static void showShot(
            ServerLevel level, Boss boss, DamageSource source, boolean glances) {
        Entity shot = source.getDirectEntity();
        boolean flew = shot != null && shot != source.getEntity();
        Entity from = source.getEntity();
        Vec3 hit = flew ? shot.position() : boss.getBoundingBox().getCenter();
        Vec3 back = Vec3.ZERO;
        if (flew) {
            back = shot.getDeltaMovement().scale(-1);
        } else if (from != null) {
            back = from.getEyePosition().subtract(hit);
        }
        Vec3 at = surface(boss, hit, back.normalize());
        SoundSource hostile = SoundSource.HOSTILE;
        if (!glances) {
            spray(level, ParticleTypes.CRIT, at, 16, 0.4, 0.5);
            level.playSound(
                    null, at.x, at.y, at.z, SoundEvents.TURTLE_EGG_CRACK, hostile, 2.5F, 0.6F);
            return;
        }
        var crust =
                new BlockParticleOption(
                        ParticleTypes.BLOCK, Blocks.OXIDIZED_COPPER.defaultBlockState());
        spray(level, crust, at, 30, 0.5, 0.2);
        spray(level, ParticleTypes.ELECTRIC_SPARK, at, 14, 0.3, 1.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, hostile, 2, 0.55F);
        if (shot instanceof AbstractArrow arrow) {
            // What is left of it flies off to where it came from.
            Vec3 off = arrow.position().subtract(boss.getBoundingBox().getCenter()).normalize();
            var bit = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.ARROW));
            for (int i = 0; i < 3; i++) {
                double side = 0.15 * (i - 1);
                level.sendParticles(
                        bit, at.x, at.y, at.z, 0, off.x + side, off.y + 0.5, off.z - side, 0.35);
            }
        }
    }

    /** His hitboxes are deep inside him: from there back to where one sees him. */
    private static Vec3 surface(Boss boss, Vec3 hit, Vec3 back) {
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
        double scale = boss.getScale();
        Vec3 at = hit;
        for (int i = 0; i < 20; i++) {
            Vec3 off = at.subtract(boss.position());
            double along = Math.abs(off.x * ahead.x + off.z * ahead.z);
            double across = Math.abs(off.x * ahead.z - off.z * ahead.x);
            if (along > DEEP * scale || across > WIDE * scale) {
                break;
            }
            at = at.add(back.scale(0.5));
        }
        return at;
    }

    /** Also for those who shoot from farther off than the game shows such things. */
    private static void spray(
            ServerLevel level, ParticleOptions what, Vec3 at, int count, double wide, double fast) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(
                    player, what, true, at.x, at.y, at.z, count, wide, wide, wide, fast);
        }
    }

    @Override
    public boolean bows(Boss boss) {
        return kneels || super.bows(boss);
    }

    public static void wake(Boss boss, Instrument instrument) {
        boss.setAwake(boss.awake() | instrument.bit());
    }

    public static void sleep(Boss boss, Instrument instrument) {
        boss.setAwake(boss.awake() & ~instrument.bit());
    }

    public static void sleepAll(Boss boss) {
        boss.setAwake(0);
    }

    public static boolean isAwake(Boss boss, Instrument instrument) {
        return (boss.awake() & instrument.bit()) != 0;
    }

    /** Where his eye is, as his head is turned. The same for the server and in players' games. */
    public static Vec3 eye(Boss boss, float partialTick) {
        float yaw = Mth.rotLerp(partialTick, boss.yHeadRotO, boss.yHeadRot);
        float body = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        float pitch = boss.getViewXRot(partialTick);
        Vec3 from =
                Vec3.directionFromRotation(0, body)
                        .scale(LOOK.z)
                        .add(0, LOOK.y, 0)
                        .add(Vec3.directionFromRotation(pitch, yaw).scale(EYE_AHEAD));
        return boss.getPosition(partialTick).add(from.scale(boss.getScale()));
    }

    @Override
    public boolean hasFightFile() {
        return true;
    }

    @Override
    public void tidy(Boss boss) {
        super.tidy(boss);
        sleepAll(boss);
    }

    @Override
    public float scattered(Boss boss, float partialTick) {
        if (boss.isDying()) {
            return share(boss.deathTime + partialTick, SCATTER_FROM, SCATTER_TO);
        }
        return boss.isArriving()
                ? 1 - share(boss.tickCount + partialTick, GATHER_FROM, GATHER_TO)
                : 0;
    }

    private static float share(float at, float from, float to) {
        return Math.clamp((at - from) / (to - from), 0, 1);
    }

    /** Each new phase brings him down: a chance for swords. */
    @Override
    public void phaseChanged(Boss boss, int phase) {
        fallsIn = CRY_TICKS;
    }

    @Override
    public void reset(Boss boss) {
        fallsIn = 0;
        swept = false;
        peel(boss, 0, HEAL_TICKS);
        sleepAll(boss);
    }

    @Override
    public boolean hovers() {
        return true;
    }

    @Override
    public void tick(Boss boss) {
        boss.setNoGravity(true);
        boss.noPhysics = true;
        boss.resetFallDistance();
        // The cross and its strings are only there while he possesses someone.
        boss.hideBone("extra_cross", !boss.animation().equals("possess"));
        if (peelWait > 0) {
            peelWait--;
        } else if (peelLeft > 0) {
            boss.setWear(boss.wear() + (peelTo - boss.wear()) / peelLeft--);
        }
        if (boss.isArriving()) {
            // He comes into being where he hovers.
            double height = ground(boss, boss.position()) + HOVER;
            if (boss.getY() < height) {
                boss.setPos(boss.getX(), height, boss.getZ());
            }
            boss.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (boss.getTarget() == null && boss.attacks().isBusy()) {
            // An operator tries an attack: he looks at whom it is for.
            boss.attacks().prey(Fight.Pick.ALL).stream()
                    .findFirst()
                    .ifPresent(one -> boss.getLookControl().setLookAt(one, 10, 40));
        }
        if (leavesAt > 0
                && boss.level().getGameTime() >= leavesAt
                && !boss.fight().engaged()
                && boss.level().getNearestPlayer(boss, OUT_OF_SIGHT) == null) {
            boss.discard();
            return;
        }
        if (fallsIn > 0 && --fallsIn == 0) {
            boss.expose();
        }
        if (boss.isNoAi()) {
            return;
        }
        if (boss.isWeak()) {
            double down = ground(boss, boss.position()) - boss.getY();
            boss.setDeltaMovement(0, Mth.clamp(down, -LIFT, LIFT), 0);
            return;
        }
        if (kneels) {
            double down = ground(boss, boss.position()) - SUNK - boss.getY();
            boss.setDeltaMovement(0, Mth.clamp(down * 0.12, -SINK, SINK), 0);
            if (boss.getTarget() != null && boss.attacks().turns()) {
                face(boss, boss.getTarget().position().subtract(boss.position()));
            }
            return;
        }
        Vec3 way = Vec3.ZERO;
        Attacks attacks = boss.attacks();
        LivingEntity target = boss.getTarget();
        if (target != null) {
            Vec3 across = target.position().subtract(boss.position()).multiply(1, 0, 1);
            if (boss.terrain().steering() && !attacks.still()) {
                way = boss.terrain().flight(boss, CLOSE_IN);
            } else if (across.length() > APART && !attacks.still()) {
                way = across.normalize().scale(CLOSE_IN);
            }
            if (attacks.turns()) {
                face(boss, across);
            }
        } else if (attacks.still()) {
            // Someone who only watches, as an operator who tries an attack.
            if (attacks.turns()) {
                attacks.prey(Fight.Pick.ALL).stream()
                        .findFirst()
                        .map(one -> one.position().subtract(boss.position()).multiply(1, 0, 1))
                        .ifPresent(across -> face(boss, across));
            }
        } else {
            if (--goalTicks <= 0 || goal == null) {
                wander(boss);
            }
            Vec3 across = goal.subtract(boss.position()).multiply(1, 0, 1);
            if (across.length() > 1) {
                way = across.normalize().scale(DRIFT);
                face(boss, across);
            }
        }
        // The hills ahead count too, so that he is up before he is over them.
        Vec3 ahead = boss.position().add(way.normalize().scale(6));
        boolean rests = target != null && !attacks.isBusy();
        double height =
                Math.max(ground(boss, boss.position()), ground(boss, ahead))
                        + (rests ? BulaNumbers.of(boss).restHeight() : HOVER);
        double most = rests ? SETTLE : LIFT;
        double climb = Mth.clamp((height - boss.getY()) * (rests ? 0.15 : 0.05), -most, LIFT);
        // The height map includes the ceiling. Don't lift him through it in a barricaded room.
        if (target != null && boss.terrain().wall.tracked()) {
            var body = boss.getBoundingBox();
            if (!boss.level().noBlockCollision(boss, body.move(way))) way = Vec3.ZERO;
            if (!boss.level().noBlockCollision(boss, body.move(0, climb, 0))) climb = 0;
        }
        boss.setDeltaMovement(way.x, climb, way.z);
    }

    @Override
    public void lifeEnded(Boss boss) {
        boss.setDeltaMovement(Vec3.ZERO);
        sleepAll(boss);
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putFloat("peel_to", peelTo);
        tag.putInt("peel_wait", peelWait);
        tag.putInt("peel_left", peelLeft);
        tag.putInt("falls_in", fallsIn);
        tag.putLong("leaves_at", leavesAt);
    }

    @Override
    public void load(CompoundTag tag) {
        peelTo = tag.getFloat("peel_to");
        peelWait = tag.getInt("peel_wait");
        peelLeft = tag.getInt("peel_left");
        fallsIn = tag.getInt("falls_in");
        leavesAt = tag.getLong("leaves_at");
    }

    private void wander(Boss boss) {
        var random = boss.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        double far = 12 + random.nextDouble() * 24;
        goal = boss.position().add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
        // Some of the time he only hangs there.
        goalTicks = 200 + random.nextInt(400);
    }

    private static void face(Boss boss, Vec3 way) {
        float wanted = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float yaw = Mth.approachDegrees(boss.yBodyRot, wanted, TURN);
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
    }

    /** The top of the land there, without leaves; where he is now if it isn't loaded. */
    private static double ground(Boss boss, Vec3 at) {
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        if (!boss.level().hasChunk(x >> 4, z >> 4)) {
            return boss.getY() - HOVER;
        }
        return boss.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }
}
