package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class SecondCampfire extends Encounter {
    private final int wake;
    private final int health;
    private final int damage;
    private ServerPlayer owner;
    private LastCamp.Offer offer;
    private Camp camp;
    private Figure wanderer;
    private Item blade;
    private float hit;
    private int before;
    private int taken = -1;
    private int strike;
    private int tries;
    private boolean heard;

    private SecondCampfire(int wake, int health, int damage) {
        this.wake = wake;
        this.health = health;
        this.damage = damage;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var fields = new Fields(json, "wake_ticks", "health", "damage");
        int wake = fields.number("wake_ticks", 30, 200, 50);
        int health = fields.number("health", 1, 1000, 30);
        int damage = fields.number("damage", 1, 100, 8);
        return () -> new SecondCampfire(wake, health, damage);
    }

    static boolean ready(ServerPlayer player) {
        return fit(player) && LastCamp.lost(player).isPresent();
    }

    private static boolean fit(ServerPlayer player) {
        return player.isAlive()
                && !player.isSpectator()
                && !Held.is(player)
                && player.getHealth() >= player.getMaxHealth() * .75
                && !player.isOnFire()
                && !player.isSleeping()
                && !player.isInLava();
    }

    @Override
    void begin() {
        owner =
                level.players().stream()
                        .filter(p -> p.getUUID().equals(context.anchor()))
                        .findFirst()
                        .orElse(null);
        if (owner == null || !ready(owner)) {
            finish(Set.of());
            return;
        }
        offer = LastCamp.lost(owner).orElseThrow();
    }

    private void seek() {
        if (tries >= 40 || !ready(owner)) {
            finish(Set.of());
            return;
        }
        int n = tries++;
        double angle = owner.getYRot() + (n % 2 == 0 ? 1 : -1) * ((n + 1) / 2) * 17;
        var point = owner.position().add(way(angle).scale(22 + n % 7));
        double y = ground(point.x, point.z);
        if (Double.isNaN(y) || Math.abs(y - owner.getY()) > 6) return;
        var at = BlockPos.containing(point.x, y, point.z);
        if (!sees(owner, at.getCenter())
                || players().stream().anyMatch(p -> at.closerToCenterThan(p.position(), 10)))
            return;
        var look = LastCamp.look(owner).orElse(Camp.PLAIN);
        var place = new Camp(context, at, look);
        if (!place.clear() || !place.wild()) return;
        camp = place;
        context.follow(at);
        camp.pitch(look, new Lid());
        sleep();
    }

    private void sleep() {
        var gear = owner.getInventory();
        double score =
                GearWorth.set(
                        gear.items,
                        gear.armor,
                        level.registryAccess(),
                        GearWorth.Rules.DEFAULT,
                        null);
        double scale = Mth.clamp(score / 100, .7, 1.35);
        hit = (float) (damage * scale);
        wanderer =
                new Figure(
                        level,
                        "wanderer",
                        Component.literal("a wanderer"),
                        Math.round(health * scale));
        blade =
                score < 85
                        ? Items.STONE_SWORD
                        : score < 115 ? Items.IRON_SWORD : Items.DIAMOND_SWORD;
        wear(EquipmentSlot.HEAD, Items.LEATHER_HELMET);
        wear(
                EquipmentSlot.CHEST,
                score < 85
                        ? Items.LEATHER_CHESTPLATE
                        : score < 115 ? Items.CHAINMAIL_CHESTPLATE : Items.IRON_CHESTPLATE);
        wear(EquipmentSlot.FEET, score < 100 ? Items.LEATHER_BOOTS : Items.IRON_BOOTS);
        if (score >= 115) wear(EquipmentSlot.LEGS, Items.CHAINMAIL_LEGGINGS);
        wanderer.setPose(Pose.SLEEPING);
        wanderer.setNoGravity(true);
        wanderer.hurtSound = SoundEvents.HUSK_HURT;
        wanderer.struck = (p, amount) -> taken >= 0 && age - taken >= wake / 2;
        add(wanderer, camp.pillow.relative(camp.foot, 1.27), 270 - camp.foot.toYRot());
    }

    private void wear(EquipmentSlot slot, Item item) {
        wanderer.setItemSlot(slot, new ItemStack(item));
        wanderer.setDropChance(slot, 0);
    }

    @Override
    void step() {
        if (!near(owner) || owner.isRemoved() || !level.players().contains(owner)) {
            finish(Set.of());
            return;
        }
        if (camp == null) {
            seek();
            return;
        }
        if (!camp.intact()
                || wanderer.isRemoved()
                || age % 40 == 0 && (!camp.clear() || !camp.wild())) {
            finish(Set.of());
            return;
        }
        camp.burn(age);
        if (age % 47 == 0) sound(camp.fire, SoundEvents.CAMPFIRE_CRACKLE, .7, .8);
        if (taken < 0) {
            if (!heard && owner.distanceToSqr(camp.fire) < 9 * 9) {
                heard = true;
                sound(camp.chest, SoundEvents.AMETHYST_BLOCK_CHIME, .45, .5);
            }
            if (age % 100 == 0) sound(camp.pillow, SoundEvents.HUSK_AMBIENT, .24, .6);
            if (age % 20 == 0 && !current()) finish(Set.of());
            return;
        }
        if (!wanderer.isAlive()) {
            if (wanderer.deathTime >= 18) finish(Set.of());
            return;
        }
        if (count() <= before || owner.distanceToSqr(camp.fire) > 32 * 32) {
            vanish();
            finish(Set.of());
            return;
        }
        int since = age - taken;
        if (since == wake / 4) {
            wanderer.setPose(Pose.STANDING);
            wanderer.setNoGravity(false);
            camp.fold(wake / 2);
            wanderer.setSilent(false);
            sound(wanderer.position(), SoundEvents.HUSK_AMBIENT, .8, .8);
        }
        if (since < wake / 4) return;
        if (since == wake * 2 / 3) {
            wear(EquipmentSlot.MAINHAND, blade);
            sound(wanderer.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 1, .7);
        }
        var toward = owner.position().subtract(wanderer.position());
        wanderer.turn(yaw(toward));
        wanderer.lookAt(owner.getEyePosition());
        if (since == wake) wanderer.state("ready");
        if (since >= wake) fight(toward);
    }

    private void fight(Vec3 toward) {
        double distance = toward.length();
        if (age >= strike && distance < 2.8) {
            strike = age + 36;
            wanderer.state("swing");
            wanderer.setAggressive(true);
            sound(wanderer.position(), SoundEvents.HUSK_STEP, 1, .6);
        }
        if (age == strike - 12) wanderer.state("ready");
        boolean wind = age >= strike - 36 && age < strike - 23;
        if (age == strike - 23) {
            wanderer.swing(InteractionHand.MAIN_HAND, true);
            wanderer.setAggressive(false);
            if (distance < 3 && wanderer.hasLineOfSight(owner))
                owner.hurt(level.damageSources().mobAttack(wanderer), hit);
        }
        wanderer.walk(wind || distance < 1.9 ? Vec3.ZERO : flat(toward).scale(.205));
    }

    private boolean current() {
        return LastCamp.lost(owner)
                .filter(o -> o.grave().equals(offer.grave()) && o.drop().equals(offer.drop()))
                .isPresent();
    }

    private boolean matches(ItemStack stack) {
        // Using a recovered blade changes its damage, but it is still being carried.
        return offer.picture().isDamageableItem()
                ? ItemStack.isSameItem(stack, offer.picture())
                : ItemStack.isSameItemSameComponents(stack, offer.picture());
    }

    private int count() {
        int total = 0;
        var bag = owner.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            var stack = bag.getItem(i);
            if (matches(stack)) total += stack.getCount();
        }
        var cursor = owner.containerMenu.getCarried();
        if (matches(cursor)) total += cursor.getCount();
        return total;
    }

    private boolean canOpen(Player player) {
        return player == owner
                && taken < 0
                && camp.intact()
                && near(owner)
                && !owner.isRemoved()
                && owner.distanceToSqr(camp.chest) < 25
                && sees(owner, camp.chest.add(0, .5, 0))
                && fit(owner)
                && current();
    }

    private final class Lid extends Interaction {
        Lid() {
            super(EntityType.INTERACTION, SecondCampfire.this.level);
            setHeight(.9f);
            addTag("slop_events.camp_chest");
        }

        @Override
        public boolean skipAttackInteraction(Entity who) {
            if (who == owner && taken < 0 && canOpen(owner)) discard();
            return true;
        }

        @Override
        public InteractionResult interact(Player player, InteractionHand hand) {
            if (canOpen(player)) {
                sound(camp.chest, SoundEvents.CHEST_OPEN, .6, .75);
                owner.openMenu(
                        new SimpleMenuProvider(
                                (id, inventory, p) -> new Preview(id),
                                Component.translatable("container.chest")));
            }
            return InteractionResult.CONSUME;
        }
    }

    /** No click, including throwing or swapping, moves a preview stack to a player. */
    private final class Preview extends ChestMenu {
        Preview(int id) {
            super(MenuType.GENERIC_9x1, id, owner.getInventory(), new SimpleContainer(9), 1);
            getContainer().setItem(4, offer.picture().copy());
        }

        @Override
        public boolean stillValid(Player player) {
            return canOpen(player);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            if (slot != 4
                    || type != ClickType.PICKUP && type != ClickType.QUICK_MOVE
                    || !stillValid(player)) return;
            before = count();
            if (!LastCamp.claim(owner, offer)) return;
            taken = age;
            wanderer.state(
                    "wake:"
                            + wake
                            + ":"
                            + (int) camp.foot.toYRot()
                            + ":"
                            + (int) yaw(owner.position().subtract(wanderer.position())));
            getContainer().clearContent();
            owner.closeContainer();
            sound(camp.chest, SoundEvents.CHEST_CLOSE, .8, .65);
            sound(camp.pillow, SoundEvents.WOOL_STEP, 1, .5);
        }
    }

    @Override
    public void close() {
        super.close();
        if (camp != null) camp.remove();
    }
}
