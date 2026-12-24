package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.weapons.api.gem.GemBehavior;
import io.github.virtuouz.slop.weapons.api.gem.GemContext;
import io.github.virtuouz.slop.weapons.impl.data.DataCodecs;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The skill key leaves a shade where the player stands, and again takes them back to it.
 *
 * <p>The shade and the rest after it belong to the player, so swapping weapons resets neither.
 *
 * @param seconds how long the shade stays
 * @param range how far away it can be taken back from, in blocks
 * @param rest seconds until the next shade
 */
public record Shade(double seconds, double range, double rest) implements GemBehavior {
    static final ResourceLocation ID = GemTypes.id("left_behind_shade");
    static final MapCodec<Shade> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.5, 120)
                                            .fieldOf("seconds")
                                            .forGetter(Shade::seconds),
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(Shade::range),
                                    DataCodecs.number("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(Shade::rest))
                            .apply(i, Shade::new));

    /**
     * A shade that waits, or else the rest that runs.
     *
     * @param world the dimension it was left in
     * @param left ticks until it fades
     * @param rest ticks of rest once it is gone
     */
    public record State(Optional<ResourceLocation> world, Vec3 at, int left, int rest) {
        static final Codec<State> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("world")
                                                .forGetter(State::world),
                                        Vec3.CODEC.fieldOf("at").forGetter(State::at),
                                        Codec.INT.fieldOf("left").forGetter(State::left),
                                        Codec.INT.fieldOf("rest").forGetter(State::rest))
                                .apply(i, State::new));

        static State resting(int ticks) {
            return new State(Optional.empty(), Vec3.ZERO, 0, ticks);
        }
    }

    // Lower than this under the feet and it isn't ground.
    private static final double GROUND = 0.05;
    private static final int REDRAW = 10;

    private static AttachmentType<State> state;

    static void register() {
        state = AttachmentRegistry.createPersistent(ID, State.CODEC);
    }

    /** The shade or rest of the player, if there is one. */
    public static Optional<State> state(ServerPlayer player) {
        return Optional.ofNullable(player.getAttached(state));
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public List<Component> describe() {
        return List.of(
                Component.translatable(
                        "gem.slop_weapons.left_behind_shade.1",
                        Component.keybind("key.slop_weapons.skill")),
                Component.translatable(
                        "gem.slop_weapons.left_behind_shade.2",
                        BloodDebt.text(seconds),
                        BloodDebt.text(range)),
                Component.translatable(
                        "gem.slop_weapons.left_behind_shade.3", BloodDebt.text(rest)));
    }

    @Override
    public void skill(GemContext gem) {
        ServerPlayer player = gem.owner();
        State now = player.getAttached(state);
        if (now == null) {
            leave(player);
        } else if (now.world().isPresent()) {
            back(player, now);
        } else {
            message(player, "resting", Mth.ceil(now.rest() / 20.0F));
        }
    }

    private void leave(ServerPlayer player) {
        // Only from ground they really stood on, or coming back would be a way up.
        if (!player.onGround() || player.isPassenger() || player.isSleeping()) {
            message(player, "no_ground");
            return;
        }
        ServerLevel level = player.serverLevel();
        player.setAttached(
                state,
                new State(
                        Optional.of(level.dimension().location()),
                        player.position(),
                        Math.max(1, (int) Math.round(seconds * 20)),
                        (int) Math.round(rest * 20)));
        draw(level, player.position());
        GemParticles.burst(level, player.position(), 12);
        sound(level, player.position(), SoundEvents.SOUL_ESCAPE.value(), 2, 0.7F);
        message(player, "left", BloodDebt.text(seconds));
    }

    /** Takes the player back, or says why not and keeps the shade. */
    private void back(ServerPlayer player, State shade) {
        ServerLevel level = player.serverLevel();
        Vec3 at = shade.at();
        String refusal = null;
        if (!level.dimension().location().equals(shade.world().orElseThrow())) {
            refusal = "other_world";
        } else if (player.position().distanceTo(at) > range) {
            refusal = "too_far";
        } else if (player.isPassenger() || player.isSleeping()) {
            refusal = "not_now";
        } else if (!isFree(player, at)) {
            refusal = "blocked";
        } else if (!hasGround(player, at)) {
            refusal = "no_floor";
        }
        if (refusal != null) {
            message(player, refusal);
            return;
        }
        Vec3 from = player.position();
        GemParticles.burst(level, from, 20);
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        GemParticles.burst(level, at, 20);
        sound(level, at, SoundEvents.ENDERMAN_TELEPORT, 1, 0.5F);
        rest(player, shade.rest());
    }

    private static AABB box(ServerPlayer player, Vec3 at) {
        return player.getDimensions(player.getPose()).makeBoundingBox(at).deflate(1e-7);
    }

    private static boolean isFree(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.serverLevel();
        AABB box = box(player, at);
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(player, box);
    }

    private static boolean hasGround(ServerPlayer player, Vec3 at) {
        AABB box = box(player, at);
        AABB below = new AABB(box.minX, at.y - GROUND, box.minZ, box.maxX, at.y - 1e-7, box.maxZ);
        return player.serverLevel().getBlockCollisions(player, below).iterator().hasNext();
    }

    private static void rest(ServerPlayer player, int ticks) {
        if (ticks > 0) {
            player.setAttached(state, State.resting(ticks));
        } else {
            player.removeAttached(state);
        }
    }

    static void tick(ServerPlayer player) {
        State now = player.getAttached(state);
        if (now == null || !player.isAlive()) {
            return;
        }
        if (now.world().isEmpty()) {
            rest(player, now.rest() - 1);
            return;
        }
        int left = now.left() - 1;
        if (left <= 0) {
            message(player, "faded");
            rest(player, now.rest());
            return;
        }
        player.setAttached(state, new State(now.world(), now.at(), left, now.rest()));
        ServerLevel level = player.serverLevel();
        if (left % REDRAW == 0 && level.dimension().location().equals(now.world().get())) {
            draw(level, now.at());
        }
    }

    /** The figure lives a little longer than until it is drawn again. */
    private static void draw(ServerLevel level, Vec3 at) {
        level.sendParticles(GemParticles.SHADE, at.x, at.y + 1, at.z, 0, 0, 0, 0, 0);
        level.sendParticles(GemParticles.SHADE_WISP, at.x, at.y + 0.2, at.z, 3, 0.3, 0.1, 0.3, 0);
    }

    private static void sound(
            ServerLevel level,
            Vec3 at,
            net.minecraft.sounds.SoundEvent sound,
            float volume,
            float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void message(ServerPlayer player, String key, Object... values) {
        player.displayClientMessage(
                Component.translatable("gem.slop_weapons.left_behind_shade." + key, values), true);
    }
}
