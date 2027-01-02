package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class DartTrial implements ModInitializer, Action {
    static final boolean WIDE =
            Boolean.getBoolean("slop.wideTrial")
                    || System.getProperty("slop.shots", "").contains("trial wide");
    static final boolean ENABLED =
            WIDE
                    || Boolean.getBoolean("slop.dartTrial")
                    || System.getProperty("slop.shots", "").contains("trial dart");
    private static final ResourceLocation SWITCH = id("switch_dart");
    private static final Map<ServerPlayer, DartTrial> players = new HashMap<>();
    static Item item;
    private ItemStack held = ItemStack.EMPTY;
    private int slot;
    private boolean extended;
    private int blow;
    private long ready;
    private boolean buffered;
    private DartShot shot;
    private static final Map<UUID, Long> cooldowns = new HashMap<>();
    private DartHook ride;
    private LivingEntity marked;
    private long until;

    record Use(boolean cast, int buttons) implements CustomPacketPayload {
        static final Type<Use> TYPE = new Type<>(id("dart_use"));
        static final StreamCodec<FriendlyByteBuf, Use> CODEC =
                StreamCodec.of(
                        (b, v) -> {
                            b.writeBoolean(v.cast);
                            b.writeByte(v.buttons);
                        },
                        b -> new Use(b.readBoolean(), b.readUnsignedByte()));

        public Type<Use> type() {
            return TYPE;
        }
    }

    private DartFrame frame;

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_testbed", path);
    }

    record Attack() implements CustomPacketPayload {
        static final Type<Attack> TYPE = new Type<>(id("dart_attack"));

        public Type<Attack> type() {
            return TYPE;
        }
    }

    @Override
    public void onInitialize() {
        if (!ENABLED) return;
        item =
                Registry.register(
                        BuiltInRegistries.ITEM,
                        id("rope_dart"),
                        new Item(new Item.Properties().stacksTo(1)) {
                            @Override
                            public Component getName(ItemStack stack) {
                                return Component.literal("Trial rope dart");
                            }
                        });
        Abilities.base((data, stack) -> stack.is(item) ? Optional.of(SWITCH) : Optional.empty());
        Abilities.skills((data, key) ->
                key.equals(SWITCH)
                        ? Optional.of(
                                new Abilities.Skill(Component.literal("Switch stance"), 0, this))
                        : Optional.empty());
        PayloadTypeRegistry.playC2S().register(Attack.TYPE, StreamCodec.unit(new Attack()));
        PayloadTypeRegistry.playS2C().register(DartFrame.TYPE, DartFrame.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Attack.TYPE, (packet, context) -> press(context.player(), false));
        PayloadTypeRegistry.playC2S().register(Use.TYPE, Use.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                Use.TYPE,
                (packet, context) -> {
                    var p = context.player();
                    if (!allowed(p)) return;
                    if (packet.cast) {
                        players.computeIfAbsent(p, k -> new DartTrial())
                                .hook(p, p.server.getTickCount(), packet.buttons);
                    } else {
                        var state = players.get(p);
                        if (state != null && state.ride != null) state.ride.input(packet.buttons);
                    }
                });
        EntityTrackingEvents.START_TRACKING.register((actor, viewer) -> {
            if (actor instanceof ServerPlayer owner && players.containsKey(owner))
                send(viewer, players.get(owner).snapshot());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            players.clear();
            cooldowns.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            cooldowns.values().removeIf(end -> end <= server.getTickCount());
            players.entrySet()
                    .removeIf(e -> {
                        if (e.getValue().holds(e.getKey())) return false;
                        if (!e.getKey().isRemoved()) broadcast(e.getKey(), idle(e.getKey(), false));
                        return true;
                    });
            for (var p : server.getPlayerList().getPlayers()) {
                var state = players.get(p);
                if (state != null) state.tick(p, server.getTickCount());
            }
        });
    }

    public ResourceLocation type() {
        return SWITCH;
    }

    public void run(EffectContext context) {
        press(context.owner(), true);
    }

    private static void send(ServerPlayer viewer, DartFrame frame) {
        if (ServerPlayNetworking.canSend(viewer, DartFrame.TYPE))
            ServerPlayNetworking.send(viewer, frame);
    }

    private static void broadcast(ServerPlayer owner, DartFrame frame) {
        send(owner, frame);
        for (var viewer : PlayerLookup.tracking(owner)) send(viewer, frame);
    }

    DartFrame snapshot() {
        return frame;
    }

    private static DartFrame idle(ServerPlayer p, boolean extended) {
        return new DartFrame(p.getId(), extended, 0, Vec3.ZERO, Vec3.ZERO);
    }

    boolean holds(ServerPlayer p) {
        return p.isAlive()
                && !p.isRemoved()
                && p.getMainHandItem() == held
                && p.getInventory().selected == slot;
    }

    static boolean allowed(ServerPlayer p) {
        return Swings.canFight(p)
                && p.getMainHandItem().is(item)
                && p.getOffhandItem().isEmpty()
                && !p.isUsingItem();
    }

    static void press(ServerPlayer p, boolean change) {
        if (!allowed(p)) return;
        var state = players.computeIfAbsent(p, k -> new DartTrial());
        state.start(p, p.server.getTickCount(), change);
    }

    private void equip(ServerPlayer p) {
        if (!holds(p)) {
            ride = null;
            marked = null;
            frame = idle(p, false);
            held = p.getMainHandItem();
            slot = p.getInventory().selected;
            extended = false;
            ready = 0;
            blow = 0;
            shot = null;
            buffered = false;
        }
    }

    boolean hook(ServerPlayer p, long now, int buttons) {
        if (!allowed(p)) return false;
        equip(p);
        if (ride != null) return false;
        var victim = now < until ? marked : null;
        if (victim == null
                && (shot != null || now < ready || now < cooldowns.getOrDefault(p.getUUID(), 0L)))
            return false;
        ride = DartHook.cast(p, victim, buttons);
        if (ride == null) return false;
        if (!System.getProperty("slop.shots", "").isBlank())
            org.slf4j.LoggerFactory.getLogger("rope")
                    .info(
                            "ride tick={} closing={} yank={} anchor={}",
                            now,
                            ride.closing,
                            ride.yank,
                            ride.anchor());
        if (!ride.closing) cooldowns.put(p.getUUID(), now + 80);
        marked = null;
        shot = null;
        buffered = false;
        ready = now;
        return true;
    }

    void start(ServerPlayer p, long now, boolean change) {
        equip(p);
        if (ride != null) {
            if (!change) ride.input(DartHook.ATTACK);
            return;
        }
        if (shot != null && shot.finished()) shot = null;
        if (now < ready || shot != null) {
            if (!change && now >= ready - 2) buffered = true;
            return;
        }
        if (change) extended = !extended;
        blow = next(blow, extended, change || now > ready + 10);
        if (!System.getProperty("slop.shots", "").isBlank())
            org.slf4j.LoggerFactory.getLogger("rope")
                    .info("attack tick={} switch={} long={} blow={}", now, change, extended, blow);
        var clip =
                change
                        ? (extended ? DartMotion.OUT : DartMotion.IN)
                        : (extended ? DartMotion.LONG : DartMotion.SHORT);
        ready = now + (extended ? period(true) : clip.length(blow));
        shot = new DartShot(p, extended, blow, clip);
        if (change) blow = 0;
        frame = shot.frame();
        broadcast(p, frame);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
    }

    static int period(boolean extended) {
        return extended ? 9 : 6;
    }

    static int next(int blow, boolean extended, boolean reset) {
        return reset ? 1 : blow % (extended ? 4 : 5) + 1;
    }

    void tick(ServerPlayer p, long now) {
        if (now >= until) marked = null;
        if (ride != null) {
            if (holds(p) && ride.advance(p)) {
                var anchor = ride.anchor();
                frame = ride.pose(p, extended, anchor);
            } else {
                ride = null;
                frame = idle(p, extended);
            }
            broadcast(p, frame);
            return;
        }
        if (shot != null) {
            if (!allowed(p) || shot.finished()) {
                shot = null;
                frame = idle(p, extended);
            } else {
                frame = shot.advance(p);
                var hit = shot.takeHit();
                if (hit != null) {
                    marked = hit;
                    until = now + 15;
                }
            }
            broadcast(p, frame);
        }
        if (buffered && now >= ready && shot == null) {
            buffered = false;
            if (allowed(p)) start(p, now, false);
        }
    }
}
