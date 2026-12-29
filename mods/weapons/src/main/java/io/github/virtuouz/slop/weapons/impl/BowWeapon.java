package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Limbs;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Vanilla owns the ammunition, flight, pickup and projectile enchantments. */
public final class BowWeapon extends BowItem implements WeaponItem, DrawnBow {
    public static final int MARGIN = 2;
    public static final int STAGGER = 10;
    public static final double BONUS = .2;

    private final double usualRate;

    /**
     * @param limbs those of a plain one
     * @param rate full draws a second while no data says so
     */
    BowWeapon(String limbs, double rate) {
        super(
                new Item.Properties()
                        .durability(DURABILITY)
                        .component(WeaponComponent.TYPE, iron(limbs)));
        usualRate = rate;
    }

    /** How this bow's limbs shoot. */
    public static Limbs limbs(ItemStack stack, HolderLookup.Provider registries) {
        return Weapons.data(stack)
                .part(Part.Slot.LIMBS)
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.PARTS, id))
                .flatMap(Part::bow)
                .orElse(Limbs.PLAIN);
    }

    @Override
    public Shape shape(ItemStack stack, HolderLookup.Provider registries) {
        return limbs(stack, registries).shape();
    }

    /** Limbs of a shape of their own give the bow its name. */
    @Override
    public Component getName(ItemStack stack) {
        return Weapons.data(stack)
                .part(Part.Slot.LIMBS)
                .<Component>map(id ->
                        Component.translatableWithFallback(
                                id.toLanguageKey("bow"), super.getName(stack).getString()))
                .orElseGet(() -> super.getName(stack));
    }

    private static WeaponComponent iron(String limbs) {
        var plain =
                new WeaponData(
                        0,
                        Optional.empty(),
                        Optional.of(WeaponItems.id("iron")),
                        Optional.of(WeaponItems.id(limbs)),
                        Optional.of(WeaponItems.id("bow_grip")),
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        WeaponData.VERSION);
        return WeaponComponent.of(plain.withBase(Base.CRAFTED));
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public int drawTicks(ItemStack stack, HolderLookup.Provider registries) {
        boolean bone =
                Weapons.material(registries, stack)
                        .filter(m -> m.family().equals(MaterialFamily.BONE))
                        .isPresent();
        double rate =
                WeaponRegistries.typeOf(registries, this)
                        .map(type -> Weapons.base(stack, registries, type).hitsPerSecond())
                        .orElse(usualRate);
        return drawTicks(rate, bone, Weapons.rolled(stack).speed());
    }

    public static int drawTicks(double rate, boolean bone, double speed) {
        return Math.max(10, (int) Math.round((20 / rate - (bone ? 2 : 0)) / speed));
    }

    private static boolean ready(Player player, ItemStack stack) {
        return player.isAlive()
                && !player.isSpectator()
                && !Rolling.is(player)
                && !(player instanceof ServerPlayer server && Held.is(server))
                && !Weapons.isBroken(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return ready(player, stack)
                ? super.use(level, player, hand)
                : InteractionResultHolder.fail(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(level instanceof ServerLevel world)
                || !(user instanceof ServerPlayer player)
                || !ready(player, stack)
                || player.getUseItem() != stack
                || player.getItemInHand(player.getUsedItemHand()) != stack) return;
        // Both edges of the use travel over the same connection. No client clock or charge.
        int ticks = player.getTicksUsingItem();
        if (ticks < 4) return;
        var ammo = draw(stack, player.getProjectile(stack), player);
        if (ammo.isEmpty()) return;
        int full = drawTicks(stack, level.registryAccess());
        boolean perfect = Math.abs(ticks - full) <= MARGIN;
        Limbs limbs = limbs(stack, level.registryAccess());
        float power = (float) Math.pow(Math.min(1, (double) ticks / (full - MARGIN)), limbs.snap());
        float speed = (float) limbs.arrowSpeed() * power;
        float error = ticks > shakeAfter(full) ? 6 : 0;
        double damage =
                Weapons.shot(stack, level.registryAccess(), Network.Settings.own()).damage();
        Volley volley = new Volley(player, stack, perfect);
        float spread = EnchantmentHelper.processProjectileSpread(world, stack, player, 0);
        for (int i = 0; i < ammo.size(); i++) {
            AbstractArrow arrow =
                    (AbstractArrow) createProjectile(world, player, stack, ammo.get(i), false);
            // Vanilla multiplies by impact speed. A weak shot loses both speed and force.
            arrow.setBaseDamage(
                    arrow.getBaseDamage()
                            / 2
                            * damage
                            / limbs.arrowSpeed()
                            * power
                            * (perfect ? 1 + BONUS : 1));
            volley.attach(arrow);
            float angle = ammo.size() == 1 ? 0 : spread * (2f * i / (ammo.size() - 1) - 1);
            shootProjectile(player, arrow, i, speed, error, angle, null);
            // Start at the bow when there is room. Never skip a wall or a nearby target.
            var ahead = arrow.getDeltaMovement().normalize().scale(.82);
            var path = arrow.getBoundingBox().expandTowards(ahead);
            if (world.noCollision(arrow, path) && world.getEntities(player, path).isEmpty()) {
                arrow.setPos(arrow.position().add(ahead));
            }
            world.addFreshEntity(arrow);
        }
        if (perfect) {
            // At the string, beside the sight. In front of the eyes they hide the target.
            int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            var beside = Vec3.directionFromRotation(0, player.getYRot() + 90 * side).scale(.55);
            var at = player.getEyePosition().add(player.getLookAngle().scale(1.1)).add(beside);
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y - .35, at.z, 5, .06, .06, .06, .05);
        }
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        world.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS,
                1,
                (perfect ? 1.45f : 0.8f + power * 0.3f)
                        * (limbs.stance() == Stance.LONG ? .75f : 1));
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void inventoryTick(
            ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        WeaponItem.tick(stack, level, entity, selected);
    }

    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context) {
        return WeaponItem.fits(this, enchantment)
                && super.canBeEnchantedWith(stack, enchantment, context);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        WeaponItem.describe(stack, context, lines);
    }
}
