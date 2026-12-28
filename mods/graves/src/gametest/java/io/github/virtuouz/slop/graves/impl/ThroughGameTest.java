package io.github.virtuouz.slop.graves.impl;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A grave in the middle of a fight: only its owner's use button may find it. */
public final class ThroughGameTest implements FabricGameTest {
    /** One who died in the middle, and is back a step in front of it. */
    private static ServerPlayer back(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
        Party.die(player);
        player = party.respawn(player);
        GraveKeeper.look(party.store(), party.level, party.grave(player).id());
        player.setPos(party.at(4, 2, 2));
        look(player, party.grave(player).pos().add(0, 0.8, 0));
        return player;
    }

    private static void look(ServerPlayer player, Vec3 at) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, at);
    }

    private static Entity place(Party party, ServerPlayer player) {
        return party.level
                .getEntitiesOfClass(
                        Bodies.Place.class, AABB.ofSize(party.grave(player).pos(), 3, 3, 3))
                .getFirst();
    }

    private static HitResult nothing(ServerPlayer player) {
        Vec3 far = player.getEyePosition().add(player.getLookAngle().scale(5));
        return BlockHitResult.miss(far, Direction.UP, BlockPos.containing(far));
    }

    private static boolean opens(Party party, ServerPlayer player, HitResult hit) {
        return Aim.at(player, party.grave(player).pos(), hit).isPresent();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingThatLooksForATargetFindsIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = back(party);
            Entity place = place(party, player);
            helper.assertFalse(place.isPickable(), "A swing finds it");
            Vec3 eyes = player.getEyePosition();
            Vec3 to = eyes.add(player.getLookAngle().scale(4));
            helper.assertTrue(
                    ProjectileUtil.getEntityHitResult(
                                    player, eyes, to, new AABB(eyes, to), Entity::isPickable, 16)
                            == null,
                    "The crosshair finds it");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anArrowHitsWhoIsBehindIt(GameTestHelper helper) {
        Party party = new Party(helper);
        ServerPlayer player = back(party);
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 6));
        Arrow arrow = new Arrow(party.level, player, new ItemStack(Items.ARROW), null);
        // Through the middle of the box that players without the mod click.
        arrow.setPos(party.at(4, 2.4, 2.8));
        arrow.shoot(0, 0, 1, 3, 0);
        party.level.addFreshEntity(arrow);
        helper.runAfterDelay(
                5,
                () -> {
                    try (party) {
                        helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), "Not hit");
                        party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "In the grave");
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBlockCanBePlacedInIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = back(party);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
            BlockPos in = BlockPos.containing(party.grave(player).pos());
            BlockHitResult ground =
                    new BlockHitResult(
                            Vec3.atBottomCenterOf(in), Direction.UP, in.below(), false);
            player.getMainHandItem()
                    .useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, ground));
            helper.assertTrue(party.level.getBlockState(in).is(Blocks.STONE), "Not placed");
        }
        helper.succeed();
    }

    /** They still have the game's own click, but it is too low to be in the way of a blow. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutTheModABlowGoesOverIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = back(party);
            AABB box = place(party, player).getBoundingBox();
            Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 4.8));
            Vec3 eyes = player.getEyePosition();
            helper.assertTrue(
                    box.clip(eyes, mob.getBoundingBox().getCenter()).isEmpty(),
                    "In the way of a blow at the middle of a mob");
            helper.assertTrue(
                    box.clip(eyes, party.grave(player).pos().add(0, 0.3, 0)).isPresent(),
                    "Can't be clicked");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theUseButtonIsForWhatComesFirst(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = back(party);
            Vec3 eyes = player.getEyePosition();
            helper.assertTrue(opens(party, player, nothing(player)), "It doesn't open");

            Mob behind = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 5));
            helper.assertTrue(opens(party, player, hit(behind, eyes)), "Shut by one behind it");
            Mob inside = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(4, 2, 4.5));
            helper.assertFalse(opens(party, player, hit(inside, eyes)), "Before one inside it");
            Mob before = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4, 2, 3));
            helper.assertFalse(opens(party, player, hit(before, eyes)), "Before one in front");

            BlockPos front = BlockPos.containing(party.at(4, 2, 2.9));
            for (var one : new net.minecraft.world.level.block.Block[] {Blocks.CHEST, Blocks.LEVER}) {
                helper.assertFalse(
                        opens(party, player, block(party, front, one)), "Through a " + one);
            }
            helper.assertTrue(
                    opens(party, player, block(party, front, Blocks.SHORT_GRASS)), "Grass");
            party.level.removeBlock(front, false);

            player.setShiftKeyDown(true);
            helper.assertFalse(opens(party, player, nothing(player)), "Sneaking");
            player.setShiftKeyDown(false);
            look(player, party.at(4, 2.8, 0));
            helper.assertFalse(opens(party, player, nothing(player)), "Looking away");
            player.setPos(party.at(4, 2, -1));
            look(player, party.grave(player).pos().add(0, 0.8, 0));
            helper.assertFalse(opens(party, player, nothing(player)), "Out of reach");
        }
        helper.succeed();
    }

    private static HitResult hit(Entity entity, Vec3 eyes) {
        return new EntityHitResult(
                entity,
                entity.getBoundingBox()
                        .clip(eyes, entity.getBoundingBox().getCenter())
                        .orElseThrow());
    }

    private static HitResult block(
            Party party, BlockPos pos, net.minecraft.world.level.block.Block block) {
        party.level.setBlock(pos, block.defaultBlockState(), 2);
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }
}
