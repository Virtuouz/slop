package io.github.virtuouz.slop.combat.impl.weapon.glaive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.weapon.Head;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Direction and timing are graph links. A link is only a request until the pole finds support. */
public final class Glaive implements WeaponRule {
    record Tuning(double reach, int recovery, int cooldown) {}

    private final WeaponSettings<Tuning> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.doubleRange(.1, 3)
                                                    .fieldOf("reach")
                                                    .forGetter(Tuning::reach),
                                            Codec.intRange(1, 100)
                                                    .fieldOf("recovery")
                                                    .forGetter(Tuning::recovery),
                                            Codec.intRange(1, 100)
                                                    .fieldOf("cooldown")
                                                    .forGetter(Tuning::cooldown))
                                    .apply(i, Tuning::new)));

    record Plant(int tick, int release, boolean body) {}

    static Plant plant(String key) {
        if (loading(key)) return new Plant(16, 51, false);
        if (key.startsWith("rush_") || key.startsWith("spring_")) return new Plant(51, 58, false);
        if (key.endsWith("_launch") || key.equals("floor_2")) return new Plant(32, 38, false);
        return switch (key) {
            case "main_2" -> new Plant(50, 56, false);
            case "short", "relay_2" -> new Plant(50, 56, true);
            case "relay_3" -> new Plant(65, 71, true);
            case "relay_4" -> new Plant(82, 88, true);
            case "climb_2" -> new Plant(49, 55, true);
            case "climb_3" -> new Plant(66, 72, true);
            case "climb_4" -> new Plant(83, 89, true);
            case "jump" -> new Plant(6, 12, false);
            case "into_jump" -> new Plant(24, 30, false);
            case "sprint" -> new Plant(12, 19, false);
            case "into_sprint" -> new Plant(44, 51, false);
            case "signature" -> new Plant(7, 14, false);
            case "special", "special_front" -> new Plant(51, 58, false);
            case "release_special", "release_special_front" -> new Plant(48, 58, false);
            default -> null;
        };
    }

    static final class State {
        long ready, free;
        boolean falling, airborne, released;
        String exit;
        int errors;

        void press(PressResult result) {
            if (result == PressResult.DISCARDED && ++errors >= 2) exit = "catch";
        }

        Head.Contact brace;

        // Losing the action always clears a pending contact. Penalties survive
        // changing grips, but never cross death or disconnect.
        boolean retire(long tick, boolean alive, boolean equipped, boolean running) {
            if (!running || !equipped || !alive) brace = null;
            return !alive || (!running || !equipped) && !blocked(tick, true);
        }

        void charge(String node, double elapsed, double keyUp) {
            if (brace == null || exit != null || elapsed < 2) return;
            if (elapsed >= 37 || Double.isFinite(keyUp)) {
                exit = node + "_" + level(Math.min(keyUp, elapsed));
            }
        }

        void miss() {
            falling = true;
            brace = null;
        }

        void land(long tick, boolean grounded, int recovery) {
            if (falling && grounded) {
                free = tick + recovery;
                falling = false;
            }
        }

        boolean blocked(long tick, boolean special) {
            return falling || tick < free || special && tick < ready;
        }
    }

    private final Map<ServerPlayer, State> states = new WeakHashMap<>();

    public interface Client {
        void install();
    }

    public static boolean replant(String key) {
        return key.equals("floor_2") || key.equals("main_2");
    }

    public static boolean loading(String key) {
        return key.equals("spring") || key.equals("rush");
    }

    static int level(double elapsed) {
        return Math.clamp((int) elapsed - 2, 0, 15);
    }

    public Glaive() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType()
                == net.fabricmc.api.EnvType.CLIENT) {
            java.util.ServiceLoader.load(Client.class, Glaive.class.getClassLoader())
                    .forEach(Client::install);
        }
        // The miss ends the engine run before touchdown. Measure the exposed second
        // from real floor contact even if the player does not try another attack.
        ServerTickEvents.END_SERVER_TICK.register(server ->
                states.entrySet()
                        .removeIf(entry -> {
                            var owner = entry.getKey();
                            var state = entry.getValue();
                            if (owner.server != server) return false;
                            boolean alive = owner.isAlive() && !owner.isRemoved();
                            if (alive && state.falling)
                                state.land(
                                        server.getTickCount(),
                                        owner.onGround() || owner.isInWater(),
                                        settings.get(owner).recovery);
                            return state.retire(
                                    server.getTickCount(),
                                    alive,
                                    WeaponRule.held(owner) == this,
                                    Engine.of(owner).isPresent());
                        }));
    }

    @Override
    public String kind() {
        return "slop_combat:glaive";
    }

    @Override
    public void entered(ServerPlayer player, Run run) {
        State state = states.computeIfAbsent(player, p -> new State());
        state.errors = 0;
        state.released = false;
        state.airborne = !player.onGround();
        state.exit = null;
        if (run.node().equals("catch")) {
            state.brace = null;
            return;
        }
        boolean releasing = run.node().startsWith("spring_") || run.node().startsWith("rush_");
        if (!releasing) state.brace = null;
        if (state.blocked(player.server.getTickCount(), run.node().startsWith("special"))) {
            Engine.stop(player);
        }
    }

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        if (current == null || plant(current.node()) == null && current.part().links().isEmpty())
            return;
        State state = states.get(player);
        if (state != null) state.press(result);
    }

    static String redirectAt(State state, String node, double tick) {
        if (state == null) return null;
        // An impatient input spends the opening cut, but loses the follow-up.
        if (state.errors >= 2
                && (node.equals("main") || node.equals("relay") || node.equals("climb"))
                && tick < 10) return null;
        return state.exit;
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        State state = states.get(player);
        return redirectAt(state, run.node(), run.tick(player.server.getTickCount()));
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        State state = states.get(player);
        if (state != null) state.brace = null;
    }

    static double rake(
            State state,
            String key,
            double tick,
            boolean grounded,
            boolean high,
            boolean behind,
            boolean boss) {
        var support = plant(key);
        if (support == null
                || state == null
                || !state.released
                || state.exit != null
                || grounded
                || !(high || behind)
                || tick <= support.release) return 1;
        // Only the steered pass across a boss can earn the concentrated cut.
        if (!boss) return 1.95;
        return key.equals("climb_drive_launch") ? 1.35 : 1.1;
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        var toward = player.position().subtract(victim.position()).multiply(1, 0, 1);
        double factor =
                rake(
                        states.get(player),
                        run.node(),
                        run.part().from() + run.tick(player.server.getTickCount()),
                        player.onGround(),
                        player.getY() > victim.getY() + .55,
                        victim.getLookAngle().dot(toward) < 0,
                        victim instanceof LivingEntity body && Harm.isBoss(body));
        if (factor == 1) return Resolution.NORMAL;
        var cut =
                new Graph.Blow(
                        blow.id(),
                        blow.at(),
                        blow.track(),
                        blow.edge(),
                        blow.radius(),
                        blow.damage() * factor,
                        blow.stagger(),
                        blow.interrupts(),
                        blow.cue(),
                        blow.contact(),
                        blow.impact(),
                        blow.swing());
        return PlayerStrikes.strike(player, run, cut, contact, victim)
                ? Resolution.STORED
                : Resolution.MISS;
    }

    static boolean supports(boolean climb, boolean boss, double relativeHeight) {
        return climb ? boss : relativeHeight >= .65;
    }

    private Head.Contact probe(ServerPlayer player, Run run, Plant plant) {
        var p = run.plan().track(run.node(), "main").at(plant.tick).place();
        if (run.ask().mirrored()) p.x = -p.x;
        var stand =
                Engine.standing(player).orElse(new Stand(player.position(), player.getYRot(), 0));
        var point = stand.world(p, 0, 0);
        if (!player.level().getFluidState(BlockPos.containing(point)).isEmpty()) return null;
        var brace = Head.trace(player, point.add(0, .5, 0), point.add(0, -.5, 0), 0);
        if (!plant.body && !brace.hit()) {
            // A lip or wall can take the pole only at the visible end.
            // Never pull the body across a gap to reach a nearby surface.
            var across = point.subtract(player.position()).multiply(1, 0, 1).normalize().scale(.02);
            if (across.lengthSqr() > 0) {
                brace = Head.trace(player, point.subtract(across), point.add(across), 0);
            }
        }
        if (!brace.hit() || plant.body != (brace.body() != null)) return null;
        if (plant.body) {
            var body = brace.body();
            if (!supports(
                    run.node().startsWith("climb"),
                    Harm.isBoss(body),
                    (brace.point().y - body.getY()) / body.getBbHeight())) return null;
        }
        return brace;
    }

    private static void knock(ServerPlayer player, Head.Contact brace) {
        if (brace.block() == null) return;
        var level = player.serverLevel();
        var material = level.getBlockState(brace.block());
        var at = brace.point();
        level.playSound(
                null,
                at.x,
                at.y,
                at.z,
                material.getSoundType().getHitSound(),
                SoundSource.PLAYERS,
                .7F,
                .72F);
        level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, material),
                at.x,
                at.y + .025,
                at.z,
                6,
                .06,
                .015,
                .06,
                .04);
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        State state = states.computeIfAbsent(player, p -> new State());
        Plant plant = plant(run.node());
        if (plant == null) return;
        long now = player.server.getTickCount();
        double tick = run.part().from() + run.tick(now);
        if (state.exit != null || tick < plant.tick) return;
        if (!player.onGround()) state.airborne = true;
        if (state.airborne
                && player.onGround()
                && tick > plant.release
                && !player.level().noCollision(player, player.getBoundingBox().move(0, -.05, 0))
                && run.part().stride().height(run.tick(now)) > .18) {
            state.exit = "catch";
            return;
        }
        if (player.isInWater()) {
            Engine.stop(player);
            return;
        }
        if (tick > plant.release) {
            state.brace = null;
            return;
        }
        var tuning = settings.get(player);
        boolean planting = state.brace == null;
        if (planting) state.brace = probe(player, run, plant);
        // Step.lift already drives both sides. Preserve velocity and the prior network flag
        // so validating the brace does not apply a second launch or cancel the step as a shove.
        boolean dirty = player.hurtMarked;
        boolean valid =
                state.brace != null
                        && Head.vault(
                                player, state.brace, tuning.reach, player.getDeltaMovement(), 0);
        player.hurtMarked = dirty;
        if (valid && tick >= plant.release) state.released = true;
        if (valid && planting) knock(player, state.brace);
        if (valid && loading(run.node())) {
            double elapsed = now - run.start();
            double up = io.github.virtuouz.slop.combat.impl.move.engine.GlaiveRelease.at(player);
            if (elapsed == 17)
                player.serverLevel()
                        .playSound(
                                null,
                                player.blockPosition(),
                                net.minecraft.sounds.SoundEvents.WOODEN_DOOR_OPEN,
                                SoundSource.PLAYERS,
                                .32F,
                                .58F);
            state.charge(run.node(), elapsed, up - run.start());
            return;
        }
        if (!valid) {
            if (plant.body || run.node().equals("main_2") || state.airborne) {
                state.miss();
                state.exit = "catch";
            } else {
                state.exit = "plain_jump";
            }
        } else if (run.node().startsWith("release_") && tick >= 51 && state.ready <= now) {
            state.ready = now + tuning.cooldown;
        }
    }
}
