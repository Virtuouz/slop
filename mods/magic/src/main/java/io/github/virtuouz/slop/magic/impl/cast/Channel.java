package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.Spells;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A spell that occupies the casting hand and follows the player's aim. */
public final class Channel implements Running {
    private static final ResourceLocation SLOW = SlopMagic.id("channel");
    private final ServerPlayer player;
    private final ItemStack main;
    private final ItemStack off;
    private final Running work;
    private boolean interrupted;

    private Channel(ServerPlayer player, Running work) {
        this.player = player;
        main = player.getMainHandItem();
        off = player.getOffhandItem();
        this.work = work;
    }

    public static boolean active(Player player) {
        return player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SLOW);
    }

    public static void start(Cast cast, double speed, Running work) {
        ServerPlayer player = cast.caster();
        if (active(player) || Rolling.is(player)) return;
        Channel channel = new Channel(player, work);
        player.getAttribute(Attributes.MOVEMENT_SPEED)
                .addTransientModifier(
                        new AttributeModifier(
                                SLOW, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        Casting.channel(player, channel);
        Spells.start(cast, channel);
    }

    void interrupt() {
        interrupted = true;
    }

    @Override
    public boolean tick() {
        if (interrupted
                || player.getMainHandItem() != main
                || player.getOffhandItem() != off
                || Held.is(player)
                || Rolling.is(player)
                || player.isSpectator()
                || player.isUsingItem()
                || player.isSleeping()) return false;
        player.setSprinting(false);
        return work.tick();
    }

    @Override
    public void end() {
        player.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(SLOW);
        Casting.finished(player, this);
        work.end();
    }
}
