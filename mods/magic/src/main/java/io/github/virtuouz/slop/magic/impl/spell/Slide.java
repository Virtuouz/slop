package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The caster slides over the ground, the way they walk or else look. Like a roll, but it protects
 * from nothing. It ends at walls and edges, and in the air it waits for the ground.
 */
record Slide(double blocks) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("slide");

    static final MapCodec<Slide> CODEC =
            DataCodecs.number("blocks", 0.5, 16).fieldOf("blocks").xmap(Slide::new, Slide::blocks);

    /** In blocks a tick. */
    private static final double SPEED = 1;

    /** Slower than this is standing. */
    private static final double WALKS = 0.03;

    private static final int WAITS = 12;

    /** Without any fall at all the player's game thinks they left the ground. */
    private static final double DOWN = -0.08;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        if (!cast.caster().isPassenger() && !cast.caster().isFallFlying()) {
            Vec3 walk = cast.caster().getKnownMovement().multiply(1, 0, 1);
            Vec3 way = walk.length() > WALKS ? walk.normalize() : cast.ahead();
            int ticks = (int) Math.ceil(cast.grown().of(Grows.RANGE, blocks) / SPEED);
            Spells.start(
                    cast,
                    new Sliding(
                            cast.caster(),
                            way.scale(cast.grown().of(Grows.RANGE, blocks) / ticks),
                            ticks));
        }
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.RANGE);
    }

    private static final class Sliding implements Running {
        final ServerPlayer player;
        final Vec3 step;
        int left;
        int waits = WAITS;
        boolean started;

        Sliding(ServerPlayer player, Vec3 step, int left) {
            this.player = player;
            this.step = step;
            this.left = left;
        }

        @Override
        public boolean tick() {
            if (player.isPassenger() || Held.is(player)) {
                return false;
            }
            if (!player.onGround() && !started) {
                return waits-- > 0;
            }
            started = true;
            // The player's own game does the running. The last message stops it, or they would
            // slide on.
            boolean runs = left-- > 0 && player.onGround();
            player.setDeltaMovement((runs ? step : Vec3.ZERO).add(0, DOWN, 0));
            player.hurtMarked = true;
            return runs;
        }
    }
}
