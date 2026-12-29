package io.github.virtuouz.slop.core.impl.loot;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.unique.Unique.Kind;
import io.github.virtuouz.slop.core.impl.unique.UniqueDrops;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * The loot bag as an item, from the hand-over to the opening. It is a vanilla item with our data on
 * it: an item of our own would be in a synced registry, and players without the mods couldn't join.
 */
public final class Bags {
    private static final String DATA = SlopCore.MOD_ID + ":loot_bag";
    private static final int STACK = 16;
    private static final int DELIVER_EVERY = 20;

    private Bags() {}

    public static void register() {
        UseItemCallback.EVENT.register(Bags::use);
        // Looked at now and then: no event covers every way to be back and alive.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % DELIVER_EVERY == 0) {
                deliver(server);
            }
        });
    }

    /**
     * A bag of this kind. All of one kind are the same item, as nothing is drawn before one is
     * opened, so they stack.
     */
    public static Optional<ItemStack> stack(ResourceLocation id) {
        return stack(new BagStore.Reward(id, Optional.empty()));
    }

    private static Optional<ItemStack> stack(BagStore.Reward reward) {
        var id = reward.kind();
        return BagKinds.get(id)
                .map(kind -> {
                    // No recipe, trade or block takes a trial key with data on it,
                    // and using it does nothing.
                    ItemStack stack = new ItemStack(Items.TRIAL_KEY);
                    CompoundTag bag = new CompoundTag();
                    bag.putString("kind", id.toString());
                    reward.event().ifPresent(event -> bag.putString("event", event.toString()));
                    bag.putString("look", kind.look().orElse(id).toString());
                    CompoundTag data = new CompoundTag();
                    data.put(DATA, bag);
                    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
                    stack.set(
                            DataComponents.ITEM_NAME,
                            Component.empty()
                                    .append(kind.name())
                                    .withStyle(style -> style.withColor(kind.color())));
                    stack.set(
                            DataComponents.LORE,
                            new ItemLore(
                                    List.of(
                                            line("loot_bag", "Loot bag", ChatFormatting.GRAY),
                                            line(
                                                    "loot_bag.open",
                                                    "Right-click to open",
                                                    ChatFormatting.DARK_GRAY))));
                    stack.set(DataComponents.MAX_STACK_SIZE, STACK);
                    // Bosses fall near lava.
                    stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE);
                    return stack;
                });
    }

    private static Component line(String key, String fallback, ChatFormatting color) {
        return Component.translatableWithFallback("item." + SlopCore.MOD_ID + "." + key, fallback)
                .withStyle(style -> style.withItalic(false).withColor(color));
    }

    /** What kind of bag this is, or nothing for any other item. */
    public static Optional<ResourceLocation> kind(ItemStack stack) {
        return read(stack, "kind");
    }

    /** Which model it has for players with the mod. */
    public static Optional<ResourceLocation> look(ItemStack stack) {
        return read(stack, "look");
    }

    public static Optional<ResourceLocation> event(ItemStack stack) {
        return read(stack, "event");
    }

    private static Optional<ResourceLocation> read(ItemStack stack, String key) {
        if (!stack.is(Items.TRIAL_KEY)) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(DATA)) {
            return Optional.empty();
        }
        String id = data.copyTag().getCompound(DATA).getString(key);
        return id.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(id));
    }

    // Handing over

    public static boolean give(MinecraftServer server, UUID id, ResourceLocation kind) {
        return give(server, id, kind, Optional.empty());
    }

    public static boolean give(
            MinecraftServer server,
            UUID id,
            ResourceLocation kind,
            Optional<ResourceLocation> event) {
        var reward = new BagStore.Reward(kind, event);
        Optional<ItemStack> bag = stack(reward);
        if (bag.isEmpty()) {
            SlopCore.LOGGER.warn("There is no loot bag {}, so nobody gets one", kind);
            return false;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null && canTake(player)) {
            hand(player, bag.get());
        } else {
            BagStore.of(server).add(id, reward);
        }
        return true;
    }

    /** Whoever sees the death screen is still the dead one, whose inventory is lost. */
    private static boolean canTake(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.hasDisconnected();
    }

    private static void deliver(MinecraftServer server) {
        BagStore store = BagStore.of(server);
        if (store.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (canTake(player)) {
                store.pending(player.getUUID())
                        .forEach((id, count) ->
                                // One whose data pack is gone waits until it is back.
                                stack(id)
                                        .ifPresent(bag -> {
                                            store.remove(player.getUUID(), id);
                                            for (int i = 0; i < count; i++) {
                                                hand(player, bag.copy());
                                            }
                                        }));
            }
        }
    }

    private static void hand(ServerPlayer player, ItemStack bag) {
        Component name = bag.getHoverName();
        ItemEntity dropped = put(player, bag);
        if (dropped != null) {
            // It is theirs alone to pick up, once there is room.
            dropped.setTarget(player.getUUID());
        }
        player.displayClientMessage(
                Component.translatableWithFallback(
                        "message." + SlopCore.MOD_ID + ".loot_bag", "You receive: %s", name),
                true);
        sound(player, SoundEvents.BUNDLE_INSERT);
    }

    /** Into the inventory, and what has no room there to their feet. Null if nothing fell. */
    private static ItemEntity put(ServerPlayer player, ItemStack stack) {
        // In creative the inventory swallows what doesn't fit.
        boolean room = player.getInventory().getFreeSlot() >= 0 || !player.hasInfiniteMaterials();
        if (room) {
            player.getInventory().add(stack);
        }
        if (stack.isEmpty()) {
            return null;
        }
        ItemEntity dropped = player.drop(stack, false);
        if (dropped != null) {
            dropped.setNoPickUpDelay();
            dropped.setDeltaMovement(Vec3.ZERO);
            dropped.setExtendedLifetime();
        }
        return dropped;
    }

    // Opening

    private static InteractionResultHolder<ItemStack> use(
            Player user, Level level, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        Optional<ResourceLocation> kind = kind(stack);
        if (kind.isEmpty() || user.isSpectator()) {
            return InteractionResultHolder.pass(stack);
        }
        if (user instanceof ServerPlayer player
                && !open(player, stack, kind.get(), player.getRandom())) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.success(stack);
    }

    private static boolean open(
            ServerPlayer player, ItemStack stack, ResourceLocation kind, RandomSource random) {
        Optional<List<ItemStack>> content = draw(player, kind, event(stack), random);
        if (content.isEmpty()) {
            // Its data pack is gone. The bag is kept, as it may come back.
            player.displayClientMessage(
                    Component.translatableWithFallback(
                            "message." + SlopCore.MOD_ID + ".loot_bag.stuck", "It won't open"),
                    true);
            return false;
        }
        // First, so that its slot is free for what was in it.
        stack.consume(1, player);
        content.get().forEach(found -> put(player, found));
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.7)).subtract(0, 0.4, 0);
        Effects.draw(
                player.serverLevel(),
                ParticleTypes.SOUL,
                new Shape.Cloud(at, 5, new Vec3(0.15, 0.1, 0.15), 0.03));
        Effects.draw(
                player.serverLevel(),
                ParticleTypes.SMOKE,
                new Shape.Cloud(at, 14, new Vec3(0.2, 0.12, 0.2), 0.02));
        sound(player, SoundEvents.BUNDLE_DROP_CONTENTS);
        return true;
    }

    /** What a bag of this kind holds this time. Empty if there is no such kind or loot table. */
    public static Optional<List<ItemStack>> draw(
            ServerPlayer player, ResourceLocation kind, RandomSource random) {
        return draw(player, kind, Optional.empty(), random);
    }

    public static Optional<List<ItemStack>> draw(
            ServerPlayer player,
            ResourceLocation kind,
            Optional<ResourceLocation> event,
            RandomSource random) {
        ServerLevel level = player.serverLevel();
        BagKind found = BagKinds.get(kind).orElse(null);
        if (found == null) {
            return Optional.empty();
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(found.lootTable());
        if (table == LootTable.EMPTY) {
            return Optional.empty();
        }
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, player.position())
                        .withParameter(LootContextParams.THIS_ENTITY, player)
                        .withLuck(player.getLuck())
                        .create(LootContextParamSets.GIFT);
        List<ItemStack> content = new ArrayList<>(table.getRandomItems(params, random));
        found.gear().ifPresent(gear -> content.addAll(gear.draw(player, random)));
        UniqueDrops.draw(
                        level,
                        event.isPresent() ? Kind.EVENT : Kind.BOSS,
                        event.orElse(kind),
                        random)
                .forEach(content::add);
        return Optional.of(content);
    }

    private static void sound(ServerPlayer player, SoundEvent sound) {
        player.serverLevel()
                .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        sound,
                        SoundSource.PLAYERS,
                        0.8F,
                        0.8F);
    }
}
