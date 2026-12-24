package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A beam as the server runs it. */
final class ServerBeam implements BeamHandle {
    /** Players this close to its start or to what it strikes are shown it. */
    static final double SEEN_FROM = 256;

    // A following beam's way is decided this long before it gets there.
    static final int LEAD = 30;

    private static final int TELL_EVERY = 4;

    private final UUID run = UUID.randomUUID();
    private final ServerLevel level;
    private final ResourceLocation id;
    private final BeamDefinition definition;
    private final BeamClock clock;
    private final BeamShape shape;
    private final BeamSource source;
    private final BeamPath path;
    @Nullable private final Entity caster;
    // Each is hit once by a beam: whoever a totem saves can walk out.
    private final Set<UUID> struck = new HashSet<>();
    private final Set<ServerPlayer> watchers = Collections.newSetFromMap(new IdentityHashMap<>());
    // Block tops the column has passed, and when their fire starts, if fire is to be set.
    private final List<Burn> burns = new ArrayList<>();
    private final Set<BlockPos> marked = new HashSet<>();
    private int age;
    private int told;
    private Vec3 toldStart;
    private boolean over;

    private record Burn(BlockPos pos, int at) {}

    ServerBeam(
            ServerLevel level,
            ResourceLocation id,
            BeamDefinition definition,
            BeamSource source,
            Vec3 start,
            BeamPath path,
            @Nullable Entity caster) {
        this.level = level;
        this.id = id;
        this.definition = definition;
        this.source = source;
        this.path = path;
        this.caster = caster;
        clock = BeamClock.of(definition);
        shape = new BeamShape(definition, start);
        toldStart = start;
        if (path instanceof BeamPath.Points points) {
            shape.aim(0, BeamPath.spread(points.points(), clock.columnTicks()));
            told = shape.known();
        } else if (path instanceof BeamPath.Following following) {
            Vec3 wanted = following.wanted().get();
            shape.aim(0, List.of(wanted == null ? start.add(0, -1, 0) : wanted));
            told = 1;
        }
    }

    @Override
    public ResourceLocation id() {
        return id;
    }

    @Override
    public BeamDefinition definition() {
        return definition;
    }

    @Override
    public int age() {
        return age;
    }

    @Override
    public BeamPhase phase() {
        return clock.phase(age);
    }

    @Override
    public boolean over() {
        return over;
    }

    @Override
    public void cancel() {
        if (!over) {
            over = true;
            var stop = new BeamMessages.Stop(run);
            watchers.forEach(player -> BeamMessages.send(player, stop));
            watchers.clear();
        }
    }

    ServerLevel level() {
        return level;
    }

    void tick(List<BeamSweepListener> listeners) {
        if (over) {
            return;
        }
        int columnTick = age - clock.column();
        boolean lit = age < clock.fade();
        if (lit) {
            Vec3 start = source.start();
            if (start == null) {
                cancel();
                return;
            }
            shape.moveStart(start);
            decide(columnTick + LEAD);
        }
        if (columnTick >= 0 && lit) {
            List<BeamShape.Capsule> capsules = shape.during(columnTick);
            strike(capsules);
            listeners.forEach(listener -> listener.swept(level, this, capsules));
            if (definition.effect().blocks() == BeamDefinition.Blocks.FIRE) {
                mark(capsules);
            }
        }
        if (age % 10 == 0) {
            burn();
        }
        setFires();
        tell();
        if (++age >= clock.end()) {
            cancel();
        }
    }

    /** Extends a following beam's way up to this tick of the column. */
    private void decide(int until) {
        if (!(path instanceof BeamPath.Following following)) {
            return;
        }
        while (shape.known() <= until && shape.known() < clock.columnTicks()) {
            Vec3 last = shape.aimAt(shape.known() - 1);
            Vec3 wanted = following.wanted().get();
            Vec3 next = last;
            if (wanted != null) {
                Vec3 way = wanted.subtract(last);
                double step = following.speed() / 20;
                next = way.length() <= step ? wanted : last.add(way.normalize().scale(step));
            }
            shape.aim(shape.known(), List.of(next));
        }
    }

    private boolean spared(Entity entity) {
        return entity == caster
                || entity instanceof Boss
                || entity instanceof BossPart
                || entity.isSpectator()
                || !entity.isAlive();
    }

    private List<LivingEntity> around(List<BeamShape.Capsule> capsules) {
        Set<LivingEntity> near = new java.util.LinkedHashSet<>();
        for (BeamShape.Capsule capsule : capsules) {
            // Pieces of the line, as one box round all of it would be most of the arena.
            int pieces = (int) Math.ceil(shape.length() / 16);
            for (int i = 0; i < pieces; i++) {
                AABB box =
                        new AABB(
                                        capsule.from().lerp(capsule.to(), (double) i / pieces),
                                        capsule.from().lerp(capsule.to(), (i + 1.0) / pieces))
                                .inflate(capsule.radius() + 1);
                near.addAll(level.getEntitiesOfClass(LivingEntity.class, box, e -> !spared(e)));
            }
        }
        return List.copyOf(near);
    }

    private void strike(List<BeamShape.Capsule> capsules) {
        for (LivingEntity target : around(capsules)) {
            if (struck.contains(target.getUUID())) {
                continue;
            }
            for (BeamShape.Capsule capsule : capsules) {
                if (BeamHits.hits(level, definition, capsule, target.getBoundingBox())) {
                    if (hit(target, capsule)) {
                        struck.add(target.getUUID());
                    }
                    break;
                }
            }
        }
    }

    private boolean hit(LivingEntity target, BeamShape.Capsule capsule) {
        var effect = definition.effect();
        var type =
                level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(effect.damageType());
        DamageSource damage = new DamageSource(type, caster);
        if (effect.kill()) {
            target.invulnerableTime = 0;
        }
        if (!target.hurt(damage, effect.kill() ? Float.MAX_VALUE : effect.damage())) {
            return false;
        }
        if (effect.knockback() > 0 && target.isAlive()) {
            Vec3 way = capsule.to().subtract(capsule.from());
            target.knockback(effect.knockback(), -way.x, -way.z);
            target.hurtMarked = true;
        }
        return true;
    }

    /** Whoever stands where its fire is burns. */
    private void burn() {
        var timing = definition.timing();
        int delay = BeamClock.ticks(timing.fireDelay());
        int lasts = BeamClock.ticks(timing.fire());
        int burning = BeamClock.ticks(definition.effect().burnSeconds());
        // The ticks of the column whose fire burns now.
        int from = age - clock.column() - delay - lasts;
        int to = Math.min(age - clock.column() - delay, shape.known() - 1);
        if (burning == 0 || to < 0 || from >= clock.columnTicks()) {
            return;
        }
        // Every other tick of the column is near enough: its width covers the gap.
        List<BeamShape.Capsule> capsules = new ArrayList<>();
        for (int tick = Math.max(0, from); tick <= to; tick += 2) {
            capsules.addAll(shape.during(tick));
        }
        for (LivingEntity target : around(capsules)) {
            if (!target.onGround() || target.fireImmune()) {
                continue;
            }
            for (BeamShape.Capsule capsule : capsules) {
                if (BeamHits.hits(level, definition, capsule, target.getBoundingBox())) {
                    target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), burning));
                    break;
                }
            }
        }
    }

    private void mark(List<BeamShape.Capsule> capsules) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || capsules.isEmpty()) {
            return;
        }
        int at = age + BeamClock.ticks(definition.timing().fireDelay());
        var footprint =
                new BeamFootprint(
                        level, definition.effect().cover(), shape.start(), capsules, shape.start());
        for (var cell : footprint.finish().cells()) {
            BlockPos above = BlockPos.containing(cell.x(), Math.ceil(cell.y()), cell.z());
            if (marked.add(above)) {
                burns.add(new Burn(above, at));
            }
        }
    }

    private void setFires() {
        burns.removeIf(burn -> {
            if (burn.at() > age) {
                return false;
            }
            var pos = burn.pos();
            if (level.isLoaded(pos)
                    && level.getBlockState(pos).isAir()
                    && BaseFireBlock.canBePlacedAt(
                            level, pos, net.minecraft.core.Direction.NORTH)) {
                level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
            }
            return true;
        });
    }

    private boolean sees(ServerPlayer player) {
        if (player.level() != level) {
            return false;
        }
        Vec3 at = player.position();
        return at.distanceTo(shape.start()) < SEEN_FROM
                || at.distanceTo(shape.aimAt(0)) < SEEN_FROM;
    }

    /** Tells those who came into reach all of it, and the others what is new. */
    private void tell() {
        BeamMessages.Move move = null;
        boolean moved = shape.start().distanceToSqr(toldStart) > 0.04;
        if (age % TELL_EVERY == 0 && (shape.known() > told || moved)) {
            move =
                    new BeamMessages.Move(
                            run,
                            shape.start(),
                            told,
                            List.copyOf(shape.aims().subList(told, shape.known())));
            told = shape.known();
            toldStart = shape.start();
        }
        watchers.removeIf(player -> {
            boolean gone = player.isRemoved() || player.level() != level;
            if (gone) {
                BeamMessages.send(player, new BeamMessages.Stop(run));
            }
            return gone;
        });
        BeamMessages.Start start = null;
        for (ServerPlayer player : level.players()) {
            if (watchers.contains(player)) {
                if (move != null) {
                    BeamMessages.send(player, move);
                }
            } else if (sees(player)) {
                if (start == null) {
                    var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                    CompoundTag tag =
                            (CompoundTag)
                                    BeamDefinition.CODEC.encodeStart(ops, definition).getOrThrow();
                    start =
                            new BeamMessages.Start(
                                    run,
                                    tag,
                                    shape.start(),
                                    List.copyOf(shape.aims()),
                                    path instanceof BeamPath.Following,
                                    age);
                }
                watchers.add(player);
                BeamMessages.send(player, start);
            }
        }
    }
}
