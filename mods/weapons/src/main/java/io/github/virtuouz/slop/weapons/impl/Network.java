package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Standalone ability presses and the settings a player's game needs for the tooltip and the anvil.
 */
public final class Network {
    private Network() {}

    public record Settings(
            double powerScale,
            double maxShare,
            boolean engine,
            int gemsPerWeapon,
            int activeGems,
            int rerollMaterials,
            int rerollLevels,
            double effectPower,
            boolean craftedRolls,
            boolean joinedRolls,
            boolean tradeRolls,
            boolean anvilRolls,
            List<String> excluded)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Settings> TYPE = payload("settings");
        private static final StreamCodec<ByteBuf, List<String>> STRINGS =
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
        // By hand: there are more fields than composite takes.
        static final StreamCodec<ByteBuf, Settings> CODEC =
                StreamCodec.of(
                        (buffer, settings) -> {
                            buffer.writeDouble(settings.powerScale);
                            buffer.writeDouble(settings.maxShare);
                            buffer.writeBoolean(settings.engine);
                            VarInt.write(buffer, settings.gemsPerWeapon);
                            VarInt.write(buffer, settings.activeGems);
                            VarInt.write(buffer, settings.rerollMaterials);
                            VarInt.write(buffer, settings.rerollLevels);
                            buffer.writeDouble(settings.effectPower);
                            buffer.writeBoolean(settings.craftedRolls);
                            buffer.writeBoolean(settings.joinedRolls);
                            buffer.writeBoolean(settings.tradeRolls);
                            buffer.writeBoolean(settings.anvilRolls);
                            STRINGS.encode(buffer, settings.excluded);
                        },
                        buffer ->
                                new Settings(
                                        buffer.readDouble(),
                                        buffer.readDouble(),
                                        buffer.readBoolean(),
                                        VarInt.read(buffer),
                                        VarInt.read(buffer),
                                        VarInt.read(buffer),
                                        VarInt.read(buffer),
                                        buffer.readDouble(),
                                        buffer.readBoolean(),
                                        buffer.readBoolean(),
                                        buffer.readBoolean(),
                                        buffer.readBoolean(),
                                        STRINGS.decode(buffer)));

        /** Whether the anvil may roll this other weapon. */
        boolean rollsAtAnvil(ItemStack stack) {
            // What has a roll that can't be read is left alone.
            return anvilRolls
                    && OtherKinds.canRoll(stack, excluded)
                    && (!OtherRoll.present(stack) || OtherRoll.read(stack).isPresent());
        }

        /** What this game has itself. */
        public static Settings own() {
            WeaponConfig config = WeaponConfig.file().get();
            return new Settings(
                    config.powerScale(),
                    config.maxShare(),
                    CombatSignals.isActive(),
                    config.gemsPerWeapon(),
                    config.activeGems(),
                    config.rerollMaterials(),
                    config.rerollLevels(),
                    config.otherWeapons().effectPower(),
                    config.otherWeapons().enabled() && config.otherWeapons().craftedChance() > 0,
                    config.otherWeapons().craftedChance() > 0,
                    config.otherWeapons().enabled() && config.otherWeapons().tradeChance() > 0,
                    config.otherWeapons().enabled(),
                    config.otherWeapons().excluded());
        }

        @Override
        public CustomPacketPayload.Type<Settings> type() {
            return TYPE;
        }
    }

    /** Only without Combat. The server looks up the slot again on the current stack. */
    public record Press(int slot) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Press> TYPE = payload("press");
        static final StreamCodec<ByteBuf, Press> CODEC =
                ByteBufCodecs.VAR_INT.map(Press::new, Press::slot);

        @Override
        public CustomPacketPayload.Type<Press> type() {
            return TYPE;
        }
    }

    // Mashing the key mustn't set effects off faster than this.
    private static final int SKILL_TICKS = 10;
    private static final Map<ServerPlayer, Map<ResourceLocation, Integer>> PRESSED =
            new WeakHashMap<>();
    // The player's game says who looks at tooltips; a server has nobody.
    private static Supplier<Player> viewer = () -> null;
    private static SyncedSettings<Settings> settings;

    public static void viewer(Supplier<Player> player) {
        viewer = player;
    }

    static Player viewer() {
        return viewer.get();
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<Settings> settings() {
        return settings;
    }

    /** The server's settings, or this game's own while it has none. */
    public static Settings shown() {
        return settings.shown();
    }

    static void register() {
        ItemSkills.register();
        settings =
                SyncedSettings.register(
                        Settings.TYPE, Settings.CODEC, Settings::own, Parts.SETTINGS);
        PayloadTypeRegistry.playS2C().register(SpellRelease.TYPE, SpellRelease.CODEC);
        if (!CombatSignals.isActive()) {
            PayloadTypeRegistry.playC2S().register(Press.TYPE, Press.CODEC);
            ServerPlayNetworking.registerGlobalReceiver(
                    Press.TYPE, (payload, context) -> press(context.player(), payload.slot()));
        }
    }

    public static Optional<ResourceLocation> standalone(Player player, ItemStack stack, int slot) {
        if (slot < 2 || slot > Abilities.SLOTS) return Optional.empty();
        var access = player.registryAccess();
        var ids = Abilities.own(access, stack);
        return slot - 2 < ids.size()
                ? Optional.of(ids.get(slot - 2))
                        .filter(id -> Abilities.skill(access, id).isPresent())
                : Optional.empty();
    }

    static void press(ServerPlayer player, int slot) {
        if (CombatSignals.isActive()
                || !player.isAlive()
                || player.isSpectator()
                || player.isSleeping()
                || Held.is(player)
                || Downed.is(player)) return;
        int now = player.server.getTickCount();
        standalone(player, player.getMainHandItem(), slot)
                .ifPresent(id -> {
                    var action =
                            Abilities.skill(player.registryAccess(), id).orElseThrow().action();
                    var pressed = PRESSED.computeIfAbsent(player, ignored -> new HashMap<>());
                    Integer last = pressed.get(id);
                    if (last != null && now >= last && now - last < SKILL_TICKS) return;
                    pressed.put(id, now);
                    action.run(
                            new EffectContext(player, Optional.empty(), id, action.type(), 1, 0));
                });
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payload(
            String name) {
        return new CustomPacketPayload.Type<>(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name));
    }
}
