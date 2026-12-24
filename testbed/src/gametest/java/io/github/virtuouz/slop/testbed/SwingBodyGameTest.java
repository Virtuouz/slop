package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.body.Body;
import io.github.virtuouz.slop.mobaffixes.body.Slot;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The combat engine's swings against a mob of several parts. */
public final class SwingBodyGameTest implements FabricGameTest {
    // Close enough to a sword's hit moment for the server's window.
    private static final int HIT = 7;

    /** Parts at fixed places around the mob. */
    private static final class Parts extends Body {
        private final List<Vec3> offsets;

        private Parts(Vec3... offsets) {
            this.offsets = List.of(offsets);
        }

        @Override
        protected List<Slot> layout(Mob mob) {
            return offsets.stream()
                    .map(offset -> new Slot(mob.position().add(offset), 0.8, 2))
                    .toList();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwingThroughSeveralPartsHitsOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // What the same swing does to a mob of one box.
        Mob plain = husk(helper, new Vec3(3.5, 2, 3.5));
        Mob[] bodied = new Mob[1];
        float[] once = {0};
        helper.runAfterDelay(
                1, () -> helper.assertTrue(Swings.attack(player, 1, 0), "Swing refused"));
        helper.runAfterDelay(
                1 + HIT,
                () -> helper.assertTrue(Swings.hits(player, 1, List.of(plain.getId())), "Hits"));
        helper.runAfterDelay(
                1 + HIT + 2,
                () -> {
                    once[0] = plain.getMaxHealth() - plain.getHealth();
                    helper.assertTrue(once[0] > 0, "The swing hit nothing");
                    plain.discard();
                    bodied[0] = husk(helper, new Vec3(3.5, 2, 3.5));
                    Bodies.give(
                            bodied[0], new Parts(new Vec3(-0.9, 0, -0.5), new Vec3(0.9, 0, -0.5)));
                });
        // Long enough for the next swing to start.
        helper.runAfterDelay(
                40, () -> helper.assertTrue(Swings.attack(player, 2, 0), "Swing refused"));
        helper.runAfterDelay(
                40 + HIT,
                () -> {
                    List<Integer> ids = new ArrayList<>();
                    Bodies.parts(bodied[0]).forEach(part -> ids.add(part.getId()));
                    helper.assertTrue(ids.size() == 2, "Parts: " + ids.size());
                    ids.add(bodied[0].getId());
                    helper.assertTrue(Swings.hits(player, 2, ids), "Hits refused");
                });
        helper.runAfterDelay(
                40 + HIT + 2,
                () -> {
                    float lost = bodied[0].getMaxHealth() - bodied[0].getHealth();
                    // The second attack of a combo may do more or less than the first.
                    double share =
                            light(helper, player).get(1).damage()
                                    / light(helper, player).get(0).damage();
                    helper.assertTrue(
                            Math.abs(lost - once[0] * share) < 0.5 && lost > 0,
                            "Lost " + lost + ", a single box " + once[0] + " times " + share);
                    bodied[0].discard();
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPartInTheArcCountsWithoutBeingAimedAt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        // Out of reach itself, with one part beside the line of sight.
        Mob husk = husk(helper, new Vec3(3.5, 2, 7.5));
        Bodies.give(husk, new Parts(new Vec3(0.9, 0, -4.5)));
        helper.runAfterDelay(
                2,
                () -> {
                    Interaction part = Bodies.parts(husk).getFirst();
                    HitShape shape = light(helper, player).get(0).shape();
                    Vec3 eyes = player.getEyePosition();
                    helper.assertTrue(
                            part.getBoundingBox()
                                    .clip(eyes, eyes.add(player.getLookAngle().scale(6)))
                                    .isEmpty(),
                            "aimed at");
                    List<Entity> taken = Targets.in(player, Targets.reaching(player, shape));
                    helper.assertTrue(taken.equals(List.of(part)), "In the arc: " + taken);
                    // So a click at a block behind it swings instead of mining.
                    helper.assertFalse(Targets.mines(player, shape), "mines");
                    helper.assertTrue(Swings.attack(player, 1, 0), "Swing refused");
                });
        helper.runAfterDelay(
                2 + HIT,
                () -> {
                    int id = Bodies.parts(husk).getFirst().getId();
                    helper.assertTrue(Swings.hits(player, 1, List.of(id)), "Hits refused");
                });
        helper.runAfterDelay(
                2 + HIT + 2,
                () -> {
                    helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "Not hurt");
                    husk.discard();
                    end(helper, player);
                });
    }

    private static List<io.github.virtuouz.slop.combat.api.Attack> light(
            GameTestHelper helper, ServerPlayer player) {
        return Movesets.of(helper.getLevel().registryAccess(), player.getMainHandItem())
                .orElseThrow()
                .moveset()
                .light();
    }

    private static Mob husk(GameTestHelper helper, Vec3 at) {
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        husk.moveTo(helper.absoluteVec(at));
        husk.setNoAi(true);
        husk.setPersistenceRequired();
        // Only a mob with a tier moves its body along, and only if it has one as it enters the
        // level. The size stays.
        Sizes.pin(husk, 1, 0, 0);
        AffixedMobs.assign(husk, Tier.LEATHER, List.of(), false);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        husk.setHealth(husk.getMaxHealth());
        helper.getLevel().addFreshEntity(husk);
        return husk;
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "both-mods"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 1.5));
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.getInventory()
                .setItem(player.getInventory().selected, new ItemStack(Items.IRON_SWORD));
        player.setOnGround(true);
        return player;
    }
}
