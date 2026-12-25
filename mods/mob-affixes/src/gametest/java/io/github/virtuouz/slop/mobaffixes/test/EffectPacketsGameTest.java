package io.github.virtuouz.slop.mobaffixes.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.impl.effect.EffectsPayload;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The particle packets of a fight, which used to be one for every dot drawn. */
public final class EffectPacketsGameTest implements FabricGameTest {
    private static final int HIGH = 200;
    private static final int TICKS = 300;
    private static final int MOST = 50;

    @GameTest(template = EMPTY_STRUCTURE, batch = "effect_packets", timeoutTicks = 500)
    public void aFightSendsAPlayerFewParticlePackets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                helper.setBlock(new BlockPos(x, HIGH, z), Blocks.BEDROCK);
            }
        }
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "watched"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER,
                                List.of(EffectsPayload.TYPE.id()))));
        player.setGameMode(GameType.SURVIVAL);
        Vec3 middle = helper.absoluteVec(new Vec3(0.5, HIGH + 1, 0.5));
        player.teleportTo(middle.x, middle.y, middle.z);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000, 4));

        List<Mob> mobs = new ArrayList<>();
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), level.getRandom());
        for (int i = 0; i < 12; i++) {
            Mob mob = (i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON).create(level);
            double angle = Math.PI * 2 * i / 12;
            mob.moveTo(
                    middle.x + Math.cos(angle) * 8,
                    middle.y,
                    middle.z + Math.sin(angle) * 8,
                    0,
                    0);
            mob.setPersistenceRequired();
            Tier tier = i < 4 ? Tier.NETHERITE : Tier.DIAMOND;
            AffixedMobs.assign(
                    mob, tier, roller.rollKeywords(tier, AffixedMobs.typeOf(mob), false), false);
            level.addFreshEntity(mob);
            mob.setTarget(player);
            mobs.add(mob);
        }

        int[] tick = {0};
        int[] most = {0};
        int[] drawn = {0};
        helper.onEachTick(() -> {
            channel.runPendingTasks();
            int packets = 0;
            Object sent;
            while ((sent = channel.readOutbound()) != null) {
                List<Object> all = new ArrayList<>();
                if (sent instanceof ClientboundBundlePacket bundle) {
                    bundle.subPackets().forEach(all::add);
                } else {
                    all.add(sent);
                }
                for (Object packet : all) {
                    if (packet instanceof ClientboundLevelParticlesPacket) {
                        packets++;
                    } else if (packet instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof EffectsPayload effects) {
                        packets++;
                        drawn[0] += effects.drawings().size();
                    }
                }
            }
            // The first ticks hold what came with joining.
            if (++tick[0] > 5) {
                most[0] = Math.max(most[0], packets);
                player.setHealth(player.getMaxHealth());
                player.teleportTo(middle.x, middle.y, middle.z);
            }
        });
        helper.runAtTickTime(
                TICKS,
                () -> {
                    SlopMobAffixes.LOGGER.info(
                            "Particle packets for a player: at most {} in a tick, {} drawings in {}"
                                    + " ticks",
                            most[0],
                            drawn[0],
                            TICKS);
                    mobs.forEach(Mob::discard);
                    level.getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(20))
                            .forEach(Mob::discard);
                    level.getServer().getPlayerList().remove(player);
                    helper.assertTrue(drawn[0] > 100, "too little was drawn: " + drawn[0]);
                    helper.assertTrue(most[0] <= MOST, most[0] + " packets in a tick");
                    helper.succeed();
                });
    }
}
