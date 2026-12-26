package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamPath;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Celophane's fight, which so far is Doom (#178). From her last phase on she raises both hands and
 * holds a black hole open that pulls players to their death, until each hand has been shot down.
 */
public class DoomFight extends BossBehavior {
    /** What Doom is doing. */
    public enum State {
        IDLE,
        /** The star has gone out and the hole has not opened yet. */
        WARNING,
        CASTING
    }

    private static final ResourceLocation FIELD = SlopBosses.id("doom");
    private static final ResourceLocation BEAM = SlopBosses.id("doom");

    // How long the model's clips take. CelophaneTimesTest compares them.
    static final int RAISE_TICKS = 60;
    static final int HIT_TICKS = 26;
    static final int DOWN_TICKS = 44;
    static final int BROKEN_TICKS = 50;
    static final int BEAM_END_TICKS = 56;

    /** Her cry at the change of phase goes first. */
    private static final int AFTER_PHASE = CelophaneFight.PHASE_TICKS;

    private static final int RETRY = 100;

    private static final int LEAVE_TICKS = 80;

    /** A beam keeps this far from whoever is in the grasp, beyond its own radius. */
    private static final double SPARED = 1;

    private record Shot(UUID owner, long fired, int side) {}

    private State state = State.IDLE;
    private final int[] hits = new int[2];
    private final boolean[] down = new boolean[2];
    private final Set<Shot> shots = new HashSet<>();
    // Ticks until she is gone behind the sky, or 0 if she isn't leaving.
    private int leaving;
    private int wait;
    private int warning;
    private int beamWait;
    private float yaw;
    @Nullable private DoomSpot spot;
    @Nullable private BlackHole hole;
    @Nullable private ForceField field;
    @Nullable private BeamHandle beam;
    @Nullable private BeamPhase beamShown;
    @Nullable private Vec3 beamAt;
    @Nullable private DoomSettings testSettings;
    private boolean handsFree = true;
    private boolean waitsForHands;

    public static void register() {
        DoomDeath.register();
        CelophaneCommand.register();
    }

    public DoomSettings settings() {
        return testSettings != null ? testSettings : BossConfig.get().doom();
    }

    /** Other numbers than the config's, for this one boss. For tests. */
    public void setSettings(@Nullable DoomSettings settings) {
        testSettings = settings;
    }

    public State state() {
        return state;
    }

    /** She is at it, so her hands are busy: nothing else of hers should use them. */
    public boolean casting() {
        return state != State.IDLE;
    }

    /** Whether her hands are down, so that it can begin by itself. */
    void handsFree(boolean free) {
        handsFree = free;
    }

    /** It would begin now if her hands were free. */
    boolean waitsForHands() {
        return waitsForHands && !casting();
    }

    /** The ranged hits one hand has taken in this Doom. */
    public int hits(int side) {
        return hits[side];
    }

    public boolean isDown(int side) {
        return down[side];
    }

    @Nullable
    public ForceField field() {
        return field;
    }

    @Nullable
    public BlackHole hole() {
        return hole;
    }

    @Nullable
    public BeamHandle beam() {
        return beam;
    }

    // Starting

    /**
     * Starts Doom now.
     *
     * @return false if she can't, or there is no ground for it to hang over
     */
    public boolean start(Boss boss) {
        if (state != State.IDLE || !ready(boss)) {
            return false;
        }
        spot = DoomSpot.find(boss, settings());
        if (spot == null) {
            return false;
        }
        hits[0] = hits[1] = 0;
        down[0] = down[1] = false;
        restoreHands(boss);
        warn(boss);
        boss.play("doom_start", RAISE_TICKS);
        return true;
    }

    private static boolean ready(Boss boss) {
        return !boss.level().isClientSide
                && boss.isAlive()
                && !boss.isArriving()
                && !boss.isWeak()
                && !boss.isGone();
    }

    private void warn(Boss boss) {
        state = State.WARNING;
        warning = Math.max(1, (int) Math.round(settings().warningSeconds() * 20));
        yaw = boss.getYRot();
        shots.clear();
        boss.hideBone(DoomHands.STAR, true);
        boss.loop(clip());
        DoomHands.place(boss, down);
        sound(boss, boss.position(), SoundEvents.BEACON_DEACTIVATE, 0.5F);
    }

    private void open(Boss boss) {
        ServerLevel level = (ServerLevel) boss.level();
        state = State.CASTING;
        beamWait = beamTicks();
        keepOpen(boss);
        if (spot != null) {
            sound(boss, spot.ground(), SoundEvents.END_PORTAL_SPAWN, 0.6F);
        }
    }

    /** The hole and its pull, made anew if something took them away. */
    private void keepOpen(Boss boss) {
        if (spot == null) {
            return;
        }
        ServerLevel level = (ServerLevel) boss.level();
        if (hole == null || hole.isRemoved() || hole.isCollapsing()) {
            hole = BlackHoles.open(level, spot.at(), look(boss), 0);
        }
        if (field == null || !field.isActive()) {
            field =
                    FieldTypes.get(FIELD)
                            .map(type -> ForceFields.start(level, spot.at(), type, boss, 72000))
                            .orElse(null);
            weaken();
        }
    }

    /** Its disk turned for who looks up at it from where they stand, between her and it. */
    private HoleLook look(Boss boss) {
        if (spot == null) {
            return HoleLook.DOOM;
        }
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        Vec3 toward = new Vec3(home.x - spot.ground().x, 0, home.z - spot.ground().z);
        Vec3 viewer = spot.ground().add(toward.normalize().scale(24)).add(0, 2, 0);
        HoleLook look = HoleLook.DOOM.aimedAt(viewer.subtract(spot.at()), 8, 12);
        return down[0] || down[1] ? look.withUneven(1) : look;
    }

    private void weaken() {
        if (field != null) {
            field.setStrength(down[0] || down[1] ? settings().oneHandStrength() : 1);
        }
    }

    // Each tick

    @Override
    public void tick(Boss boss) {
        if (leaving > 0) {
            leave(boss);
            return;
        }
        switch (state) {
            case IDLE -> idle(boss);
            case WARNING -> {
                if (warning < 0) {
                    // Back after a restart.
                    float kept = yaw;
                    warn(boss);
                    yaw = kept;
                }
                face(boss, spot == null ? null : spot.ground());
                gather(boss);
                if (--warning <= 0) {
                    open(boss);
                }
            }
            case CASTING -> {
                keepOpen(boss);
                dust(boss);
                beam(boss);
                face(boss, beamAt != null ? beamAt : spot == null ? null : spot.ground());
            }
        }
    }

    /** She rises, slowly at first, and is gone. */
    private void leave(Boss boss) {
        double share = 1 - leaving / (double) LEAVE_TICKS;
        boss.setPos(boss.getX(), boss.getY() + 2.5 * share * share, boss.getZ());
        ServerLevel level = (ServerLevel) boss.level();
        for (ServerPlayer player : level.players()) {
            level.sendParticles(
                    player,
                    ParticleTypes.END_ROD,
                    true,
                    boss.getX(),
                    boss.getY() + 18,
                    boss.getZ(),
                    12,
                    3,
                    9,
                    3,
                    0.02);
        }
        if (--leaving == 0) {
            sound(boss, boss.position(), SoundEvents.GLASS_BREAK, 0.5F);
            boss.discard();
        }
    }

    private void idle(Boss boss) {
        waitsForHands = false;
        List<Double> phases = boss.phaseHealth();
        if (phases.isEmpty()
                || boss.phase() < phases.size()
                || !boss.fight().engaged()
                || !ready(boss)) {
            return;
        }
        if (wait > 0) {
            wait--;
        } else if (!handsFree) {
            waitsForHands = true;
        } else if (boss.fight().present(boss, boss.settings().calmRange()).isEmpty()
                || !start(boss)) {
            wait = RETRY;
        }
    }

    /** She turns slowly to where she casts, and so do her hands. */
    private void face(Boss boss, @Nullable Vec3 to) {
        if (to != null) {
            Vec3 way = to.subtract(boss.position());
            if (way.horizontalDistanceSqr() > 1) {
                float goal = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
                yaw = Mth.approachDegrees(yaw, goal, boss.kind().turnDegrees());
            }
        }
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.setXRot(0);
    }

    /** Light bends toward the point where the hole will be. */
    private void gather(Boss boss) {
        if (spot == null) {
            return;
        }
        ServerLevel level = (ServerLevel) boss.level();
        Vec3 at = spot.at();
        for (int i = 0; i < 6; i++) {
            Vec3 from =
                    new Vec3(
                                    boss.getRandom().nextGaussian(),
                                    boss.getRandom().nextGaussian(),
                                    boss.getRandom().nextGaussian())
                            .normalize()
                            .scale(9);
            for (ServerPlayer player : level.players()) {
                level.sendParticles(
                        player,
                        ParticleTypes.END_ROD,
                        true,
                        at.x + from.x,
                        at.y + from.y,
                        at.z + from.z,
                        0,
                        -from.x,
                        -from.y,
                        -from.z,
                        0.07);
            }
        }
        if (warning % 10 == 0) {
            sound(boss, spot.ground(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F);
        }
    }

    /**
     * What shows the pull's zones: thin streaks round every player that run the way it carries, the
     * faster the stronger, and a ring rising from the ground where the grasp begins. The center is
     * the hole itself.
     */
    private void dust(Boss boss) {
        if (field == null || spot == null || boss.tickCount % 2 != 0) {
            return;
        }
        ServerLevel level = (ServerLevel) boss.level();
        FieldMotion.Placed placed = new FieldMotion.Placed(field.type(), field.center());
        double grasp =
                field.type().zones().stream()
                        .filter(zone -> zone.holds() && zone.kills().isEmpty())
                        .mapToDouble(FieldType.Zone::radius)
                        .max()
                        .orElse(0);
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < 4; i++) {
                // Not right before their eyes.
                double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                double out = 4 + boss.getRandom().nextDouble() * 9;
                Vec3 from =
                        player.position()
                                .add(
                                        Math.cos(angle) * out,
                                        0.2 + boss.getRandom().nextDouble(),
                                        Math.sin(angle) * out);
                Vec3 drift =
                        FieldMotion.pull(level, new AABB(from, from), placed, null)
                                .drift()
                                .scale(field.strength());
                if (drift.lengthSqr() > 1.0E-4) {
                    streak(level, player, from, drift.scale(0.6));
                }
            }
            if (grasp > 0 && boss.tickCount % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                    Vec3 at =
                            spot.ground()
                                    .add(Math.cos(angle) * grasp, 0.2, Math.sin(angle) * grasp);
                    streak(level, player, at, new Vec3(0, 0.05, 0));
                }
            }
        }
    }

    private static void streak(ServerLevel level, ServerPlayer to, Vec3 from, Vec3 speed) {
        level.sendParticles(
                to,
                ParticleTypes.REVERSE_PORTAL,
                false,
                from.x,
                from.y,
                from.z,
                0,
                speed.x,
                speed.y,
                speed.z,
                1);
    }

    // Her hands

    @Override
    public void projectileHit(Boss boss, String part, Projectile projectile) {
        if (state != State.CASTING
                || !(projectile.getOwner() instanceof ServerPlayer player)
                || player.isSpectator()
                || projectile instanceof FishingHook) {
            return;
        }
        for (int side = DoomHands.LEFT; side <= DoomHands.RIGHT; side++) {
            // Several arrows of one shot left their bow in the same tick.
            if (part.equals(DoomHands.part(side))
                    && !down[side]
                    && shots.add(
                            new Shot(
                                    player.getUUID(),
                                    boss.level().getGameTime() - projectile.tickCount,
                                    side))) {
                strike(boss, side);
            }
        }
    }

    /** One hit on a raised hand, as from a shot. */
    public void strike(Boss boss, int side) {
        if (state != State.CASTING || down[side]) {
            return;
        }
        int needed = settings().hitsPerHand();
        hits[side]++;
        DoomHands.show(boss, side, DoomHands.stage(hits[side], needed));
        BossPart hand = boss.part(DoomHands.part(side));
        Vec3 at = hand == null ? boss.position() : hand.position().add(0, 3, 0);
        sound(boss, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.5F + 0.15F * hits[side]);
        if (hits[side] >= needed) {
            fall(boss, side, at);
        } else if (beam == null) {
            boolean last = down[1 - side];
            boss.play((last ? "doom_last_hit_" : "doom_hit_") + DoomHands.SIDES[side], HIT_TICKS);
        }
    }

    private void fall(Boss boss, int side, Vec3 at) {
        down[side] = true;
        sound(boss, at, SoundEvents.GLASS_BREAK, 0.5F);
        sound(boss, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.6F);
        if (down[1 - side]) {
            broken(boss, side);
            return;
        }
        // Her face stays open for a beam that isn't over.
        String open = beam == null ? "" : "_beam";
        boss.play("doom_down_" + DoomHands.SIDES[side] + open, DOWN_TICKS);
        boss.loop(clip() + (beam == null ? "" : "_beam_wait"));
        DoomHands.place(boss, down);
        weaken();
        if (hole != null) {
            hole.setLook(look(boss));
        }
    }

    /** Both are down: the hole collapses and she falls into her weak state. */
    private void broken(Boss boss, int last) {
        stop(boss);
        boss.play("doom_broken_" + DoomHands.SIDES[last], BROKEN_TICKS);
        boss.loop("bowed");
        boss.expose();
    }

    /** The name of the loop that fits her hands. */
    private String clip() {
        if (down[DoomHands.LEFT]) {
            return "doom_limp_left";
        }
        return down[DoomHands.RIGHT] ? "doom_limp_right" : "doom";
    }

    // Her face beam

    private int beamTicks() {
        return (int) Math.round(settings().beamSeconds() * 20);
    }

    private void beam(Boss boss) {
        int every = beamTicks();
        if (every > 0 && --beamWait <= 0) {
            if (beam == null && fire(boss)) {
                beamWait = every;
            } else {
                beamWait = 20;
            }
        }
        if (beam == null) {
            return;
        }
        BeamPhase phase = beam.phase();
        if (beam.over() || phase == BeamPhase.FADE || phase == BeamPhase.FIRE) {
            // The fire it leaves goes on without her.
            beam = null;
            beamAt = null;
            boss.loop(clip());
            boss.play(clip() + "_beam_end", BEAM_END_TICKS);
        } else if (phase == BeamPhase.COLUMN) {
            // A hand that falls does so before her body trembles with the light.
            if (!boss.animation().startsWith("doom_down_")) {
                if (beamShown != phase) {
                    boss.play(clip() + "_beam_fire", 1);
                }
                boss.loop(clip() + "_beam_fire");
            }
            beamShown = phase;
        }
    }

    /**
     * Fires her face beam, never at someone in the grasp or close by them.
     *
     * @return false if there is no one to aim at
     */
    public boolean fire(Boss boss) {
        if (state != State.CASTING || beam != null) {
            return false;
        }
        List<ServerPlayer> fighters =
                boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
        BossPart head = boss.part("head");
        Vec3 from = head == null ? boss.getEyePosition() : head.position().add(0, 2, 0);
        double keep = GreatBeams.definition(BEAM).map(d -> d.radius()).orElse(6.0) + SPARED;
        List<ServerPlayer> held =
                fighters.stream().filter(p -> field != null && field.holds(p)).toList();
        List<ServerPlayer> open = new ArrayList<>();
        for (ServerPlayer player : fighters) {
            if (!held.contains(player)
                    && held.stream()
                            .noneMatch(other ->
                                    distance(other.position(), from, player.position()) < keep)) {
                open.add(player);
            }
        }
        if (open.isEmpty()) {
            return false;
        }
        Vec3 at = open.get(boss.getRandom().nextInt(open.size())).position();
        Optional<BeamHandle> fired =
                GreatBeams.fire(
                        (ServerLevel) boss.level(),
                        BEAM,
                        BeamSource.of(boss, "head", Vec3.ZERO),
                        BeamPath.at(at),
                        boss);
        if (fired.isEmpty()) {
            return false;
        }
        beam = fired.get();
        beamAt = at;
        beamShown = BeamPhase.CHARGE;
        boss.play(clip() + "_beam_charge", chargeTicks(beam));
        return true;
    }

    private static int chargeTicks(BeamHandle handle) {
        var timing = handle.definition().timing();
        return (int) Math.round((timing.charge() + timing.silence() + timing.line()) * 20);
    }

    /** From a point to a beam that leaves {@code start} through {@code through} and goes on. */
    private static double distance(Vec3 point, Vec3 start, Vec3 through) {
        Vec3 way = through.subtract(start).normalize();
        double along = Math.max(0, point.subtract(start).dot(way));
        return point.distanceTo(start.add(way.scale(along)));
    }

    // Ending

    /** Takes the hole, its pull and the beam away. Her hands are left as they are. */
    private void clear() {
        if (field != null) {
            field.end();
            field = null;
        }
        if (hole != null) {
            hole.collapse();
            hole = null;
        }
        if (beam != null) {
            beam.cancel();
            beam = null;
        }
        beamAt = null;
    }

    /** Ends Doom. */
    private void stop(Boss boss) {
        clear();
        state = State.IDLE;
        shots.clear();
        wait = (int) Math.round(settings().pauseSeconds() * 20);
        DoomHands.release(boss);
    }

    private void restoreHands(Boss boss) {
        DoomHands.show(boss, DoomHands.LEFT, 0);
        DoomHands.show(boss, DoomHands.RIGHT, 0);
        boss.hideBone(DoomHands.STAR, false);
    }

    /** Ends Doom at once with her hands whole again, as if it had not been. */
    public void cancel(Boss boss) {
        if (state != State.IDLE) {
            stop(boss);
            boss.loop("");
            restoreHands(boss);
        }
    }

    @Override
    public void phaseChanged(Boss boss, int phase) {
        if (state == State.IDLE && phase >= boss.phaseHealth().size()) {
            wait = AFTER_PHASE;
        }
    }

    @Override
    public void staggered(Boss boss) {
        // While she casts, only her hands bring her down.
        if (state == State.IDLE) {
            super.staggered(boss);
        }
    }

    @Override
    public void weakEnded(Boss boss) {
        if (state == State.IDLE) {
            if (boss.loop().equals("bowed")) {
                boss.loop("");
            }
            restoreHands(boss);
        }
    }

    @Override
    public void died(Boss boss) {
        cancel(boss);
        SkyShard.died(boss);
    }

    @Override
    public void reset(Boss boss) {
        clear();
        state = State.IDLE;
        shots.clear();
        wait = 0;
        // The fight is lost. The shard brings her back; one that an operator summoned stays.
        if (leaving == 0 && SkyShard.isVisitor(boss)) {
            leaving = LEAVE_TICKS;
            boss.awaitArrival();
            sound(boss, boss.position(), SoundEvents.BEACON_DEACTIVATE, 0.5F);
        }
    }

    @Override
    public void removed(Boss boss) {
        if (hole != null) {
            hole.discard();
            hole = null;
        }
        clear();
    }

    // Saving

    @Override
    public void save(CompoundTag tag) {
        CompoundTag own = new CompoundTag();
        own.putBoolean("casting", state != State.IDLE);
        own.putInt("wait", wait);
        own.putInt("leaving", leaving);
        own.putInt("hits_left", hits[DoomHands.LEFT]);
        own.putInt("hits_right", hits[DoomHands.RIGHT]);
        own.putBoolean("down_left", down[DoomHands.LEFT]);
        own.putBoolean("down_right", down[DoomHands.RIGHT]);
        if (spot != null) {
            own.putDouble("x", spot.ground().x);
            own.putDouble("y", spot.ground().y);
            own.putDouble("z", spot.ground().z);
            own.putDouble("height", spot.at().y - spot.ground().y);
        }
        own.putFloat("yaw", yaw);
        tag.put("doom", own);
    }

    @Override
    public void load(CompoundTag tag) {
        CompoundTag own = tag.getCompound("doom");
        wait = own.getInt("wait");
        leaving = own.getInt("leaving");
        hits[DoomHands.LEFT] = own.getInt("hits_left");
        hits[DoomHands.RIGHT] = own.getInt("hits_right");
        down[DoomHands.LEFT] = own.getBoolean("down_left");
        down[DoomHands.RIGHT] = own.getBoolean("down_right");
        if (own.contains("x")) {
            Vec3 ground = new Vec3(own.getDouble("x"), own.getDouble("y"), own.getDouble("z"));
            spot = new DoomSpot(ground.add(0, own.getDouble("height"), 0), ground);
        }
        yaw = own.getFloat("yaw");
        // The hole and its pull aren't saved. They come back with a new warning, and her hands as
        // they were.
        if (own.getBoolean("casting")) {
            state = State.WARNING;
            warning = -1;
        }
    }

    private static void sound(Boss boss, Vec3 at, SoundEvent sound, float pitch) {
        boss.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, 6, pitch);
    }
}
