package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The weapon skill key, and the settings a player's game needs for the tooltip and the anvil. */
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
                    config.otherWeapons().enabled() && config.otherWeapons().tradeChance() > 0,
                    config.otherWeapons().enabled(),
                    config.otherWeapons().excluded());
        }

        @Override
        public CustomPacketPayload.Type<Settings> type() {
            return TYPE;
        }
    }

    /** The player pressed the weapon skill key. */
    public record Skill() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Skill> TYPE = payload("skill");
        static final StreamCodec<ByteBuf, Skill> CODEC = StreamCodec.unit(new Skill());

        @Override
        public CustomPacketPayload.Type<Skill> type() {
            return TYPE;
        }
    }

    // Mashing the key mustn't set effects off faster than this.
    private static final int SKILL_TICKS = 10;
    private static final Map<ServerPlayer, Integer> PRESSED = new WeakHashMap<>();
    private static Settings sent;
    // The player's game says who looks at tooltips; a server has nobody.
    private static Supplier<Player> viewer = () -> null;
    // Set by the player's game to what the server sent.
    private static volatile Settings received;

    public static void viewer(Supplier<Player> player) {
        viewer = player;
    }

    static Player viewer() {
        return viewer.get();
    }

    public static void receive(Settings settings) {
        received = settings;
    }

    /** The server's settings, or this game's own while it has none. */
    public static Settings shown() {
        Settings settings = received;
        return settings == null ? Settings.own() : settings;
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Settings.TYPE, Settings.CODEC);
        PayloadTypeRegistry.playC2S().register(Skill.TYPE, Skill.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Skill.TYPE, (payload, context) -> skill(context.player()));
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> send(handler.player, Settings.own()));
        // There is no event for /slop reload.
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.SETTINGS.server(server -> {
                    if (server.getTickCount() % 40 != 0) {
                        return;
                    }
                    Settings now = Settings.own();
                    if (!now.equals(sent)) {
                        sent = now;
                        server.getPlayerList().getPlayers().forEach(player -> send(player, now));
                    }
                }));
    }

    private static void skill(ServerPlayer player) {
        int now = player.server.getTickCount();
        Integer last = PRESSED.get(player);
        if (last == null || now - last >= SKILL_TICKS || now < last) {
            PRESSED.put(player, now);
            Effects.fire(
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "use"), player, null);
            ActiveGems.skill(player);
        }
    }

    private static void send(ServerPlayer player, Settings settings) {
        if (ServerPlayNetworking.canSend(player, Settings.TYPE)) {
            ServerPlayNetworking.send(player, settings);
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payload(
            String name) {
        return new CustomPacketPayload.Type<>(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name));
    }
}
