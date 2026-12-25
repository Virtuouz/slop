package io.github.virtuouz.slop.bosses.egg;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.BossSummoning;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Spawner;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * Summons a boss as {@code /slop_bosses spawn} does. It is no vanilla spawn egg, so a spawner can't
 * take its boss.
 */
public final class BossEggItem extends Item {
    private final EntityType<Boss> type;
    private final BossKind kind;

    BossEggItem(EntityType<Boss> type, BossKind kind, Properties properties) {
        super(properties);
        this.type = type;
        this.kind = kind;
    }

    public BossKind kind() {
        return kind;
    }

    @Override
    public Component getName(ItemStack stack) {
        return type.getDescription();
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(
                Component.translatable("tooltip." + SlopBosses.MOD_ID + ".boss")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(
                Component.translatable(
                                "tooltip." + SlopBosses.MOD_ID + ".height",
                                String.format(
                                        Locale.ROOT,
                                        "%.1f",
                                        kind.height() * kind.settings().scale()))
                        .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        if (level.getBlockEntity(clicked) instanceof Spawner) {
            tell(player, "spawner", "A spawner can't hold a boss");
            return InteractionResult.FAIL;
        }
        // Where a vanilla egg would put its mob.
        BlockPos pos =
                level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                        ? clicked
                        : clicked.relative(context.getClickedFace());
        Vec3 at = Vec3.atBottomCenterOf(pos);
        Boss boss = BossSummoning.prepare(level, type, at, context.getRotation());
        if (boss == null) {
            return InteractionResult.FAIL;
        }
        if (!level.noCollision(boss, boss.getBoundingBox().deflate(0.001))) {
            boss.discard();
            tell(player, "no_room", "There is not enough room here");
            return InteractionResult.FAIL;
        }
        Component warning = BossSummoning.release(level, boss);
        if (warning != null && player != null) {
            player.displayClientMessage(warning, false);
        }
        context.getItemInHand().consume(1, player);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        return InteractionResult.CONSUME;
    }

    private static void tell(Player player, String key, String fallback) {
        if (player != null) {
            player.displayClientMessage(
                    Component.translatableWithFallback(
                            "spawn_egg." + SlopBosses.MOD_ID + "." + key, fallback),
                    true);
        }
    }
}
