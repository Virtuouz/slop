package io.github.virtuouz.slop.combat.impl.weapon.lance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.*;

public final class Lance implements WeaponRule {
    private record Tuning(int capacity, double pitch, double speed) {}

    private final WeaponSettings<Tuning> tuning =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(1, 4)
                                                    .fieldOf("capacity")
                                                    .forGetter(Tuning::capacity),
                                            Codec.doubleRange(.6, 1)
                                                    .fieldOf("pitch")
                                                    .forGetter(Tuning::pitch),
                                            Codec.doubleRange(.1, 1)
                                                    .fieldOf("speed")
                                                    .forGetter(Tuning::speed))
                                    .apply(i, Tuning::new)));

    private static final class Load {
        final List<UUID> ids = new ArrayList<>();
        final Deque<Vec3> samples = new ArrayDeque<>();
        boolean counter;
        float heading;
        long plant;
        Vec3 tip;
        boolean done;
        long finishAt = Long.MAX_VALUE;

        Load(ServerPlayer p) {
            plant = p.server.getTickCount();
            heading = p.getYRot();
        }
    }

    private final Map<Mob, Long> launched = new WeakHashMap<>();
    private final Map<ServerPlayer, Load> loads = new WeakHashMap<>();

    private final Set<ServerPlayer> stamped = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<ServerPlayer> withdraw = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<ServerPlayer, Double> rushed = new WeakHashMap<>();
    private final Set<ServerPlayer> shortThrust = Collections.newSetFromMap(new WeakHashMap<>());

    private record Launch(
            ServerPlayer player,
            WeaponSession session,
            Mob body,
            long due,
            float amount,
            double points) {}

    private final List<Launch> launches = new ArrayList<>();

    /** The linked thrust, drive and plant share one continuous drawing. */
    public static boolean drawnClock(ResourceLocation clip) {
        return clip.getNamespace().equals("slop_combat") && clip.getPath().startsWith("lance/");
    }

    public Lance() {
        Carry.register();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Ending a drive and accepting the plant are separate callbacks,
            // even when both dispatch on the same simulation tick.
            for (ServerPlayer p : List.copyOf(loads.keySet())) {
                if (p.server == server && loads.get(p).finishAt <= server.getTickCount()) clear(p);
            }
            for (Launch shot : List.copyOf(launches)) {
                if (shot.player.server != server) continue;
                boolean valid =
                        shot.session.active()
                                && shot.body.isAlive()
                                && !WeaponSession.fixed(shot.body)
                                && !WeaponSession.staggered(shot.player)
                                && shot.body.level() == shot.player.level();
                if (valid && server.getTickCount() < shot.due) continue;
                launches.remove(shot);
                shot.session.release(shot.body);
                if (valid) launch(shot.player, shot.body, shot.amount, shot.points);
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> launches.removeIf(shot -> shot.player.server == server));
    }

    @Override
    public Choice choose(ServerPlayer player, Run current, Steering keys) {
        if (current != null || !Blocks.isShield(player.getOffhandItem())) return null;
        return new Choice(
                new Branch(ResourceLocation.parse("slop_combat:lance/shield_main"), 0, true),
                new Branch(ResourceLocation.parse("slop_combat:lance/shield_special"), 0, false));
    }

    @Override
    public void pressed(ServerPlayer p, Run current, PressResult result) {
        // Repeated downs before the link opens spoil the next drive.
        if (current == null || result != PressResult.DISCARDED) return;
        String node = current.node();
        if (!node.equals("main") && !node.equals("giant_main") && !node.endsWith("_drive")) return;
        Double previous = rushed.put(p, current.start());
        if (previous != null && previous == current.start()) shortThrust.add(p);
    }

    @Override
    public String redirect(ServerPlayer p, Run run) {
        if (shortThrust.remove(p)) {
            if (run.node().endsWith("_drive") || run.tick(p.server.getTickCount()) > 9)
                return "withdraw";
            return "main_short";
        }
        if (run.node().endsWith("_short") && run.tick(p.server.getTickCount()) >= 7)
            return "withdraw";
        if (!withdraw.remove(p)) return null;
        return stamp(run) ? "reset" : "withdraw";
    }

    private static boolean singlePoint(Run run) {
        return stamp(run) || run.node().equals("back") || run.node().equals("into_back");
    }

    private static boolean stamp(Run run) {
        return run.node().equals("main") || run.node().equals("giant_main");
    }

    @Override
    public void hit(ServerPlayer p, Run run, Graph.Blow blow, Entity victim) {
        if (!singlePoint(run)) return;
        stamped.add(p);
        if (stamp(run) && victim instanceof LivingEntity body && WeaponSession.fixed(body))
            withdraw.add(p);
    }

    @Override
    public String kind() {
        return "slop_combat:lance";
    }

    @Override
    public void entered(ServerPlayer p, Run run) {
        String node = run.node();
        stamped.remove(p);
        rushed.remove(p);
        shortThrust.remove(p);
        if (node.endsWith("_plant") && loads.containsKey(p)) {
            loads.get(p).finishAt = Long.MAX_VALUE;
            return;
        }
        clear(p);
        if (node.equals("special") && run.before() == 0) WeaponActions.guard(p, 2, 6, 24);
        if (node.endsWith("_drive") || node.equals("release")) loads.put(p, new Load(p));
    }

    private static Mob mob(ServerPlayer p, UUID id) {
        return p.serverLevel().getEntity(id) instanceof Mob m ? m : null;
    }

    private void clear(ServerPlayer p) {
        Load load = loads.remove(p);
        if (load == null) return;
        for (UUID id : load.ids) {
            Mob m = mob(p, id);
            if (m != null) WeaponSession.of(p).release(m);
        }
        load.ids.clear();
    }

    @Override
    public void over(ServerPlayer p, Run run) {
        Load load = loads.get(p);
        if (load != null && run.node().endsWith("_drive"))
            load.finishAt = p.server.getTickCount() + 1;
        else clear(p);
        withdraw.remove(p);
        stamped.remove(p);
        rushed.remove(p);
        shortThrust.remove(p);
        WeaponActions.cancelGuard(p);
    }

    @Override
    public float incoming(ServerPlayer p, DamageSource source, float loss) {
        if (loss > 0) {
            clear(p);
            launches.removeIf(shot -> {
                if (shot.player != p) return false;
                shot.session.release(shot.body);
                return true;
            });
        }
        return loss;
    }

    static double factor(int count, double speed, double full) {
        return (.6 + .075 * count) * Math.clamp(speed / full, 0, 1);
    }

    // The first body takes the direct hit. Each additional body in a
    // second-pass collision adds compression, capped at three bodies.
    static double compression(int riders, int bodies) {
        return 1 + (riders == 0 ? 0 : .32) * Math.clamp(bodies - 1, 0, 2);
    }

    static boolean spill(float start, float current) {
        return Math.abs(Mth.wrapDegrees(current - start)) > 12;
    }

    private static boolean enemy(ServerPlayer p, LivingEntity target) {
        return Targets.sweptUp(p, target)
                && !p.isAlliedTo(target)
                && p.hasLineOfSight(target)
                && (!(target instanceof ServerPlayer other) || p.canHarmPlayer(other));
    }

    private static void damage(ServerPlayer p, LivingEntity target, float amount, double points) {
        if (amount <= 0 || !enemy(p, target)) return;
        var source = p.damageSources().playerAttack(p);
        if (target.hurt(source, amount)) {
            if (target instanceof Mob m) {
                if (m.isAlive()) Stagger.add(m, p, points);
            }
            if (target instanceof ServerPlayer other) Stagger.add(other, source, 20);
        }
    }

    private void launch(ServerPlayer player, Mob body, float amount, double stagger) {
        launched.put(body, player.level().getGameTime());
        damage(player, body, amount, stagger);
        if (!body.isAlive()) {
            Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
            io.github.virtuouz.slop.combat.impl.weapon.BodyPose.eject(
                    body, forward.scale(.27).add(0, .31, 0));
        }
    }

    private void impact(ServerPlayer p, Load load, LivingEntity stop, boolean blocked) {
        if (load.done) return;
        load.done = true;
        int count = load.ids.size();
        double speed =
                load.samples.size() < 2
                        ? 0
                        : load.samples
                                        .getLast()
                                        .subtract(load.samples.getFirst())
                                        .horizontalDistance()
                                / (load.samples.size() - 1);
        if (load.counter) speed = tuning.get(p).speed;
        float amount =
                (float)
                        (p.getAttributeValue(Attributes.ATTACK_DAMAGE)
                                * factor(count, speed, tuning.get(p).speed));
        // With nowhere for the lead body to go, the following bodies
        // compress the line against the wall. No bonus for a lone target.
        if (blocked && stop == null && count > 1) amount *= 1 + .17f * Math.min(2, count - 1);
        // The front of a following charge can hit a grounded row again.
        // Transfer momentum only between bodies in contact, once per impact.
        var row = new ArrayList<Mob>();
        if (stop instanceof Mob first && !WeaponSession.fixed(first)) {
            row.add(first);
            for (int index = 0;
                    index < row.size() && row.size() + count < tuning.get(p).capacity;
                    index++) {
                var adjacent =
                        p.level()
                                .getEntitiesOfClass(
                                        Mob.class,
                                        row.get(index).getBoundingBox().inflate(.35),
                                        m ->
                                                enemy(p, m)
                                                        && !WeaponSession.fixed(m)
                                                        && !row.contains(m)
                                                        && !load.ids.contains(m.getUUID()));
                adjacent.sort(Comparator.comparingInt(Entity::getId));
                for (var m : adjacent) {
                    if (row.size() + count >= tuning.get(p).capacity) break;
                    row.add(m);
                }
            }
            amount =
                    (float)
                            (p.getAttributeValue(Attributes.ATTACK_DAMAGE)
                                    * factor(count + row.size(), speed, tuning.get(p).speed)
                                    * compression(count, count + row.size()));
        }
        List<UUID> ids = List.copyOf(load.ids);
        clear(p);
        if (row.isEmpty() && stop != null) damage(p, stop, amount, 20);
        for (var member : row) damage(p, member, amount, 20);
        for (int i = 0; i < count; i++) {
            Mob m = mob(p, ids.get(i));
            if (m == null || WeaponSession.fixed(m) || !enemy(p, m)) continue;
            // The normal bar owns the fall, immunity, flight collisions and wake-up.
            int delay = 2 * (count - 1 - i);
            double points = Knockdown.capacity(m) + (blocked ? 0 : (stop == null ? 22 : 7) + 3 * i);
            if (delay == 0) launch(p, m, amount, points);
            else if (WeaponSession.of(p).hold(m, delay + 1, 0)) {
                Carry.fold(p, m, i);
                launches.add(
                        new Launch(
                                p,
                                WeaponSession.of(p),
                                m,
                                p.server.getTickCount() + delay,
                                amount,
                                points));
            }
        }
        if (blocked) withdraw.add(p);
    }

    private boolean gather(ServerPlayer p, Load load, LivingEntity next) {
        if (load.ids.contains(next.getUUID())) return true;
        if (!enemy(p, next)) return false;
        // A body thrown into this lane is a collision target during its fall.
        if (next instanceof Mob fallen
                && !WeaponSession.fixed(fallen)
                && p.level().getGameTime() - launched.getOrDefault(fallen, -100L) < 55) {
            impact(p, load, fallen, load.ids.isEmpty());
            withdraw.add(p);
            return false;
        }
        if (!(next instanceof Mob m)
                || WeaponSession.fixed(m)
                || load.ids.size() >= tuning.get(p).capacity) {
            impact(p, load, next, true);
            return false;
        }
        if (!WeaponSession.of(p).hold(m, 3, 0)) return false;
        Carry.fold(p, m, load.ids.size());
        load.ids.add(m.getUUID());
        return true;
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        if (run.node().endsWith("_drive")
                || run.node().endsWith("_plant")
                || run.node().equals("release"))
            return Resolution.MISS; // The ordered sweep below owns the entire load.
        if (singlePoint(run) && stamped.contains(p)) return Resolution.MISS;
        return Resolution.NORMAL;
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        Load load = loads.get(p);
        if (load == null || load.done) return;
        long now = p.server.getTickCount();
        if (WeaponRule.held(p) != this
                || WeaponSession.staggered(p)
                || p.isInWater()
                || p.level().noCollision(p, p.getBoundingBox().move(0, -.15, 0))
                || spill(load.heading, p.getYRot())) {
            clear(p);
            return;
        }
        if (now - load.plant >= 5) {
            load.plant = now;
            load.heading = p.getYRot();
        }
        load.samples.addLast(p.position());
        if (load.samples.size() > 6) load.samples.removeFirst();
        boolean special = run.node().equals("release");
        double t = run.part().from() + run.tick(now);
        // Start the sweep when the point reverses into the second stride.
        if (t < (special ? 8 : 18)) return;
        var stand = Engine.standing(p).orElseThrow().at(p.position());
        Vec3 dir = Vec3.directionFromRotation(0, (float) stand.yaw());
        Vec3 tip = run.world("tip", Vec3.ZERO, stand, now);
        // Sweep the entering shaft on the first stride, including opponents inside the point.
        Vec3 from = load.tip == null ? tip.subtract(dir.scale(special ? .23 : 2.25)) : load.tip;
        load.tip = tip;
        var wall =
                p.level()
                        .clip(
                                new net.minecraft.world.level.ClipContext(
                                        p.getEyePosition(),
                                        tip,
                                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                                        p));
        if (wall.getType() == HitResult.Type.BLOCK) {
            impact(p, load, null, true);
            return;
        }
        var session = WeaponSession.of(p);
        load.ids.removeIf(id -> {
            Mob m = mob(p, id);
            if (m == null) return true;
            if (enemy(p, m) && !WeaponSession.fixed(m) && session.hold(m, 3, 0)) return false;
            session.release(m);
            return true;
        });
        // A caught blow can launch from inside ordinary tip range. Spend only
        // against its source and only on the forward shaft.
        if (special && load.ids.isEmpty() && WeaponActions.guarding(p)) {
            // A melee attacker can be inside the bell by release. Sweep
            // from the ribs, including the initial overlap at the stock.
            Vec3 stock = new Vec3(p.getX(), tip.y, p.getZ());
            for (var e :
                    p.level()
                            .getEntitiesOfClass(
                                    LivingEntity.class, new AABB(stock, tip).inflate(.1))) {
                AABB bounds = e.getBoundingBox().inflate(.09);
                if (!enemy(p, e) || (!bounds.contains(stock) && bounds.clip(stock, tip).isEmpty()))
                    continue;
                if (WeaponActions.counter(p, e.getUUID())) {
                    load.counter = true;
                    gather(p, load, e);
                    if (load.done) return;
                    break;
                }
            }
        }
        if (load.ids.isEmpty() || !special && t <= 22) {
            var candidates =
                    p.level()
                            .getEntitiesOfClass(
                                    LivingEntity.class,
                                    new AABB(from, tip).inflate(.28),
                                    e ->
                                            !load.ids.contains(e.getUUID())
                                                    && enemy(p, e)
                                                    && (e.getBoundingBox()
                                                                    .inflate(special ? .09 : .26)
                                                                    .contains(tip)
                                                            || e.getBoundingBox()
                                                                    .inflate(special ? .09 : .26)
                                                                    .clip(from, tip)
                                                                    .isPresent()));
            candidates.sort(
                    Comparator.comparingDouble((LivingEntity e) -> e.distanceToSqr(p))
                            .thenComparingInt(Entity::getId));
            for (var candidate : candidates) {
                if (load.done || !gather(p, load, candidate) || special) break;
            }
        }
        if (load.done) return;
        for (int i = load.ids.size() - 1; i >= 0; i--) {
            Mob m = mob(p, load.ids.get(i));
            if (m == null) continue;
            var goal = tip.add(dir.scale(.4 + tuning.get(p).pitch * i));
            var hit = session.drive(m, new Vec3(goal.x, m.getY(), goal.z), 1.15, 0, 0);
            // Publish each collision-checked advance, even between normal mob updates.
            if (hit.travel().lengthSqr() > 0) m.hasImpulse = true;
            if (hit.wall()) {
                impact(p, load, null, true);
                return;
            }
            if (hit.other() != null) {
                if (!gather(p, load, hit.other())) {
                    clear(p);
                    return;
                }
                if (session.hold(m, 3, 0)) Carry.fold(p, m, i);
            }
        }
        if (t >= (special ? 68 : 42)) impact(p, load, null, false);
    }
}
