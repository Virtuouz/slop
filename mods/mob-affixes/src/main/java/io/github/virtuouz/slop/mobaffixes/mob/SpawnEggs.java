package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Breakthrough;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Spawn eggs that give a mob of an exact tier, in the mod's own creative tab. They are vanilla
 * spawn eggs with our data on them: an item of our own would be in a synced registry, and players
 * without the mod couldn't join.
 */
public final class SpawnEggs {
    /** A mob with eggs, and the two colors of its eggs for players with the mod. */
    public record Family(EntityType<? extends Mob> type, int shell, int spots) {}

    /**
     * In the tab's order. The colors are those of each family's looks, see {@code art/TIERS.md}.
     */
    public static final List<Family> FAMILIES =
            List.of(
                    new Family(EntityType.CREEPER, 0x322e2f, 0xff861e),
                    new Family(EntityType.ZOMBIE, 0x763e22, 0x7ed368),
                    new Family(EntityType.SKELETON, 0x968870, 0x78bfff),
                    new Family(EntityType.SPIDER, 0x2a2428, 0xe8ecd8),
                    new Family(EntityType.ENDERMAN, 0x121018, 0xa45cff),
                    new Family(EntityType.WITCH, 0x4a3a2c, 0x78e040),
                    new Family(EntityType.EVOKER, 0x1c1820, 0xb01c20));

    public static final List<Tier> TIERS =
            List.of(
                    Tier.LEATHER,
                    Tier.GOLD,
                    Tier.IRON,
                    Tier.DIAMOND,
                    Tier.NETHERITE,
                    Tier.NETHER_STAR);

    private static final String DATA = SlopMobAffixes.MOD_ID + ":tier";

    /** A dispenser hatches the lower tiers, and keeps the eggs of minibosses. */
    public static final DispenseItemBehavior DISPENSE = SpawnEggs::dispense;

    private SpawnEggs() {}

    public static void register() {
        Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                SlopMobAffixes.id("spawn_eggs"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup." + SlopMobAffixes.MOD_ID))
                        .icon(() -> stack(EntityType.ZOMBIE, Tier.IRON))
                        .displayItems((parameters, output) -> {
                            for (Family family : FAMILIES) {
                                for (Tier tier : TIERS) {
                                    output.accept(stack(family.type(), tier));
                                }
                            }
                        })
                        .build());
    }

    /** The egg of a mob with eggs at a tier. */
    public static ItemStack stack(EntityType<?> type, Tier tier) {
        ItemStack stack = new ItemStack(SpawnEggItem.byId(type));
        CompoundTag data = new CompoundTag();
        data.putString(DATA, tier.getSerializedName());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        // Not the custom name, which the mob would take as its own.
        stack.set(DataComponents.ITEM_NAME, name(type, tier));
        stack.set(
                DataComponents.LORE,
                new ItemLore(
                        List.of(
                                line(tierName(tier), tier.color()),
                                line(height(type, tier), ChatFormatting.GRAY))));
        return stack;
    }

    /** The tier of one of our eggs, or nothing for any other item. */
    public static Optional<Tier> tier(ItemStack stack) {
        if (!(stack.getItem() instanceof SpawnEggItem)) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(DATA)) {
            return Optional.empty();
        }
        String name = data.copyTag().getString(DATA);
        return TIERS.stream().filter(tier -> tier.getSerializedName().equals(name)).findFirst();
    }

    public static Optional<Family> family(EntityType<?> type) {
        return FAMILIES.stream().filter(family -> family.type() == type).findFirst();
    }

    /** What a mob of this tier is called, without the keywords it will roll. */
    private static Component name(EntityType<?> type, Tier tier) {
        ResourceLocation id = EntityType.getKey(type);
        List<Keyword> title =
                tier.isMiniboss()
                        ? Keywords.all().stream()
                                .filter(k -> Forms.isTitle(k) && k.worksOn(id))
                                .toList()
                        : List.of();
        MobAffixes shown = new MobAffixes(tier, title, Optional.empty(), false);
        Component base = AffixNames.baseName(id, type.getDescription(), shown, true);
        return tier.isMiniboss()
                ? AffixNames.build(base, shown)
                : base.copy().withStyle(tier.color());
    }

    private static MutableComponent tierName(Tier tier) {
        StringBuilder words = new StringBuilder();
        for (String word : tier.getSerializedName().split("_")) {
            words.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            words.append(' ');
        }
        return Component.translatableWithFallback(
                "tooltip." + SlopMobAffixes.MOD_ID + ".tier." + tier.getSerializedName(),
                words + "tier");
    }

    private static MutableComponent height(EntityType<?> type, Tier tier) {
        return Component.translatableWithFallback(
                "tooltip." + SlopMobAffixes.MOD_ID + ".height",
                "%s blocks tall",
                String.format(Locale.ROOT, "%.1f", Sizes.tall(type, tier)));
    }

    private static Component line(MutableComponent text, ChatFormatting color) {
        return text.withStyle(style -> style.withItalic(false).withColor(color));
    }

    /**
     * What one of our eggs does in place of a vanilla egg's spawn: the same as {@code /affix spawn
     * <mob> <tier>}. Null if nothing came out, so that the egg is kept.
     */
    @Nullable
    public static Mob hatch(
            ServerLevel level,
            EntityType<?> type,
            ItemStack egg,
            @Nullable Player player,
            BlockPos pos,
            boolean alignPosition,
            boolean invertY,
            Tier tier) {
        Entity entity = create(level, type, egg, player, pos, alignPosition, invertY);
        if (!(entity instanceof Mob mob) || !AffixedMobs.isEligible(mob)) {
            tell(player, "not_eligible", "That mob can't have keywords here");
            discard(entity);
            return null;
        }
        AffixedMobs.give(mob, tier, List.of());
        if (!hasRoom(level, mob, tier)) {
            tell(player, "no_room", "There is not enough room here");
            discard(mob);
            return null;
        }
        AffixedMobs.release(level, mob);
        return mob;
    }

    /** As the command creates it, at the place where a vanilla egg would. */
    @Nullable
    private static <T extends Entity> T create(
            ServerLevel level,
            EntityType<T> type,
            ItemStack egg,
            @Nullable Player player,
            BlockPos pos,
            boolean alignPosition,
            boolean invertY) {
        return type.create(
                level,
                EntityType.createDefaultStackConfig(level, egg, player),
                pos,
                MobSpawnType.COMMAND,
                alignPosition,
                invertY);
    }

    /** A miniboss may also make its room, where it is allowed to. */
    private static boolean hasRoom(ServerLevel level, Mob mob, Tier tier) {
        return Sizes.fits(mob, tier)
                || tier.isMiniboss()
                        && Breakthrough.allowed(level)
                        && !Breakthrough.shielded(level, Sizes.box(mob, tier));
    }

    private static void discard(@Nullable Entity entity) {
        if (entity != null) {
            // A chicken jockey's chicken is in the world already.
            if (entity.getVehicle() != null) {
                entity.getVehicle().discard();
            }
            entity.discard();
        }
    }

    public static void tell(@Nullable Player player, String key, String fallback) {
        if (player != null) {
            player.displayClientMessage(
                    Component.translatableWithFallback(
                            "spawn_egg." + SlopMobAffixes.MOD_ID + "." + key, fallback),
                    true);
        }
    }

    private static ItemStack dispense(BlockSource source, ItemStack stack) {
        ServerLevel level = source.level();
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        Tier tier = tier(stack).orElseThrow();
        EntityType<?> type = ((SpawnEggItem) stack.getItem()).getType(stack);
        if (!tier.isMiniboss()
                && type.spawn(
                                level,
                                stack,
                                null,
                                source.pos().relative(facing),
                                MobSpawnType.DISPENSER,
                                facing != Direction.UP,
                                false)
                        != null) {
            stack.shrink(1);
            level.gameEvent(null, GameEvent.ENTITY_PLACE, source.pos());
            level.levelEvent(LevelEvent.SOUND_DISPENSER_DISPENSE, source.pos(), 0);
        } else {
            level.levelEvent(LevelEvent.SOUND_DISPENSER_FAIL, source.pos(), 0);
        }
        return stack;
    }
}
