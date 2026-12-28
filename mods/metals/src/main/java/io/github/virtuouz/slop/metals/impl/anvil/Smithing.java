package io.github.virtuouz.slop.metals.impl.anvil;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.MetalsConfig;
import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/** From two slots of an anvil's screen to hot metal on it, and the blows. */
public final class Smithing {
    /**
     * The player chose a shape.
     *
     * @param menu the open screen's number
     * @param byItself whether the blows shall fall by themselves
     */
    public record Choose(int menu, ResourceLocation recipe, boolean byItself)
            implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Choose> TYPE =
                new CustomPacketPayload.Type<>(SlopMetals.id("shape"));
        static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Choose::menu,
                        ResourceLocation.STREAM_CODEC,
                        Choose::recipe,
                        ByteBufCodecs.BOOL,
                        Choose::byItself,
                        Choose::new);

        @Override
        public CustomPacketPayload.Type<Choose> type() {
            return TYPE;
        }
    }

    /** The player strikes the metal with this entity number. */
    public record Blow(int piece) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Blow> TYPE =
                new CustomPacketPayload.Type<>(SlopMetals.id("blow"));
        static final StreamCodec<RegistryFriendlyByteBuf, Blow> CODEC =
                ByteBufCodecs.VAR_INT.map(Blow::new, Blow::piece).cast();

        @Override
        public CustomPacketPayload.Type<Blow> type() {
            return TYPE;
        }
    }

    /**
     * A shape that can be made of what lies in the slots.
     *
     * @param refusal why not here and now
     */
    public record Choice(ResourceLocation id, Shaping shaping, Optional<Component> refusal) {}

    private Smithing() {}

    static void register() {
        PayloadTypeRegistry.playC2S().register(Choose.TYPE, Choose.CODEC);
        PayloadTypeRegistry.playC2S().register(Blow.TYPE, Blow.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Choose.TYPE, (choose, context) -> choose(context.player(), choose));
        ServerPlayNetworking.registerGlobalReceiver(
                Blow.TYPE,
                (blow, context) -> {
                    if (context.player().serverLevel().getEntity(blow.piece)
                            instanceof Workpiece piece) {
                        piece.strike(context.player());
                    }
                });
        // Before the game saves whoever leaves, so that it is in their inventory.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> leave(handler.player));
        // A server that stops saves everybody before it lets them go.
        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> server.getPlayerList().getPlayers().forEach(Smithing::leave));
    }

    static void leave(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        // Nobody works metal further away than this.
        level.getEntitiesOfClass(
                        Workpiece.class,
                        player.getBoundingBox().inflate(8),
                        piece -> player.getUUID().equals(piece.smithId()))
                .forEach(piece -> piece.giveBack(level));
    }

    /** The shapes for what lies in the slots, always in the same order. The same on both sides. */
    public static List<Choice> choices(AnvilMenu menu, Level level, MetalsConfig config) {
        Shaping.Laid laid = laid(menu);
        if (laid.isEmpty()) {
            return List.of();
        }
        ShapingMenu.Place place =
                ShapingMenu.Place.of(((ShapingMenu) menu).slop_metals$anvil());
        return level.getRecipeManager().getAllRecipesFor(Shaping.TYPE).stream()
                .filter(recipe -> recipe.value().matches(laid, level))
                .sorted(Comparator.comparing(RecipeHolder::id))
                .map(recipe ->
                        new Choice(
                                recipe.id(),
                                recipe.value(),
                                refusal(recipe.value(), place, level, config)))
                .toList();
    }

    private static Shaping.Laid laid(AnvilMenu menu) {
        return new Shaping.Laid(
                menu.getSlot(AnvilMenu.INPUT_SLOT).getItem(),
                menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem());
    }

    private static Optional<Component> refusal(
            Shaping shaping, ShapingMenu.Place place, Level level, MetalsConfig config) {
        return Anvils.tooHard(shaping.metal(), place.level(), config, level.registryAccess())
                .or(() ->
                        place.cold()
                                ? Optional.of(Component.translatable("message.slop_metals.cold"))
                                : Optional.empty())
                .or(() ->
                        place.busy()
                                ? Optional.of(Component.translatable("message.slop_metals.busy"))
                                : Optional.empty());
    }

    /** What a menu tells the player's game about its anvil. */
    public static int place(Level level, BlockPos anvil) {
        return new ShapingMenu.Place(
                        Anvils.level(level.getBlockState(anvil)),
                        MetalsSettings.server().anvilHeat() && !Anvils.hot(level, anvil),
                        Workpiece.on(level, anvil).isPresent())
                .packed();
    }

    /**
     * Everything comes from a player's game, so everything is looked at here again.
     *
     * @return whether the metal lies on the anvil now
     */
    public static boolean choose(ServerPlayer player, Choose choose) {
        if (!(player.containerMenu instanceof AnvilMenu menu)
                || menu.containerId != choose.menu
                || !menu.stillValid(player)
                || player.isSpectator()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Optional<BlockPos> at = ((ShapingMenu) menu).slop_metals$at();
        if (at.isEmpty()) {
            return false;
        }
        BlockPos anvil = at.get();
        ShapingMenu.Place place = ShapingMenu.Place.of(place(level, anvil));
        Shaping.Laid laid = laid(menu);
        Shaping shaping =
                level.getRecipeManager()
                        .byKey(choose.recipe)
                        .filter(recipe -> recipe.value() instanceof Shaping)
                        .map(recipe -> (Shaping) recipe.value())
                        .orElse(null);
        int[] takes = shaping == null ? null : shaping.takes(laid);
        if (takes == null
                || refusal(shaping, place, level, MetalsSettings.server()).isPresent()) {
            return false;
        }
        List<ItemStack> paid = List.of(laid.first().split(takes[0]), laid.second().split(takes[1]));
        Workpiece.begin(player, level, anvil, shaping, paid, choose.byItself);
        // What is left in the slots goes back to the player with it.
        player.closeContainer();
        return true;
    }
}
