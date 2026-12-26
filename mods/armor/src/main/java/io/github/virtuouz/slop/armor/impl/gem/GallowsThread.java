package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sneaking and the skill key pull its owner to the block they look at. A hit on the way cuts the
 * thread.
 *
 * @param range how far away the block can be
 * @param seconds how long the way takes at most
 * @param rest seconds until the next one
 */
public record GallowsThread(double range, double seconds, double rest) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("gallows_thread");
    static final MapCodec<GallowsThread> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(GallowsThread::range),
                                    DataCodecs.number("seconds", 0.1, 5)
                                            .fieldOf("seconds")
                                            .forGetter(GallowsThread::seconds),
                                    DataCodecs.number("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(GallowsThread::rest))
                            .apply(i, GallowsThread::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0x7E4FA8;

    private static final double SLOWEST = 0.6;
    // This close there is nothing left to pull.
    private static final double THERE = 1.4;
    private static final double LIFT = 0.36;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, ArmorGems.skillKey(), GemSigns.text(range)),
                GemSigns.line(ID, 2),
                GemSigns.line(ID, 3, GemSigns.text(rest)));
    }

    @Override
    public boolean sneakSkill() {
        return true;
    }

    public static boolean pulls(ServerPlayer player) {
        return GemState.known(player) && GemState.of(player).thread != null;
    }

    @Override
    public void skill(GemContext gem) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        int now = player.server.getTickCount();
        if (state.thread != null) {
            return;
        }
        if (now < state.threadAgain) {
            GemSigns.resting(player, ID, state.threadAgain);
            return;
        }
        if (Held.is(player) || !Air.unaided(player) && !player.isInWater()) {
            GemSigns.message(player, ID, "not_now");
            return;
        }
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit =
                player.serverLevel()
                        .clip(
                                new ClipContext(
                                        eye,
                                        eye.add(player.getLookAngle().scale(range)),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        player));
        if (hit.getType() == HitResult.Type.MISS
                || !player.serverLevel().getWorldBorder().isWithinBounds(hit.getBlockPos())) {
            GemSigns.message(player, ID, "nothing");
            return;
        }
        double far = middle(player).distanceTo(hit.getLocation());
        if (far <= THERE) {
            GemSigns.message(player, ID, "near");
            return;
        }
        state.cling.end();
        state.thread = hit.getLocation();
        state.threadUntil = now + Math.max(1, GemSigns.ticks(seconds));
        // Slow at the start, so it needs a little less than the time it has.
        state.threadSpeed = Math.max(SLOWEST, far / Math.max(1, GemSigns.ticks(seconds) * 0.75));
        state.threadAgain = now + GemSigns.ticks(rest);
        draw(player, state.thread);
        GemSigns.sound(player, SoundEvents.CROSSBOW_SHOOT, 0.8F, 0.6F);
        GemSigns.message(player, ID, "pulls");
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        ServerPlayer player = gem.owner();
        GemState state = GemState.of(player);
        if (state.thread != null && amount > 0 && GemSigns.isHit(source)) {
            end(player, state);
            GemSigns.sound(player, SoundEvents.LEASH_KNOT_BREAK, 1, 0.8F);
            GemSigns.message(player, ID, "cut");
        }
        return amount;
    }

    static void tick(ServerPlayer player, GemState state) {
        if (state.thread == null) {
            return;
        }
        if (!player.isAlive()
                || player.server.getTickCount() >= state.threadUntil
                || Held.is(player)
                || !Air.unaided(player) && !player.isInWater()) {
            end(player, state);
            return;
        }
        Vec3 way = state.thread.subtract(middle(player));
        if (way.length() <= THERE) {
            // Up onto the edge it hung from.
            end(player, state);
            move(player, new Vec3(way.x, 0, way.z).normalize().scale(0.25).add(0, LIFT, 0));
            return;
        }
        player.resetFallDistance();
        move(player, way.normalize().scale(state.threadSpeed));
        draw(player, state.thread);
    }

    private static void end(ServerPlayer player, GemState state) {
        state.thread = null;
        move(player, player.getDeltaMovement().scale(0.4));
    }

    private static Vec3 middle(ServerPlayer player) {
        return player.position().add(0, player.getBbHeight() / 2, 0);
    }

    /** The player's own game moves them, by the usual rules: walls and closed arenas stop them. */
    private static void move(ServerPlayer player, Vec3 by) {
        player.setDeltaMovement(by);
        player.hurtMarked = true;
    }

    private static void draw(ServerPlayer player, Vec3 to) {
        Effects.line(
                player.serverLevel(),
                GemSigns.dust(COLOR, 0.7F),
                middle(player).add(0, 0.3, 0),
                to,
                0.3);
    }
}
