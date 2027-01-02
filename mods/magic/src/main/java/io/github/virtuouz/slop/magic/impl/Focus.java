package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Channel;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import io.github.virtuouz.slop.weapons.impl.CastingWeapon;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class Focus extends CastingWeapon {
    public static int charge(HolderLookup.Provider registries, ItemStack stack) {
        return MagicData.spell(registries, page(stack))
                .map(k -> MagicConfig.ticks(k.spell().charge()))
                .orElse(20);
    }

    private static final int DURATION = 72000;
    private final boolean staff;

    Focus(boolean staff) {
        super(
                new Properties()
                        .component(
                                WeaponComponent.TYPE,
                                WeaponComponent.of(
                                        new WeaponData(
                                                Optional.empty(),
                                                Optional.of(Base.CRAFTED),
                                                Optional.empty(),
                                                Optional.of(
                                                        ResourceLocation.parse(
                                                                "slop_weapons:iron")),
                                                Optional.empty(),
                                                Optional.of(SlopMagic.id("pronged_crystal")),
                                                Optional.of(
                                                        SlopMagic.id(
                                                                staff
                                                                        ? "gnarled_branch"
                                                                        : "wand_grip")),
                                                List.of(),
                                                List.of(),
                                                Optional.empty(),
                                                Optional.empty(),
                                                WeaponData.VERSION))));
        this.staff = staff;
    }

    public static ResourceLocation page(ItemStack stack) {
        var pages = stack.getOrDefault(MagicItems.PAGES, List.<ResourceLocation>of());
        return pages.isEmpty() ? SlopMagic.id("long_nail") : pages.getFirst();
    }

    public static int interval(Player player, MagicConfig config) {
        var stack = player.getMainHandItem();
        if (ForceStaff.isForceStaff(stack)) return ForceStaff.INTERVAL;
        return stack.getItem() instanceof Focus
                ? (int) Math.round(20 / stats(stack, player.level()).attackSpeed())
                : config.bolt().ticks();
    }

    static double blow(Player player) {
        var stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof Focus)) return MagicConfig.get().blow();
        var data = Weapons.data(stack);
        double head =
                Weapons.material(player.registryAccess(), stack)
                        .map(Material::level)
                        .orElse(Material.IRON_LEVEL);
        double grip =
                data.material(Part.Slot.HANDLE)
                        .flatMap(id ->
                                WeaponRegistries.get(
                                        player.registryAccess(), WeaponRegistries.MATERIALS, id))
                        .map(Material::level)
                        .orElse(head);
        return Math.min(1000, (2 * head + grip) / 3);
    }

    static double base(Player player) {
        return Weapons.data(player.getMainHandItem()).base().orElse(Base.CRAFTED).damage();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!staff || hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (Weapons.isBroken(stack)
                || Rolling.is(player)
                || Channel.active(player)
                || ForceStaff.isForceStaff(stack)
                        && player instanceof ServerPlayer caster
                        && !Casting.canDefend(caster)
                || !ForceStaff.isForceStaff(stack)
                        && player instanceof ServerPlayer server
                        && Spells.rest(server, page(stack)) > 0)
            return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return staff ? UseAnim.BOW : UseAnim.NONE;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (staff
                && !ForceStaff.isForceStaff(stack)
                && user instanceof ServerPlayer player
                && stack == player.getMainHandItem()
                && DURATION - remaining >= charge(level.registryAccess(), stack)
                && !Weapons.isBroken(stack)
                && !Rolling.is(player)
                && Spells.cast(player, page(stack), Source.staff(base(player), blow(player))))
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (ForceStaff.isForceStaff(stack)) return;
        Weapons.data(stack)
                .blade()
                .filter(id -> id.getNamespace().equals(SlopMagic.MOD_ID))
                .ifPresent(id ->
                        lines.add(Component.translatable(id.toLanguageKey("part") + ".basic")));
        if (staff && context.registries() != null)
            lines.add(
                    Component.translatable(
                            "item.slop_magic.staff.charge",
                            charge(context.registries(), stack) / 20.0,
                            Spell.name(page(stack))));
    }
}
