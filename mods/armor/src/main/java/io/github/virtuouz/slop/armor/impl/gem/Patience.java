package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * Sneaking against a wall in the air holds its owner there, and a jump takes them off it.
 *
 * @param seconds how long they can cling until they stand again; one hold takes at least a second
 *     of it
 * @param up how fast a jump off the wall goes up, in blocks a tick
 * @param away how fast it goes away from the wall
 */
public record Patience(double seconds, double up, double away) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("spiders_patience");
    static final MapCodec<Patience> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 1, 60)
                                            .fieldOf("seconds")
                                            .forGetter(Patience::seconds),
                                    DataCodecs.number("up", 0, 2)
                                            .fieldOf("up")
                                            .forGetter(Patience::up),
                                    DataCodecs.number("away", 0, 2)
                                            .fieldOf("away")
                                            .forGetter(Patience::away))
                            .apply(i, Patience::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0xA8660F;

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.text(seconds)),
                GemSigns.line(ID, 2),
                GemSigns.line(ID, 3));
    }

    /** The ticks they can cling. */
    public int most() {
        return GemSigns.ticks(seconds);
    }

    public static boolean clinging(ServerPlayer player) {
        return GemState.known(player) && GemState.of(player).cling.clinging();
    }

    /** The player's game says that it took hold. */
    public static boolean cling(ServerPlayer player) {
        Patience gem = ArmorGems.active(player, Patience.class).orElse(null);
        GemState state = GemState.of(player);
        if (gem == null
                || Held.is(player)
                || !Air.free(player)
                || Air.awayFromWall(player) == null
                || !state.cling.start(gem.most())) {
            return false;
        }
        state.thread = null;
        player.resetFallDistance();
        GemSigns.around(player, player, COLOR, 8);
        GemSigns.sound(player, SoundEvents.SPIDER_STEP, 1, 0.7F);
        return true;
    }

    /** They let go or jumped off. */
    public static void letGo(ServerPlayer player) {
        GemState state = GemState.of(player);
        if (state.cling.clinging()) {
            state.cling.end();
            GemSigns.sound(player, SoundEvents.SPIDER_STEP, 0.7F, 1.1F);
        }
    }

    static void tick(ServerPlayer player, GemState state, Patience gem) {
        if (state.cling.clinging()) {
            boolean holds =
                    gem != null
                            && player.isShiftKeyDown()
                            && !Held.is(player)
                            && Air.free(player)
                            && Air.awayFromWall(player) != null
                            && state.cling.hold(gem.most());
            if (holds) {
                player.resetFallDistance();
                if (player.tickCount % 10 == 0) {
                    GemSigns.around(player, player, COLOR, 2);
                }
            } else {
                letGo(player);
            }
        }
        if (player.onGround() || !Air.unaided(player)) {
            state.cling.land();
        }
    }
}
