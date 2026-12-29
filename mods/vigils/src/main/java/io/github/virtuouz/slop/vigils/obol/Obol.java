package io.github.virtuouz.slop.vigils.obol;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/** The Ferryman's Obol. It is never used up, so nothing about a journey can cost it. */
public final class Obol extends Item {
    public static final Item ITEM =
            new Obol(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON));

    /** Every player gets one for nothing, once. */
    private static final AttachmentType<Boolean> GIVEN =
            AttachmentRegistry.create(
                    SlopVigils.id("obol_given"),
                    builder -> builder.persistent(Codec.BOOL).copyOnDeath());

    private static final TagKey<Item> SILVER = ingots("silver");
    private static final TagKey<Item> GOLD = ingots("gold");
    // A bundle in a box in a bundle: nobody looks deeper than that.
    private static final int DEEPEST = 3;
    private static final boolean PACKS = FabricLoader.getInstance().isModLoaded("slop_packs");

    private Obol(Properties properties) {
        super(properties);
    }

    private static TagKey<Item> ingots(String metal) {
        return TagKey.create(
                Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal));
    }

    public static void register() {
        Registry.register(BuiltInRegistries.ITEM, SlopVigils.id("obol"), ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(ITEM));
        ObolMessages.register();
        Asks.register();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> ObolCommand.register(dispatcher));
    }

    // Having one

    /** Whether they have one with them, also in a pack, bundle, box or on the cursor. */
    public static boolean carries(Player player) {
        return player.getInventory().contains(Obol::holdsOne)
                || holdsOne(player.containerMenu.getCarried())
                || PACKS && holdsOne(Packed.worn(player));
    }

    private static boolean holdsOne(ItemStack stack) {
        return holdsOne(stack, 0);
    }

    private static boolean holdsOne(ItemStack stack, int deep) {
        if (stack.is(ITEM)) {
            return true;
        }
        if (stack.isEmpty() || deep >= DEEPEST) {
            return false;
        }
        if (PACKS && Packed.holdsOne(stack, deep)) {
            return true;
        }
        Stream<ItemStack> boxed =
                stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                        .nonEmptyStream();
        Stream<ItemStack> bundled =
                stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY)
                        .itemCopyStream();
        return Stream.concat(boxed, bundled).anyMatch(inside -> holdsOne(inside, deep + 1));
    }

    /** Only loaded alongside Slop Packs. */
    private static final class Packed {
        static ItemStack worn(Player player) {
            return io.github.virtuouz.slop.packs.impl.WornPacks.worn(player);
        }

        static boolean holdsOne(ItemStack stack, int deep) {
            var contents = io.github.virtuouz.slop.packs.impl.PackContents.of(stack);
            return !contents.isEmpty()
                    && contents.copies().anyMatch(inside -> Obol.holdsOne(inside, deep + 1));
        }
    }

    static boolean isInHand(Player player) {
        return player.getMainHandItem().is(ITEM) || player.getOffhandItem().is(ITEM);
    }

    /** At a fire that knows them: the first one, unless they had it already. */
    public static void giveFirst(ServerPlayer player) {
        if (!SlopVigils.CONFIG.get().coin().free() || player.getAttachedOrElse(GIVEN, false)) {
            return;
        }
        // Saved in the same file as what they carry, so a crash keeps both or neither.
        player.setAttached(GIVEN, true);
        if (carries(player)) {
            return;
        }
        ItemStack coin = new ItemStack(ITEM);
        if (!player.getInventory().add(coin)) {
            var dropped = player.drop(coin, false);
            if (dropped != null) {
                dropped.setNoPickUpDelay();
                dropped.setTarget(player.getUUID());
            }
        }
        player.sendSystemMessage(
                Component.translatable("slop_vigils.obol.first").withStyle(ChatFormatting.GRAY));
    }

    // Making one at an anvil

    private static TagKey<Item> metal() {
        return BuiltInRegistries.ITEM.getTag(SILVER).filter(all -> all.size() > 0).isPresent()
                ? SILVER
                : GOLD;
    }

    /** Whether these two are what a coin is made of, however many there are. */
    public static boolean isMadeOf(ItemStack one, ItemStack other) {
        return one.is(metal()) && other.is(Items.ENDER_PEARL)
                || other.is(metal()) && one.is(Items.ENDER_PEARL);
    }

    /** How many of a stack in the anvil one coin takes. */
    public static int price(ItemStack stack) {
        return stack.is(Items.ENDER_PEARL) ? 1 : SlopVigils.CONFIG.get().coin().ingots();
    }

    /** Whether the player may have one for what lies in the anvil. Only the server knows. */
    public static boolean isOffered(Player player, ItemStack one, ItemStack other) {
        return isMadeOf(one, other)
                && SlopVigils.CONFIG.get().coin().ingots() > 0
                && one.getCount() >= price(one)
                && other.getCount() >= price(other)
                && !carries(player);
    }

    // Using it

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer one) {
            Asks.show(one, true);
        }
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    /** Held against another player's coin. */
    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer one && target instanceof ServerPlayer other) {
            Asks.press(one, other);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String line : List.of("use", "press", "again")) {
            lines.add(
                    Component.translatable("item.slop_vigils.obol." + line)
                            .withStyle(ChatFormatting.GRAY));
        }
    }
}
