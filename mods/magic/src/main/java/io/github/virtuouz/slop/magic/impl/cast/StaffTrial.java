package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;
import static io.github.virtuouz.slop.magic.impl.cast.TrialOrnament.FIRST;

import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/** One player's trial, shared across staff swaps. Only command-marked staffs opt in. */
public final class StaffTrial {
    static final ResourceLocation BURST = id("trial_blast");
    private static final ResourceLocation SHELL = id("trial_shell");
    public static final int INTERVAL = FIRST.cycle();
    private static final Predicate<ItemStack> MARK;

    static {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("slop_staff_trial", true);
        MARK = CustomData.itemMatcher(DataComponents.CUSTOM_DATA, tag);
    }

    private final int shell = SpellShape.next();
    private int hits = FIRST.bubbleHits();
    private Vec3 impact = Vec3.ZERO;
    private Counter counter;
    private int flash = -20;
    private boolean shown;
    private ItemStack weapon = ItemStack.EMPTY;
    private ServerLevel level;
    private int start;
    private int remaining;
    private int palm = -1;
    private ServerPlayer owner;

    /**
     * Apply the same beat locally between server attribute updates, even if two arrive together.
     */
    public static void pace(Player player, double speed) {
        var movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var current = movement.getModifier(BURST);
        if (current == null ? speed == 1 : current.amount() == speed - 1) return;
        movement.removeModifier(BURST);
        if (speed != 1)
            movement.addTransientModifier(
                    new AttributeModifier(
                            BURST, speed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    boolean active() {
        return owner != null;
    }

    boolean canCancel(int now) {
        return owner == null || FIRST.canCancel(now - start);
    }

    private void gather(int age, int left) {
        new SpellShape(
                        palm,
                        id("palm"),
                        owner.position(),
                        Vec3.ZERO,
                        owner.getId(),
                        0,
                        0,
                        1,
                        FIRST.blasts().size() - remaining,
                        age,
                        left)
                .show(context(owner));
    }

    public static boolean marked(ItemStack stack) {
        return stack.is(MagicItems.STAFF) && MARK.test(stack);
    }

    void begin(ServerPlayer player, int now) {
        owner = player;
        weapon = player.getMainHandItem();
        level = player.serverLevel();
        remaining = FIRST.blasts().size();
        int offset =
                FIRST.opening(
                                player.onGround()
                                        || (player.getY() - player.yo <= .05
                                                && player.getDeltaMovement().y <= .05),
                                player.isSprinting(),
                                player.isCrouching())
                        - FIRST.gather();
        start = now + offset;
        int delay = now - player.server.getTickCount();
        Cooldowns.start(player, BURST, INTERVAL + delay + Math.max(0, offset));
        if (delay == 0 && offset <= 0) advance(player, -offset);
    }

    boolean gathering(int now) {
        int age = now - start;
        return owner != null && age >= 0 && age % FIRST.gap() <= FIRST.gather();
    }

    void interrupt() {
        if (owner == null) return;
        pace(owner, 1);
        if (palm != -1 || remaining > 0 || owner.server.getTickCount() - start < FIRST.cycle()) {
            if (palm == -1) palm = SpellShape.next();
            gather(0, 0);
        }
        palm = -1;
        owner = null;
        remaining = 0;
        weapon = ItemStack.EMPTY;
        level = null;
    }

    private boolean raised(ServerPlayer player) {
        var rest = Cooldowns.running(player, SHELL);
        int available =
                FIRST.charges(
                        Cooldowns.left(player, SHELL),
                        rest.isPresent() && rest.get().ticks() == FIRST.broken());
        if (available != hits) {
            hits = available;
            shown = false;
        }
        return hits > 0
                && player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && player.getUseItem() == player.getMainHandItem()
                && marked(player.getUseItem())
                && MagicItems.holdsWand(player)
                && Release.mayCast(player)
                && !Rolling.is(player);
    }

    void tick(ServerPlayer player, int now) {
        if (owner != null) {
            if (player.getMainHandItem() != weapon
                    || player.serverLevel() != level
                    || !MagicItems.holdsWand(player)
                    || !marked(weapon)
                    || !Release.mayCast(player)
                    || player.isUsingItem()
                    || Rolling.is(player)) interrupt();
            else {
                int age = now - start;
                if (age >= FIRST.cycle()) interrupt();
                else if (age >= 0) {
                    advance(player, age);
                }
            }
        }
        boolean up = raised(player);
        if (up != shown || up && now % 8 == 0) draw(player, up);
    }

    private void advance(ServerPlayer player, int age) {
        player.setSprinting(false);
        pace(player, FIRST.speed(age));
        if (remaining > 0) {
            int index = FIRST.blasts().size() - remaining;
            int until = FIRST.release(index) - age;
            if (palm == -1 && until <= FIRST.gather() && until > 0) {
                palm = SpellShape.next();
                gather(FIRST.gather() - until, until);
                Fx.play(level, id("pull"), player.position(), 0, 5);
                level.playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.END_PORTAL_FRAME_FILL,
                        SoundSource.PLAYERS,
                        .65f,
                        .55f);
            }
            if (until <= 0) {
                var force = MagicConfig.get().force();
                var release = FIRST.blasts().get(index);
                Shots.shoot(player, MagicConfig.get(), release, force.throwDistance(index));
                Recoil.start(
                        player,
                        Cast.ahead(player.getLookAngle(), player.getYRot()).scale(-1),
                        force.recoil(index),
                        false,
                        FIRST.slide(index));
                remaining--;
                palm = -1;
            }
        }
    }

    boolean block(ServerPlayer player, DamageSource source, int now) {
        if (!raised(player)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !(source.getEntity() instanceof LivingEntity
                        || source.getDirectEntity() instanceof AbstractArrow)) return false;
        hits--;
        Cooldowns.start(
                player,
                SHELL,
                hits == 0 ? FIRST.broken() : (FIRST.bubbleHits() - hits) * FIRST.mend());
        if (counter == null || !counter.current(now)) counter = new Counter();
        impact = counter.hit(player, source, hits, now);
        flash = now;
        draw(player, hits > 0);
        return true;
    }

    static Cast context(ServerPlayer player) {
        return new Cast(
                player,
                player.serverLevel(),
                id("bubble"),
                Ember.BLOOD,
                Source.staff(1, 1),
                new Grown(Set.of(), 1),
                player.getEyePosition(),
                player.getLookAngle(),
                player.position(),
                Optional.empty());
    }

    private void draw(ServerPlayer player, boolean up) {
        shown = up;
        Cast cast = context(player);
        new SpellShape(
                        shell,
                        id("bubble"),
                        player.position(),
                        impact,
                        player.getId(),
                        1.14f,
                        0,
                        1,
                        hits,
                        Math.max(0, player.server.getTickCount() - flash),
                        up ? 12 : 0)
                .show(cast);
        if (hits == 0)
            new SpellShape(
                            SpellShape.next(),
                            id("bubble_break"),
                            player.position(),
                            impact,
                            player.getId(),
                            1.14f,
                            0,
                            1,
                            0,
                            0,
                            11)
                    .show(cast);
    }
}
