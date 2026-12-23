package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TemporaryWebs;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.attachment.AttachmentTargetImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class WildKeywordsGameTest implements FabricGameTest {
    // Far enough above the other tests that auras and teleports stay in this one.
    private static final int HIGH = 60;

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildKeywordsOnlyFitTheirMobs(GameTestHelper helper) {
        refused(helper, EntityType.CAVE_SPIDER, Keywords.BROODMOTHER, Keywords.WEBS);
        refused(helper, EntityType.ENDERMITE, Keywords.WARPED, Keywords.DREAD);
        refused(helper, EntityType.HUSK, Keywords.PLAGUED, Keywords.COVEN);
        refused(helper, EntityType.ZOMBIE, Keywords.ACIDIC, Keywords.OOZE);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void broodmotherCallsCaveSpidersOncePerCooldown(GameTestHelper helper) {
        floor(helper);
        Mob spider =
                spawn(
                        helper,
                        EntityType.SPIDER,
                        Tier.IRON,
                        Keywords.BROODMOTHER,
                        Keywords.WEBS,
                        Keywords.VENOMOUS);
        Mob cow = still(helper, EntityType.COW, POS.south(2));
        helper.runAfterDelay(
                3,
                () -> {
                    same(helper, 0, Summons.of(spider).size(), "called without a target");
                    spider.setTarget(cow);
                });
        helper.runAfterDelay(
                5,
                () -> {
                    List<Mob> called = Summons.of(spider);
                    same(helper, 2, called.size(), "called");
                    for (Mob mob : called) {
                        same(helper, EntityType.CAVE_SPIDER, mob.getType(), "type");
                        mob.discard();
                    }
                });
        helper.runAfterDelay(
                20,
                () -> {
                    same(helper, 0, Summons.of(spider).size(), "called during the cooldown");
                    spider.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void websHoldTheTargetForAWhile(GameTestHelper helper) {
        floor(helper);
        Mob spider = spawn(helper, EntityType.SPIDER, Tier.GOLD, Keywords.WEBS, Keywords.VENOMOUS);
        BlockPos wet = new BlockPos(1, 2, 1);
        BlockPos dry = new BlockPos(6, 2, 1);
        BlockPos later = new BlockPos(6, 2, 6);
        Mob inPlant = still(helper, EntityType.COW, wet);
        Mob cow = still(helper, EntityType.COW, dry);
        Mob other = still(helper, EntityType.COW, later);
        helper.setBlock(wet, Blocks.TORCH);

        spider.doHurtTarget(inPlant);
        helper.assertBlockPresent(Blocks.TORCH, wet);
        // No web was placed, so no cooldown was used.
        spider.doHurtTarget(cow);
        helper.assertBlockPresent(Blocks.COBWEB, dry);
        level(helper, cow, MobEffects.POISON, 1);
        spider.doHurtTarget(other);
        helper.assertBlockPresent(Blocks.AIR, later);

        BlockPos solid = new BlockPos(1, 1, 6);
        helper.assertFalse(
                TemporaryWebs.place(helper.getLevel(), helper.absolutePos(solid), 20),
                "placed in stone");
        helper.assertBlockPresent(Blocks.STONE, solid);

        // Write the level's saved data and read it back, as a restart would.
        AttachmentTargetImpl saved = (AttachmentTargetImpl) (Object) helper.getLevel();
        CompoundTag data = new CompoundTag();
        saved.fabric_writeAttachmentsToNbt(data, helper.getLevel().registryAccess());
        helper.assertTrue(data.toString().contains("temporary_webs"), "webs are not saved");
        saved.fabric_readAttachmentsFromNbt(data, helper.getLevel().registryAccess());

        helper.runAfterDelay(80, () -> helper.assertBlockPresent(Blocks.COBWEB, dry));
        helper.runAfterDelay(
                110,
                () -> {
                    helper.assertBlockPresent(Blocks.AIR, dry);
                    List.of(spider, inPlant, cow, other).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void warpedOnlyTeleportsToSafeSpots(GameTestHelper helper) {
        Mob enderman =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.ENDERMAN,
                                Tier.IRON,
                                Keywords.WARPED,
                                Keywords.DREAD,
                                Keywords.MOLTEN));
        BlockPos stand = POS.south(2).above(HIGH - 1);
        helper.setBlock(stand, Blocks.STONE);
        ServerPlayer player = survivor(helper, stand.above());
        Vec3 home = player.position();
        helper.runAfterDelay(
                70,
                () -> {
                    // Nothing but a drop around.
                    hit(helper, enderman, player);
                    same(helper, home, player.position(), "teleported over a drop");
                    level(helper, player, MobEffects.DARKNESS, 1);

                    List<BlockPos> traps =
                            List.of(
                                    unsafe(helper, stand.east(2), Blocks.STONE, Blocks.LAVA),
                                    unsafe(helper, stand.west(2), Blocks.STONE, Blocks.WATER),
                                    unsafe(helper, stand.north(3), Blocks.NETHERRACK, Blocks.FIRE),
                                    unsafe(helper, stand.south(2), Blocks.SAND, Blocks.CACTUS),
                                    unsafe(helper, stand.east(4), Blocks.MAGMA_BLOCK, Blocks.AIR));
                    BlockPos low = stand.west(4);
                    helper.setBlock(low, Blocks.STONE);
                    helper.setBlock(low.above(2), Blocks.GLASS_PANE);
                    for (int i = 0; i < 10; i++) {
                        hit(helper, enderman, player);
                        same(helper, home, player.position(), "teleported somewhere unsafe");
                    }

                    BlockPos safe = stand.south(4);
                    helper.setBlock(safe, Blocks.STONE);

                    // A raised shield stops the hit and the teleport.
                    player.setYRot(180);
                    player.setYHeadRot(180);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    for (int i = 0; i < 8; i++) {
                        player.doTick();
                    }
                    helper.assertTrue(player.isBlocking(), "not blocking");
                    // Ticking also moved the player by the knockback of earlier hits.
                    player.teleportTo(home.x, home.y, home.z);
                    hit(helper, enderman, player);
                    near(helper, player.getMaxHealth(), player.getHealth(), "blocked");
                    same(helper, home, player.position(), "teleported through a shield");
                    player.stopUsingItem();
                    player.setDeltaMovement(Vec3.ZERO);

                    hit(helper, enderman, player);
                    same(
                            helper,
                            Vec3.atBottomCenterOf(helper.absolutePos(safe.above())),
                            player.position(),
                            "safe spot");

                    remove(helper, player);
                    enderman.discard();
                    helper.setBlock(safe, Blocks.AIR);
                    helper.setBlock(stand, Blocks.AIR);
                    helper.setBlock(low, Blocks.AIR);
                    helper.setBlock(low.above(2), Blocks.AIR);
                    for (BlockPos trap : traps) {
                        helper.setBlock(trap.above(), Blocks.AIR);
                        helper.setBlock(trap, Blocks.AIR);
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 220)
    public void plaguedPoisonsAndCovenHeals(GameTestHelper helper) {
        Mob witch =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.WITCH,
                                Tier.IRON,
                                Keywords.PLAGUED,
                                Keywords.COVEN,
                                Keywords.ARMORED));
        Mob ally = high(helper, spawn(helper, EntityType.HUSK, Tier.NONE));
        Mob cow = high(helper, spawn(helper, EntityType.COW, Tier.NONE));
        BlockPos beside = POS.south(2).above(HIGH);
        ServerPlayer near = survivor(helper, beside);
        ServerPlayer distant = survivor(helper, beside.south(5));
        ally.setHealth(5);
        cow.setHealth(5);
        helper.runAfterDelay(
                30,
                () -> {
                    level(helper, near, MobEffects.POISON, 1);
                    level(helper, distant, MobEffects.POISON, 0);
                    level(helper, witch, MobEffects.POISON, 0);
                    level(helper, ally, MobEffects.POISON, 0);
                    level(helper, cow, MobEffects.POISON, 0);
                    near(helper, 5, ally.getHealth(), "healed too soon");
                    remove(helper, near);
                    remove(helper, distant);
                });
        helper.runAfterDelay(150, () -> witch.setHealth(10));
        helper.runAfterDelay(
                165,
                () -> {
                    near(helper, 9, ally.getHealth(), "ally");
                    near(helper, 5, cow.getHealth(), "cow");
                    // Armored doesn't heal, and the coven skips its own witch.
                    near(helper, 10, witch.getHealth(), "witch");
                    List.of(witch, ally, cow).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void slimeContactGivesAcidAndOoze(GameTestHelper helper) {
        for (EntityType<? extends Slime> type : List.of(EntityType.SLIME, EntityType.MAGMA_CUBE)) {
            Slime slime = slime(helper, type, 2);
            Mob golem = still(helper, EntityType.IRON_GOLEM, POS);
            slime.push(golem);
            level(helper, golem, MobEffects.WEAKNESS, 1);
            level(helper, golem, MobEffects.MOVEMENT_SLOWDOWN, 2);
            level(helper, golem, MobEffects.POISON, 1);

            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(slime.position());
            slime.playerTouch(player);
            level(helper, player, MobEffects.WEAKNESS, 1);
            level(helper, player, MobEffects.MOVEMENT_SLOWDOWN, 2);
            slime.discard();
            golem.discard();

            // Tiny magma cubes hurt, tiny slimes don't.
            Slime tiny = slime(helper, type, 1);
            Mob touched = still(helper, EntityType.IRON_GOLEM, POS);
            tiny.push(touched);
            int expected = type == EntityType.MAGMA_CUBE ? 1 : 0;
            level(helper, touched, MobEffects.WEAKNESS, expected);
            tiny.discard();
            touched.discard();
        }
        helper.succeed();
    }

    private static void refused(GameTestHelper helper, EntityType<?> wrong, Keyword... keywords) {
        for (Keyword keyword : keywords) {
            try {
                AffixRequest.parse(EntityType.getKey(wrong), keyword.id());
                helper.fail(keyword.id() + " was allowed on " + wrong.toShortString());
            } catch (AffixRequest.InvalidRequestException expected) {
                helper.assertTrue(
                        expected.getMessage().contains("can't be used"), expected.getMessage());
            }
        }
    }

    /** With AI, because slimes without it deal no contact damage. */
    private static Slime slime(GameTestHelper helper, EntityType<? extends Slime> type, int size) {
        Slime slime =
                spawn(helper, type, Tier.IRON, Keywords.ACIDIC, Keywords.OOZE, Keywords.VENOMOUS);
        slime.setSize(size, true);
        slime.setNoAi(false);
        return slime;
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Mob still(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setNoAi(true);
        return mob;
    }

    private static Mob high(GameTestHelper helper, Mob mob) {
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
    }

    /** A real server player in survival. The helper's own mock is always in creative. */
    private static ServerPlayer survivor(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "wild-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        player.teleportTo(spot.x, spot.y, spot.z);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void hit(GameTestHelper helper, Mob mob, ServerPlayer player) {
        player.invulnerableTime = 0;
        player.setHealth(player.getMaxHealth());
        boolean hurt = mob.doHurtTarget(player);
        helper.assertTrue(hurt || player.isBlocking(), "the hit did not land");
    }

    private static BlockPos unsafe(GameTestHelper helper, BlockPos pos, Block floor, Block on) {
        helper.setBlock(pos, floor);
        helper.setBlock(pos.above(), on);
        return pos;
    }

    /** Level 0 means it shouldn't have the effect. */
    private static void level(
            GameTestHelper helper, LivingEntity entity, Holder<MobEffect> effect, int level) {
        MobEffectInstance instance = entity.getEffect(effect);
        same(
                helper,
                level,
                instance == null ? 0 : instance.getAmplifier() + 1,
                effect.getRegisteredName() + " on " + entity.getType().toShortString());
    }
}
