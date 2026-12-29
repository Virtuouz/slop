package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Both mods watch the same attack, and only together could one cut set an effect off twice. */
public final class SwingEffectGameTest implements FabricGameTest {
    // A sword's cut has passed the enemy by its fifth tick, light or heavy.
    private static final int HIT = 5;
    // The key is held for so long before the heavy cut begins.
    private static final int HELD = 6;

    static final Map<UUID, List<String>> ACTED = new ConcurrentHashMap<>();

    static {
        Effects.BEFORE.register(context -> {
            ACTED.computeIfAbsent(context.owner().getUUID(), key -> new ArrayList<>())
                    .add(context.effect().getPath());
            return true;
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwingSetsOffAHitEffectOnce(GameTestHelper helper) {
        swing(helper, 20, List.of("bleeding"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwingThatKillsSetsOffAKillEffectOnce(GameTestHelper helper) {
        swing(helper, 1, List.of("last_breath"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHeavySwingSetsOffAHeavyHitEffect(GameTestHelper helper) {
        swing(helper, 1, 20, List.of("testbed_heavy"), List.of("testbed_heavy"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLightSwingLeavesAHeavyHitEffectAlone(GameTestHelper helper) {
        swing(helper, 0, 20, List.of("testbed_heavy"), List.of());
    }

    private static void swing(GameTestHelper helper, float health, List<String> effects) {
        swing(helper, 0, health, effects, effects);
    }

    /**
     * One cut at a husk, with a sword that has these effects. Those in {@code acting} must act
     * once each, the others not at all.
     */
    private static void swing(
            GameTestHelper helper,
            int kind,
            float health,
            List<String> effects,
            List<String> acting) {
        int hit = kind == 0 ? HIT : HELD + HIT;
        ServerPlayer player = player(helper, weapon(helper, effects));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        husk.setHealth(health);
        helper.runAfterDelay(
                1,
                () -> {
                    if (kind == 0) {
                        helper.assertTrue(Cuts.tap(player), "Cut refused");
                    } else {
                        Cuts.hold(helper, player);
                    }
                });
        helper.runAfterDelay(
                1 + hit + 5,
                () -> {
                    helper.assertTrue(husk.getHealth() < health, "The swing hit nothing");
                    helper.assertTrue(
                            husk.isDeadOrDying() == (health == 1),
                            "Health left: " + husk.getHealth());
                    List<String> acted = ACTED.getOrDefault(player.getUUID(), List.of());
                    helper.assertTrue(acted.equals(acting), "Acted: " + acted);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    static ItemStack weapon(GameTestHelper helper, List<String> effects) {
        List<RolledEffect> rolled =
                effects.stream()
                        .map(name ->
                                new RolledEffect(
                                        ResourceLocation.fromNamespaceAndPath("slop_weapons", name),
                                        0.1))
                        .toList();
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                rolled,
                                List.of(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    static ServerPlayer player(GameTestHelper helper, ItemStack weapon) {
        return player(helper, weapon, new Vec3(3.5, 2, 1.5));
    }

    static ServerPlayer player(GameTestHelper helper, ItemStack weapon, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "both-mods"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(at);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        Cuts.ground(helper, player, channel);
        player.getInventory().setItem(player.getInventory().selected, weapon);
        player.setOnGround(true);
        return player;
    }
}
