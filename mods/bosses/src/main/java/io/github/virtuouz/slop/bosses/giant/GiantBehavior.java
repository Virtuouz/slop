package io.github.virtuouz.slop.bosses.giant;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.ExitPortal;
import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.shatter.JointBreak;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Celophane as a giant beside the island. The entity itself is only her health: it hangs unseen
 * over the middle of the island, where it stays loaded and near everybody. Where she is comes from
 * {@link GiantMoves}, here as in every player's game.
 */
public final class GiantBehavior extends BossBehavior {
    /** The name of the form. */
    public static final String FORM = "giant";

    public static final ResourceLocation FIST = SlopBosses.id("giant_fist");
    public static final ResourceLocation SHOCK = SlopBosses.id("giant_shock");
    public static final ResourceLocation SWEEP = SlopBosses.id("giant_sweep");

    /** How far above the island's middle her entity hangs. */
    public static final double ABOVE = 64;

    private static final double RANGE = 224;
    // Beats while she moves, and while she only breathes.
    private static final int BEAT = 10;
    private static final int SLOW_BEAT = 40;
    // The most by which a slow connection sees her ahead.
    private static final float MOST_LEAD = 12;
    // Parts follow her breath in steps, or each would be sent to everybody in every tick.
    private static final double STEP = 1;
    private static final double SEARCH = 40;

    // The island's surface differs by less than this.
    private static final int GROUND = 14;
    private static final int HELD_TICKS = 60;
    // Her fists hang this much longer each time the disk isn't done, and not for ever.
    private static final int WAITS = 10;
    private static final int MOST_WAIT = 20 * 30;
    private static final double NEAR = 512;
    // Runs out by itself, so that nothing has to let go of it.
    private static final TicketType<ChunkPos> HELD =
            TicketType.create(
                    "slop_bosses_giant", Comparator.comparingLong(ChunkPos::toLong), HELD_TICKS);

    @Nullable private Vec3 middle;
    @Nullable private GiantMotion motion;
    @Nullable private GiantBody body;
    // Whose game knows how she moves. One who comes back is another object.
    private final Set<ServerPlayer> told = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<UUID> struck = new HashSet<>();
    private final Map<String, Vec3> boxAt = new HashMap<>();
    private boolean loaded;
    // The sides of the island that go with the blow of both fists, until it has fallen.
    @Nullable private JointBreak breaks;
    private int waited;

    /** Everything of hers that has to be known before a world starts. */
    public static void registerAll() {
        GiantMessages.register();
        GiantNumbers.register();
        GiantCommand.register();
    }

    @Override
    public boolean hasNoBody() {
        return true;
    }

    @Override
    public boolean keepsAttacks() {
        // Hers are for a body of her own size that stands on the island.
        return false;
    }

    @Override
    public boolean hovers() {
        return true;
    }

    @Override
    public boolean chases(Boss boss) {
        return false;
    }

    @Override
    public double range(Boss boss, double usual) {
        return Math.max(usual, RANGE);
    }

    /** How she moves now, or null before her first tick. */
    @Nullable
    public GiantMotion motion() {
        return motion;
    }

    /** The middle of her island, at its ground. */
    @Nullable
    public Vec3 middle() {
        return middle;
    }

    // Moves

    /**
     * Starts a move, out of whatever she is doing.
     *
     * @param side the arm that moves: 0 for the east, 1 for the west
     * @return false if she can't: she is dying, or her numbers are missing
     */
    public boolean start(Boss boss, GiantMove move, int side) {
        GiantNumbers numbers = GiantNumbers.get();
        return numbers != null && start(boss, move, side, numbers.lengths(move));
    }

    /** The same with other lengths, such as a longer {@code hold} before a blow. */
    public boolean start(Boss boss, GiantMove move, int side, int[] lengths) {
        if (motion == null
                || middle == null
                || motion.move() == GiantMove.DEATH
                || boss.isDeadOrDying() && move != GiantMove.DEATH
                || !(boss.level() instanceof ServerLevel level)) {
            return false;
        }
        boolean strikes = move == GiantMove.SLAM || move == GiantMove.SWEEP;
        if (strikes && IslandBlow.isGone(level, side)) {
            // There is nobody left to strike.
            return false;
        }
        callOff();
        float[] floors = new float[2];
        if (strikes || move == GiantMove.SHATTER || move == GiantMove.WEAK) {
            for (int arm = 0; arm < 2; arm++) {
                floors[arm] = floor(level, middle, arm);
            }
        }
        boolean narrow = move == GiantMove.SHATTER || IslandBlow.isNarrow(level);
        motion = motion.then(move, side, lengths, floors, narrow);
        struck.clear();
        told.clear();
        if (move.slams()) {
            for (int arm = 0; arm < 2; arm++) {
                if (motion.strikes(arm)) {
                    int until = (int) motion.warnsUntil();
                    GiantEvents.RAISED.invoker().on(level, blow(boss, arm, until));
                }
            }
        }
        return true;
    }

    /**
     * Both fists come down at once and both sides of the End's island break away under them, so
     * that only its middle is left. Nothing breaks if she is stopped before the blow.
     *
     * @return why she can't do it now, or empty if she does
     */
    public Optional<String> shatter(Boss boss) {
        if (!(boss.level() instanceof ServerLevel level) || !start(boss, GiantMove.SHATTER, 0)) {
            return Optional.of("she can't strike now");
        }
        try {
            breaks = IslandBlow.begin(level, fist(0), fist(1));
            waited = 0;
            return Optional.empty();
        } catch (JsonParseException e) {
            start(boss, GiantMove.IDLE, 0, new int[0]);
            return Optional.of(e.getMessage());
        }
    }

    /** The island stays as it is, if her fists haven't come down on it yet. */
    private void callOff() {
        if (breaks != null) {
            breaks.callOff();
            breaks = null;
        }
    }

    /**
     * The fists wait for the disk, so that the ground breaks in the very tick in which they land.
     */
    private void holdBack(Boss boss, ServerLevel level) {
        if (breaks == null) {
            return;
        }
        int hold = GiantMove.SHATTER.part("hold");
        if (breaks.isOff() || waited >= MOST_WAIT) {
            start(boss, GiantMove.IDLE, 0, new int[0]);
        } else if (motion.part() == hold
                && motion.age() + 2 >= motion.begins(hold + 1)
                && !breaks.isReady()) {
            motion = motion.longer(hold, WAITS);
            waited += WAITS;
            told.clear();
            IslandBlow.hold(level);
        }
    }

    /** The middle of a fist where it comes down, at the ground. */
    private Vec3 fist(int side) {
        double x = side == 0 ? GiantMoves.FIST_MIDDLE_X : -GiantMoves.FIST_MIDDLE_X;
        return middle.add(x, motion.floors()[side], GiantMoves.FIST_MIDDLE_Z);
    }

    private GiantEvents.Blow blow(Boss boss, int side, int ticks) {
        return new GiantEvents.Blow(boss, side == 0, fist(side), ticks);
    }

    /** {@code slam_east}, {@code sweep_west} and the like. */
    @Override
    public boolean perform(Boss boss, String name) {
        boolean west = name.endsWith("_west");
        String id = west || name.endsWith("_east") ? name.substring(0, name.length() - 5) : name;
        for (GiantMove move : GiantMove.values()) {
            if (move.id().equals(id)) {
                return perform(boss, move, west ? 1 : 0);
            }
        }
        return false;
    }

    /** A move with all that belongs to it: weakness and death are states of the boss. */
    public boolean perform(Boss boss, GiantMove move, int side) {
        return switch (move) {
            case WEAK -> boss.expose();
            case SHATTER -> {
                Optional<String> refused = shatter(boss);
                refused.ifPresent(
                        why -> SlopBosses.LOGGER.info("She doesn't break the island: {}", why));
                yield refused.isEmpty();
            }
            case DEATH -> {
                boss.kill();
                yield boss.isDeadOrDying();
            }
            default -> start(boss, move, side);
        };
    }

    /** She winces, whatever she is doing. */
    public void wince(Boss boss) {
        if (motion == null || motion.hurtAge() >= 0 && motion.hurtAge() < 12) {
            return;
        }
        motion = motion.hit();
        send(boss, new GiantMessages.Hit(boss.getUUID()));
    }

    @Override
    public void weakStarted(Boss boss) {
        GiantNumbers numbers = GiantNumbers.get();
        if (numbers != null) {
            int[] lengths = numbers.lengths(GiantMove.WEAK);
            lengths[1] = Math.max(1, boss.weakTicks() - lengths[0]);
            start(boss, GiantMove.WEAK, boss.getRandom().nextInt(2), lengths);
        }
    }

    @Override
    public void weakEnded(Boss boss) {
        // By itself she is just getting up. Out of a weakness cut short she comes at once.
        if (motion != null
                && motion.move() == GiantMove.WEAK
                && motion.age() < motion.begins(GiantMove.WEAK.part("back")) - 2) {
            start(boss, GiantMove.IDLE, 0, new int[0]);
        }
    }

    // Each tick

    @Override
    public void tick(Boss boss) {
        ServerLevel level = (ServerLevel) boss.level();
        Parts.GIANT.enter();
        try {
            if (motion == null) {
                appear(boss, level);
            }
            step(boss, level);
        } finally {
            Parts.GIANT.exit();
        }
    }

    private void step(Boss boss, ServerLevel level) {
        hold(boss, level);
        motion = motion.later(1);
        holdBack(boss, level);
        if (motion.over() && motion.move() != GiantMove.DEATH) {
            if (motion.move() == GiantMove.RISE) {
                boss.finishArrival();
            }
            motion = motion.then(GiantMove.IDLE, motion.side(), new int[0], 0);
            told.clear();
        }
        if (motion.move() == GiantMove.IDLE && motion.narrow() != IslandBlow.isNarrow(level)) {
            // Once the island is whole again she takes her hands off its middle.
            start(boss, GiantMove.IDLE, motion.side(), new int[0]);
        }
        if (motion.move() == GiantMove.IDLE
                && motion.age() >= GiantMoves.SETTLE
                && boss.tickCount % BEAT == 0) {
            watch(level);
        }
        body = new GiantBody(GiantMoves.at(motion, 0));
        blows(boss, level);
        pushOut(boss, level);
        tell(boss, level);
    }

    /** Everyone sees her follow the same player, including on joining halfway through a turn. */
    private void watch(ServerLevel level) {
        Vec3 eyes = middle.add(0, 100, 160);
        Vec3 target = middle;
        double nearest = RANGE * RANGE;
        for (ServerPlayer player : level.players()) {
            double distance = player.distanceToSqr(middle);
            if (player.isAlive() && !player.isSpectator() && distance < nearest) {
                nearest = distance;
                target = player.getEyePosition();
            }
        }
        Vec3 to = target.subtract(eyes);
        float yaw = (float) Math.clamp(Math.toDegrees(Math.atan2(-to.x, -to.z)), -32, 32);
        float pitch =
                (float)
                        Math.clamp(
                                Math.toDegrees(Math.atan2(-to.y, to.horizontalDistance())) - 4,
                                6,
                                46);
        if (Math.abs(yaw - motion.yaw()) > 1 || Math.abs(pitch - motion.pitch()) > 1) {
            motion = motion.watch(yaw, pitch);
            told.clear();
        }
    }

    /** Finds the ground of the island below, and comes up beside it. */
    private void appear(Boss boss, ServerLevel level) {
        if (middle == null) {
            Vec3 home = boss.home() == null ? boss.position() : boss.home();
            middle = new Vec3(home.x, ground(level, home, home.y), home.z);
        }
        boss.jumpTo(middle.add(0, ABOVE, 0));
        motion = loaded ? GiantMotion.resting() : GiantMotion.below();
        if (loaded) {
            // Saved while she rose, she would otherwise never have arrived.
            boss.finishArrival();
        }
        if (!loaded) {
            GiantNumbers numbers = GiantNumbers.get();
            if (numbers == null) {
                motion = GiantMotion.resting();
                return;
            }
            start(boss, GiantMove.RISE, 0, numbers.lengths(GiantMove.RISE));
            if (boss.isArriving()) {
                boss.awaitArrival();
            }
        }
    }

    /** Keeps the middle of the island going while anybody is near, also from beyond its rim. */
    private void hold(Boss boss, ServerLevel level) {
        if (boss.tickCount % (HELD_TICKS / 3) != 0 || middle == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.position().subtract(middle).horizontalDistance() < NEAR) {
                hold(level, middle);
                return;
            }
        }
    }

    /** Whoever brings her in from far away needs it, too, as she only holds it once she ticks. */
    static void hold(ServerLevel level, Vec3 middle) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(middle));
        level.getChunkSource().addRegionTicket(HELD, chunk, 2, chunk);
    }

    /** At rest at once, for pictures and tests. */
    public void rest(Boss boss) {
        if (motion != null && motion.move() != GiantMove.DEATH) {
            motion = GiantMotion.resting().later(60);
            told.clear();
            boss.finishArrival();
        }
    }

    /** What most of the ground round the middle is at. The podium itself stands lower or higher. */
    private static double ground(ServerLevel level, Vec3 at, double otherwise) {
        List<Integer> heights = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            double turn = Math.PI * i / 8;
            int far = i % 2 == 0 ? 18 : 27;
            height(
                    level,
                    Mth.floor(at.x + Math.cos(turn) * far),
                    Mth.floor(at.z + Math.sin(turn) * far),
                    heights);
        }
        // Holes and what lies below the island are not its ground.
        heights.removeIf(height -> Math.abs(height - otherwise) > GROUND);
        return heights.size() < 6 ? otherwise : middleOf(heights);
    }

    /** How much higher than in the middle the ground is where her hand comes down. */
    private static float floor(ServerLevel level, Vec3 middle, int side) {
        List<Integer> heights = new ArrayList<>();
        double x = middle.x + (side == 0 ? GiantMoves.STRIP : -GiantMoves.STRIP);
        for (int dx = -8; dx <= 8; dx += 8) {
            for (int z = -76; z <= 20; z += 8) {
                height(level, Mth.floor(x + dx), Mth.floor(middle.z + z), heights);
            }
        }
        heights.removeIf(height -> Math.abs(height - middle.y) > GROUND);
        return heights.size() < 6 ? 0 : (float) (middleOf(heights) - middle.y);
    }

    private static void height(ServerLevel level, int x, int z, List<Integer> to) {
        BlockPos at = new BlockPos(x, 0, z);
        if (level.isLoaded(at)) {
            int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (height > level.getMinBuildHeight()) {
                to.add(height);
            }
        }
    }

    private static int middleOf(List<Integer> heights) {
        Collections.sort(heights);
        return heights.get(heights.size() / 2);
    }

    // What hits

    private void blows(Boss boss, ServerLevel level) {
        GiantNumbers numbers = GiantNumbers.get();
        if (numbers == null || boss.isDeadOrDying()) {
            return;
        }
        if (motion.move().slams() && motion.age() == motion.warnsUntil()) {
            if (breaks != null) {
                breaks.strike();
                breaks = null;
            }
            for (int side = 0; side < 2; side++) {
                if (motion.strikes(side)) {
                    strike(boss, level, numbers, side);
                }
            }
        } else if (motion.move() == GiantMove.SWEEP
                && motion.part() == GiantMove.SWEEP.part("sweep")) {
            sweep(boss, level, numbers);
        }
    }

    private void strike(Boss boss, ServerLevel level, GiantNumbers numbers, int side) {
        List<GiantReach.Length> arm = GiantReach.arm(body, side);
        double near = numbers.shock().reach();
        for (LivingEntity one : around(boss, level, arm, near)) {
            AABB box = one.getBoundingBox().move(middle.reverse());
            if (GiantReach.crushes(arm, box)) {
                hurt(boss, level, one, FIST, numbers.fist().damage());
                continue;
            }
            // The shock runs through the ground: who jumps in time feels nothing.
            if (!one.getRootVehicle().onGround()) {
                continue;
            }
            if (GiantReach.shakes(arm, box, near)
                    && hurt(boss, level, one, SHOCK, numbers.shock().damage())) {
                fling(one, numbers.shock().thrown(), 0);
            }
        }
        GiantEvents.Blow blow = blow(boss, side, 0);
        GiantEvents.STRUCK.invoker().on(level, blow);
    }

    private void sweep(Boss boss, ServerLevel level, GiantNumbers numbers) {
        int side = motion.side();
        for (LivingEntity one : around(boss, level, GiantReach.arm(body, side), 4)) {
            AABB box = one.getBoundingBox().move(middle.reverse());
            if (!struck.contains(one.getUUID()) && GiantReach.rakes(body, side, box)) {
                struck.add(one.getUUID());
                if (hurt(boss, level, one, SWEEP, numbers.sweep().damage())) {
                    fling(one, numbers.sweep().thrown(), 0.3);
                }
            }
        }
    }

    private List<LivingEntity> around(
            Boss boss, ServerLevel level, List<GiantReach.Length> arm, double more) {
        AABB all = null;
        for (GiantReach.Length length : arm) {
            AABB one = new AABB(new Vec3(length.from()), new Vec3(length.to()));
            all = all == null ? one : all.minmax(one);
        }
        return level.getEntitiesOfClass(
                LivingEntity.class,
                all.inflate(16 + more).move(middle),
                one -> !(one instanceof Boss) && one.isAlive() && !one.isSpectator());
    }

    private static boolean hurt(
            Boss boss, ServerLevel level, LivingEntity one, ResourceLocation type, float amount) {
        var holder =
                level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, type));
        return one.hurt(new DamageSource(holder, boss, boss), amount);
    }

    /** Always toward the middle of the island, never off it. */
    private void fling(LivingEntity one, double strength, double south) {
        Entity moved = one.getRootVehicle();
        Vec3 way = middle.subtract(moved.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) {
            return;
        }
        Vec3 to = way.normalize().scale(strength).add(0, strength * 0.55, south * strength);
        moved.setDeltaMovement(to);
        moved.hurtMarked = true;
    }

    private void pushOut(Boss boss, ServerLevel level) {
        if (!GiantPush.pushes(motion)) {
            return;
        }
        for (int side = 0; side < 2; side++) {
            // High over the ground there is nobody to push.
            if (body.wrist[side].y > SEARCH || body.stance.v[GiantStance.RISE] < -60) {
                continue;
            }
            for (LivingEntity one : around(boss, level, GiantReach.arm(body, side), 0)) {
                if (!(one instanceof Player)
                        && !(one.getControllingPassenger() instanceof Player)) {
                    GiantPush.push(body, middle, one);
                }
            }
        }
    }

    // Hitboxes

    @Override
    @Nullable
    public List<PartBox> boxes(Boss boss) {
        List<PartBox> boxes = new ArrayList<>();
        if (body == null || body.stance.v[GiantStance.RISE] < -60) {
            return boxes;
        }
        for (int side = 0; side < 2; side++) {
            for (GiantReach.Length length : GiantReach.arm(body, side)) {
                chain(length, boxes);
            }
        }
        place(boxes, "head", body.head.transformPosition(0, 20, -14, new Vector3f()), 46, 66);
        place(boxes, "torso", body.chest.transformPosition(0, 425, -6, new Vector3f()), 40, 62);
        return boxes;
    }

    private void chain(GiantReach.Length length, List<PartBox> to) {
        float wide = length.thick() * 1.8F;
        int pieces = Math.max(1, Math.round(length.from().distance(length.to()) / wide));
        for (int i = 0; i < pieces; i++) {
            var at = length.from().lerp(length.to(), (i + 0.5F) / pieces, new Vector3f());
            place(to, length.name() + "_" + i, at, wide, wide);
        }
    }

    private void place(List<PartBox> to, String name, Vector3f at, float width, float height) {
        Vec3 goal = middle.add(at.x, at.y - height / 2, at.z);
        Vec3 before = boxAt.get(name);
        if (before == null || before.distanceToSqr(goal) > STEP * STEP) {
            boxAt.put(name, goal);
            before = goal;
        }
        to.add(new PartBox(name, before, width, height));
    }

    // Messages

    private void tell(Boss boss, ServerLevel level) {
        GiantNumbers numbers = GiantNumbers.get();
        float shock = numbers == null ? 0 : numbers.shock().reach();
        boolean moves = motion.move() != GiantMove.IDLE;
        boolean beat = boss.tickCount % (moves ? BEAT : SLOW_BEAT) == 0;
        for (ServerPlayer player : level.players()) {
            float lead = lead(player);
            if (told.add(player)) {
                GiantMessages.send(
                        player,
                        new GiantMessages.Moves(boss.getUUID(), middle, shock, motion.later(lead)));
            } else if (beat) {
                GiantMessages.send(
                        player,
                        new GiantMessages.Beat(
                                boss.getUUID(), motion.age() + lead, motion.clock() + lead));
            }
        }
        told.removeIf(player -> player.level() != level || player.isRemoved());
    }

    /**
     * How far ahead a player is shown her. What they do then reaches the server just as it judges
     * the moment they saw: the message takes half of this time to them, their answer the other
     * half.
     */
    static float lead(ServerPlayer player) {
        return player.connection == null
                ? 0
                : Math.clamp(player.connection.latency() / 50F, 0, MOST_LEAD);
    }

    private void send(Boss boss, CustomPacketPayload message) {
        if (boss.level() instanceof ServerLevel level) {
            for (ServerPlayer player : level.players()) {
                GiantMessages.send(player, message);
            }
        }
    }

    // Harm and the end

    @Override
    public float damageTaken(Boss boss, DamageSource source, float amount) {
        if (amount > 0) {
            wince(boss);
            boss.level()
                    .playSound(
                            null,
                            boss.getX(),
                            boss.getY(),
                            boss.getZ(),
                            SoundEvents.AMETHYST_BLOCK_HIT,
                            SoundSource.HOSTILE,
                            3,
                            0.5F);
        }
        return amount;
    }

    @Override
    public int dyingTicks(Boss boss, int usual) {
        GiantNumbers numbers = GiantNumbers.get();
        if (numbers == null) {
            return usual;
        }
        int sum = 0;
        for (int length : numbers.lengths(GiantMove.DEATH)) {
            sum += length;
        }
        return sum + 10;
    }

    /** Her entity hangs over the exit portal, into which all she leaves would fall. */
    @Override
    public Vec3 dropsAt(Boss boss) {
        if (middle != null && boss.level() instanceof ServerLevel level) {
            for (int z : new int[] {14, -14, 18, -18, 10, -10}) {
                double ground = ground(level, middle.x, middle.z + z);
                if (!Double.isNaN(ground)) {
                    return new Vec3(middle.x, ground, middle.z + z);
                }
            }
        }
        return super.dropsAt(boss);
    }

    /** The height to lie at there, or NaN where it would fall or nobody would find it. */
    private double ground(ServerLevel level, double x, double z) {
        List<Integer> heights = new ArrayList<>();
        height(level, Mth.floor(x), Mth.floor(z), heights);
        return heights.isEmpty()
                        || Math.abs(heights.getFirst() - middle.y) > GROUND
                        || ExitPortal.isNear(level, x, z)
                ? Double.NaN
                : heights.getFirst() + 0.5;
    }

    @Override
    public void dying(Boss boss) {
        ServerLevel level = (ServerLevel) boss.level();
        if (motion == null) {
            loaded = true;
            appear(boss, level);
        }
        if (motion.move() != GiantMove.DEATH) {
            start(boss, GiantMove.DEATH, motion.side());
        }
        step(boss, level);
    }

    @Override
    public void removed(Boss boss) {
        callOff();
        if (motion != null) {
            send(boss, new GiantMessages.Gone(boss.getUUID()));
            told.clear();
        }
    }

    @Override
    public void reset(Boss boss) {
        if (motion != null && motion.move() != GiantMove.IDLE && !boss.isArriving()) {
            start(boss, GiantMove.IDLE, 0, new int[0]);
        }
    }

    @Override
    public void save(CompoundTag tag) {
        if (middle != null) {
            tag.putDouble("giant_x", middle.x);
            tag.putDouble("giant_y", middle.y);
            tag.putDouble("giant_z", middle.z);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        if (tag.contains("giant_x")) {
            middle =
                    new Vec3(
                            tag.getDouble("giant_x"),
                            tag.getDouble("giant_y"),
                            tag.getDouble("giant_z"));
            loaded = true;
        }
    }

    /** Whether a part belongs to a hand, for a fight in which those count. */
    public static boolean isHand(BossPart part) {
        return part.partName().startsWith("hand") || part.partName().startsWith("fingers");
    }
}
