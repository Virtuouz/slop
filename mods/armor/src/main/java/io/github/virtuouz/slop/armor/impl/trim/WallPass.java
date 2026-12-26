package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Whoever sneaks and presses against a wall slips through it. Where to and whether at all is {@link
 * Passage}'s business; this is about when.
 *
 * @param blocks how thick the wall may be
 * @param rest seconds until the next time
 * @param press seconds of pressing it takes
 */
public record WallPass(List<Double> blocks, List<Double> rest, double press) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("pass_walls");
    static final MapCodec<WallPass> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("blocks", 1, 16)
                                            .fieldOf("blocks")
                                            .forGetter(WallPass::blocks),
                                    TrimRules.steps("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(WallPass::rest),
                                    DataCodecs.number("press", 0.1, 60)
                                            .optionalFieldOf("press", 1.0)
                                            .forGetter(WallPass::press))
                            .apply(i, WallPass::new));

    // Further than this in a tick is walking along the wall, squared.
    private static final double STILL = 0.02 * 0.02;
    private static final DustParticleOptions PALE =
            new DustParticleOptions(new Vector3f(0.72F, 0.80F, 0.88F), 0.7F);
    // Half of a body's outline, as sideways and up. The other half mirrors it. A little larger than
    // the body, or whoever stands behind the player would see nothing of it.
    private static final double HEIGHT = 2.05;
    private static final double[][] BODY = {
        {0, HEIGHT},
        {0.4, HEIGHT},
        {0.4, 1.55},
        {0.66, 1.55},
        {0.66, 0.6},
        {0.42, 0.6},
        {0.42, 0}
    };

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    /** Somebody pressing against a wall, as their game says. */
    private static final class State {
        private Direction to;
        private Vec3 at;
        private int ticks;
        // After an answer, good or bad, they have to let go once. So nothing is asked again and
        // again, least of all other mods.
        private boolean done;
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, RuleText.number(blocks, step), RuleText.number(rest, step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    /** What the player's game says: whether they walk against a wall while sneaking. */
    static void press(ServerPlayer player, boolean pressing) {
        if (!pressing) {
            STATES.remove(player);
        } else if (Trims.rule(player, WallPass.class).isPresent()) {
            STATES.putIfAbsent(player, new State());
        }
    }

    static void tick(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null || state.done) {
            return;
        }
        var pass = Trims.rule(player, WallPass.class);
        Direction to = Direction.fromYRot(player.getYRot());
        if (pass.isEmpty()
                || !player.isAlive()
                || player.isSpectator()
                || !player.isShiftKeyDown()
                || !player.onGround()
                || player.isPassenger()
                || Held.is(player)
                || !Passage.touches(player, to)) {
            state.ticks = 0;
            return;
        }
        if (to != state.to || player.position().distanceToSqr(state.at) > STILL) {
            state.to = to;
            state.at = player.position();
            state.ticks = 0;
        }
        WallPass rule = pass.get().rule();
        int step = pass.get().step();
        state.ticks++;
        if (state.ticks == 1) {
            // Said at once, not after a second of pressing for nothing.
            int rests = Marks.left(player, ID, rule.rest.get(step - 1));
            if (rests > 0) {
                state.done = true;
                say(player, "rests", (rests + 19) / 20);
                return;
            }
        }
        int needed = Math.max(1, (int) Math.round(rule.press * 20));
        pressing(player, to, Math.min(1, state.ticks / (double) needed));
        if (state.ticks >= needed) {
            state.done = true;
            go(player, to, (int) Math.floor(rule.blocks.get(step - 1)));
        }
    }

    private static void go(ServerPlayer player, Direction to, int blocks) {
        Passage way = Passage.find(player, to, blocks).orElse(null);
        if (way == null) {
            say(player, "thick", blocks);
            return;
        }
        Vec3 from = player.position();
        if (!MayMove.ask(new MayMove.Request(player, ID, Optional.of(way.to())))) {
            return;
        }
        if (!way.allowed(player)) {
            say(player, "refused");
            return;
        }
        // Somebody who was asked may have changed something, or taken the player elsewhere.
        if (!player.isAlive()
                || !player.position().equals(from)
                || !way.equals(Passage.find(player, to, blocks).orElse(null))) {
            return;
        }
        Marks.set(player, ID);
        through(player, from, way, to);
        player.connection.teleport(
                way.to().x, way.to().y, way.to().z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
    }

    private static void say(ServerPlayer player, String what, Object... values) {
        player.displayClientMessage(
                Component.translatable("trim.slop_armor.pass_walls." + what, values)
                        .withStyle(ChatFormatting.GRAY),
                true);
    }

    // How it looks

    /** The wearer's outline comes up in the wall, from the feet to the head. */
    private static void pressing(ServerPlayer player, Direction to, double done) {
        ServerLevel level = player.serverLevel();
        if (player.tickCount % 2 == 0) {
            outline(level, Passage.face(player, to), to, HEIGHT * done);
        }
        if (player.tickCount % 5 == 0) {
            level.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.SOUL_ESCAPE.value(),
                    SoundSource.PLAYERS,
                    0.5F,
                    0.6F + 0.4F * (float) done);
        }
    }

    private static void outline(ServerLevel level, Vec3 feet, Direction to, double upTo) {
        Vec3 aside = Vec3.atLowerCornerOf(to.getClockWise().getNormal());
        for (int i = 1; i < BODY.length; i++) {
            double[] a = BODY[i - 1];
            double[] b = BODY[i];
            double top = Math.min(upTo, a[1]);
            if (b[1] > upTo) {
                continue;
            }
            for (int side = -1; side <= 1; side += 2) {
                Effects.line(
                        level,
                        PALE,
                        feet.add(aside.scale(side * a[0])).add(0, top, 0),
                        feet.add(aside.scale(side * b[0])).add(0, b[1], 0),
                        0.13);
            }
        }
    }

    private static void through(ServerPlayer player, Vec3 from, Passage way, Direction to) {
        ServerLevel level = player.serverLevel();
        Vec3 along = Vec3.atLowerCornerOf(to.getNormal());
        outline(level, Passage.face(player, to), to, HEIGHT);
        // What is left behind is drawn into the wall.
        for (int i = 0; i < 14; i++) {
            Vec3 at =
                    from.add(
                            level.random.nextGaussian() * 0.2,
                            0.2 + level.random.nextDouble() * 1.5,
                            level.random.nextGaussian() * 0.2);
            Effects.fling(level, ParticleTypes.SOUL, at, along.scale(0.12));
        }
        // On the other side the outline stands on the wall, and dust falls out of it.
        Vec3 out = way.exit(to);
        outline(level, out, to, HEIGHT);
        BlockPos wall = way.wall().getLast();
        Effects.cloud(
                level,
                new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(wall)),
                out.add(0, 0.9, 0),
                20,
                new Vec3(0.25, 0.5, 0.25),
                0.05);
        Effects.cloud(
                level,
                ParticleTypes.SCULK_SOUL,
                out.add(along.scale(0.4)).add(0, 0.8, 0),
                6,
                new Vec3(0.2, 0.4, 0.2),
                0.02);
        for (Vec3 at : List.of(from, way.to())) {
            level.playSound(
                    null,
                    at.x,
                    at.y,
                    at.z,
                    SoundEvents.VEX_CHARGE,
                    SoundSource.PLAYERS,
                    0.6F,
                    0.55F);
        }
    }
}
