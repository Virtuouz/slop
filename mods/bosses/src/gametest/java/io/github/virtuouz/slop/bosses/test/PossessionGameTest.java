package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.possession.Possessed;
import io.github.virtuouz.slop.bosses.possession.PossessionType;
import io.github.virtuouz.slop.bosses.possession.PossessionTypes;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;

/**
 * Possession. The players are real server players with no game behind them; what a game would send
 * is handed to the server directly.
 */
public final class PossessionGameTest implements FabricGameTest {
    /** A player who just joined can't be hurt for this long. */
    private static final int JOINED = 65;

    /** As a fighting mod's order to attack. */
    private record Swing() implements CustomPacketPayload {
        static final Type<Swing> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "swing"));

        @Override
        public Type<Swing> type() {
            return TYPE;
        }
    }

    private static final AtomicInteger SWINGS = new AtomicInteger();

    static {
        PayloadTypeRegistry.playC2S().register(Swing.TYPE, StreamCodec.unit(new Swing()));
        ServerPlayNetworking.registerGlobalReceiver(
                Swing.TYPE, (payload, context) -> SWINGS.incrementAndGet());
    }

    private static PossessionType type() {
        return PossessionTypes.get(PossessionTypes.DEFAULT);
    }

    /** Takes the first and makes sure it worked. */
    private static Puppet possess(Scene scene, ServerPlayer player, PossessionType type) {
        Possessions.Result result = Possessions.possess(player, null, type);
        scene.check(result == Possessions.Result.POSSESSED, "Not possessed: " + result);
        return Possessions.puppetOf(player).orElseThrow();
    }

    /** Takes the player, with a body that stands still. */
    private static Puppet still(Scene scene, ServerPlayer player) {
        Puppet puppet = possess(scene, player, type().withSeconds(60));
        puppet.setNoAi(true);
        return puppet;
    }

    private static List<Puppet> puppets(Scene scene) {
        return scene.level.getEntitiesOfClass(
                Puppet.class, new AABB(scene.floor).inflate(30, 40, 30));
    }

    private static void free(Scene scene, ServerPlayer player, String when) {
        scene.check(!Possessions.isPossessed(player), "Still held " + when);
        scene.check(!Possessed.is(player), "Still marked " + when);
        scene.check(player.getCamera() == player, "Looks through other eyes " + when);
        scene.check(puppets(scene).isEmpty(), "A puppet is left " + when);
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void theBodyIsTakenAndGivenBack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 140);
        ServerPlayer player = scene.player(0, 0);
        scene.player(12, 12);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        Puppet puppet = still(scene, player);
        scene.check(puppets(scene).size() == 1, "One puppet");
        scene.check(player.getCamera() == puppet, "Sees through its eyes");
        scene.check(Possessed.is(player), "Marked");
        scene.check(
                !player.canBeSeenAsEnemy() && !player.isPickable() && !player.isPushable(),
                "Nothing aims at the player's own self");
        scene.check(Possessions.body(player) == puppet, "The body is the puppet");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            scene.check(puppet.getItemBySlot(slot).isEmpty(), "It owns nothing");
        }
        scene.check(!puppet.getType().canSerialize(), "It is never saved");
        scene.check(player.getMainHandItem().is(Items.IRON_SWORD), "The sword stays the player's");
        // As if it had walked.
        puppet.moveTo(scene.spot(5, -4).x, scene.spot(5, -4).y, scene.spot(5, -4).z, 90, 0);
        puppet.setYHeadRot(90);
        scene.after(
                10,
                () -> {
                    scene.near(player.distanceTo(puppet), 0, 0.01, "Carried along");
                    Possessions.release(player);
                    free(scene, player, "after release");
                    scene.near(player.position().distanceTo(scene.spot(5, -4)), 0, 0.1, "Place");
                    scene.near(player.getYRot(), 90, 1, "Look");
                    scene.check(player.getMainHandItem().is(Items.IRON_SWORD), "Sword");
                    scene.check(
                            player.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
                            "Helmet");
                    scene.check(count(player, Items.DIAMOND) == 5, "Diamonds");
                    scene.check(
                            Possessions.possess(player, null, type())
                                    == Possessions.Result.PROTECTED,
                            "Protected for a while");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void onlyTheTimeEndsIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 141);
        ServerPlayer player = scene.player(0, 0);
        scene.player(20, 20);
        possess(scene, player, type().withSeconds(2));
        scene.after(38, () -> scene.check(Possessions.isPossessed(player), "Too early"));
        scene.after(
                42,
                () -> {
                    free(scene, player, "after its time");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void whoFightsAloneIsNeverTaken(GameTestHelper helper) {
        Scene scene = new Scene(helper, 142);
        ServerPlayer player = scene.player(-20, -20);
        scene.check(Possessions.possess(player, null, type()) == Possessions.Result.ALONE, "Alone");
        ServerPlayer other = scene.player(20, 20);
        scene.check(
                Possessions.possess(player, null, type()) == Possessions.Result.ALONE,
                "Too far to count");
        scene.move(other, scene.spot(-10, -10));
        other.setGameMode(GameType.CREATIVE);
        scene.check(
                Possessions.possess(player, null, type()) == Possessions.Result.ALONE,
                "A builder is no company");
        scene.check(
                Possessions.possess(other, null, type()) == Possessions.Result.NOT_POSSIBLE,
                "Nor to be had");
        other.setGameMode(GameType.SURVIVAL);
        still(scene, player);
        scene.check(
                Possessions.possess(player, null, type()) == Possessions.Result.ALREADY,
                "Two casters");
        scene.check(
                Possessions.possess(other, null, type()) == Possessions.Result.ALONE,
                "The last free one stays");
        ServerPlayer third = scene.player(-12, -12);
        still(scene, other);
        scene.check(Possessions.isPossessed(other) && puppets(scene).size() == 2, "Two held");
        scene.check(
                Possessions.possess(third, null, type()) == Possessions.Result.ALONE, "Last one");
        Possessions.release(player);
        Possessions.release(other);
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void healthIsSharedAndArmorCountsOnce(GameTestHelper helper) {
        Scene scene = new Scene(helper, 143);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer same = scene.player(8, 8);
        for (ServerPlayer each : List.of(player, same)) {
            each.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        }
        scene.after(
                JOINED,
                () -> {
                    Puppet puppet = still(scene, player);
                    var zombie = EntityType.ZOMBIE.create(scene.level);
                    zombie.setPos(scene.spot(0, 2));
                    var source = scene.level.damageSources().mobAttack(zombie);
                    same.hurt(source, 8);
                    scene.check(puppet.hurt(source, 8), "The puppet takes it");
                    scene.check(player.getHealth() < 20, "Shared");
                    scene.near(player.getHealth(), same.getHealth(), 0.001, "As on anyone");
                    scene.near(puppet.getHealth(), player.getHealth(), 0.001, "Shown");
                    scene.check(
                            player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue()
                                    == same.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(),
                            "Armor wears as usual");
                    float before = player.getHealth();
                    scene.check(!puppet.hurt(source, 8), "Just hurt: the moment of safety");
                    puppet.invulnerableTime = 0;
                    player.invulnerableTime = 0;
                    scene.check(!player.hurt(source, 8), "Their own self can't be hit");
                    scene.check(
                            !player.hurt(scene.level.damageSources().inFire(), 2)
                                    && !player.hurt(scene.level.damageSources().drown(), 2),
                            "Nor by where it is");
                    scene.near(player.getHealth(), before, 0.001, "Untouched");
                    scene.check(
                            player.hurt(scene.level.damageSources().starve(), 1),
                            "Hunger still bites");
                    player.invulnerableTime = 0;
                    puppet.invulnerableTime = 0;
                    before = player.getHealth();
                    scene.check(puppet.hurt(scene.level.damageSources().inFire(), 2), "Fire");
                    scene.check(player.getHealth() < before, "Through the puppet");
                    // Effects end up in one place: on the player.
                    puppet.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
                    scene.check(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Splashed on");
                    player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
                    puppet.invulnerableTime = 0;
                    scene.check(
                            !puppet.hurt(scene.level.damageSources().inFire(), 2),
                            "Fire resistance holds");
                    Possessions.release(player);
                    scene.check(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Stays");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void aKilledBodyIsAKilledPlayer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 144);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer killer = scene.player(3, 3);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        List<String> messages = new ArrayList<>();
        ServerMessageEvents.GAME_MESSAGE.register(
                (server, message, overlay) -> messages.add(message.getString()));
        scene.after(
                JOINED,
                () -> {
                    Boss caster = scene.still("placeholder", 15, 15);
                    scene.check(
                            Possessions.possess(player, caster, type())
                                    == Possessions.Result.POSSESSED,
                            "Possessed");
                    Puppet puppet = Possessions.puppetOf(player).orElseThrow();
                    puppet.setNoAi(true);
                    puppet.moveTo(scene.spot(-6, 0).x, scene.spot(-6, 0).y, scene.spot(-6, 0).z);
                    int deaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
                    puppet.hurt(scene.level.damageSources().playerAttack(killer), 1000);
                    scene.check(!player.isAlive(), "Really dead");
                    free(scene, player, "in death");
                    scene.check(
                            player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS))
                                    == deaths + 1,
                            "Counted");
                    scene.check(
                            messages.stream().anyMatch(text -> text.contains("while possessed by")),
                            "Says why: " + messages);
                    List<ItemEntity> drops =
                            scene.level.getEntitiesOfClass(
                                    ItemEntity.class,
                                    new AABB(BlockPos.containing(scene.spot(-6, 0))).inflate(4));
                    scene.check(
                            drops.stream()
                                            .filter(drop -> drop.getItem().is(Items.DIAMOND))
                                            .mapToInt(drop -> drop.getItem().getCount())
                                            .sum()
                                    == 7,
                            "Drops where the body fell");
                    scene.check(
                            drops.stream()
                                            .filter(drop -> drop.getItem().is(Items.IRON_SWORD))
                                            .count()
                                    == 1,
                            "One sword");
                    scene.check(count(player, Items.DIAMOND) == 0, "And only there");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void aTotemSavesAsForAnyDeath(GameTestHelper helper) {
        Scene scene = new Scene(helper, 145);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        scene.after(
                JOINED,
                () -> {
                    Puppet puppet = still(scene, player);
                    puppet.hurt(scene.level.damageSources().magic(), 1000);
                    scene.check(player.isAlive(), "Saved");
                    scene.check(player.getOffhandItem().isEmpty(), "Used up");
                    scene.check(Possessions.isPossessed(player), "Still held");
                    scene.near(puppet.getHealth(), player.getHealth(), 0.001, "Shared");
                    Possessions.release(player);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession_keep", timeoutTicks = 200)
    public void keepInventoryHolds(GameTestHelper helper) {
        Scene scene = new Scene(helper, 146);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        scene.after(
                JOINED,
                () -> {
                    GameRules.BooleanValue keep =
                            scene.level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
                    boolean before = keep.get();
                    keep.set(true, scene.level.getServer());
                    try {
                        still(scene, player).hurt(scene.level.damageSources().magic(), 1000);
                        scene.check(!player.isAlive(), "Dead");
                        scene.check(count(player, Items.DIAMOND) == 3, "Kept");
                        scene.check(
                                scene.level
                                        .getEntitiesOfClass(
                                                ItemEntity.class,
                                                player.getBoundingBox().inflate(4))
                                        .isEmpty(),
                                "Nothing dropped");
                        free(scene, player, "in death");
                    } finally {
                        keep.set(before, scene.level.getServer());
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 400)
    public void theBodyFightsWithTheWeaponInItsHand(GameTestHelper helper) {
        Scene scene = new Scene(helper, 147);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer victim = scene.player(6, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        player.getInventory().add(new ItemStack(Items.ARROW, 4));
        int[] windups = {0};
        int[] raised = {0};
        float[] before = {0};
        Puppet[] puppet = {null};
        scene.after(JOINED, () -> puppet[0] = possess(scene, player, type().withSeconds(60)));
        helper.onEachTick(() -> {
            if (puppet[0] == null || puppet[0].isRemoved()) {
                return;
            }
            if (puppet[0].attack() == Puppet.Attack.WINDUP) {
                if (raised[0]++ == 0) {
                    windups[0]++;
                    before[0] = victim.getHealth();
                }
                if (windups[0] == 1) {
                    scene.check(victim.getHealth() == before[0], "Hit before the blow");
                }
            } else if (raised[0] > 0) {
                scene.check(raised[0] >= type().windupTicks() - 1, "Raised for " + raised[0]);
                raised[0] = 0;
                if (windups[0] == 1) {
                    scene.check(victim.getHealth() < before[0], "The blow lands");
                    scene.check(
                            victim.getLastDamageSource().getEntity() == puppet[0], "By the puppet");
                    scene.check(
                            player.getMainHandItem().getDamageValue() == 1,
                            "Wears the player's sword once");
                    scene.check(count(player, Items.ARROW) == 4, "Uses nothing up");
                    scene.check(player.getHealth() == 20, "And doesn't hit itself");
                    Possessions.release(player);
                    scene.end();
                }
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 400)
    public void aBlowCanBeSteppedAwayFrom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 148);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer victim = scene.player(2, 0);
        int[] raised = {0};
        float[] yaw = {0};
        Puppet[] puppet = {null};
        scene.after(JOINED, () -> puppet[0] = possess(scene, player, type().withSeconds(60)));
        helper.onEachTick(() -> {
            if (puppet[0] == null || puppet[0].isRemoved()) {
                return;
            }
            if (puppet[0].attack() == Puppet.Attack.WINDUP) {
                raised[0]++;
                // It no longer turns: behind it is safe.
                if (raised[0] == type().windupTicks() - 3) {
                    yaw[0] = puppet[0].getYRot();
                    Vec3 behind =
                            puppet[0]
                                    .position()
                                    .subtract(Vec3.directionFromRotation(0, yaw[0]).scale(2));
                    scene.move(victim, behind);
                }
            } else if (puppet[0].attack() == Puppet.Attack.STRIKE) {
                scene.near(puppet[0].getYRot(), yaw[0], 0.01, "Doesn't turn after them");
                scene.check(victim.getHealth() == 20, "Missed");
                Possessions.release(player);
                scene.end();
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession_pvp", timeoutTicks = 200)
    public void worksWherePlayersCantHurtEachOther(GameTestHelper helper) {
        Scene scene = new Scene(helper, 149);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer mate = scene.player(1.5, 0);
        var scoreboard = scene.level.getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("possession" + scene.floor.getX());
        team.setAllowFriendlyFire(false);
        // Both mock players bear the same name.
        scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        scene.after(
                JOINED,
                () -> {
                    var server = scene.level.getServer();
                    boolean before = server.isPvpAllowed();
                    server.setPvpAllowed(false);
                    try {
                        mate.attack(player);
                        scene.check(player.getHealth() == 20, "No PvP as a rule");
                        Puppet puppet = still(scene, player);
                        mate.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                        mate.attack(puppet);
                        scene.check(player.getHealth() < 20, "But the puppet can be hit");
                        float health = mate.getHealth();
                        scene.check(
                                mate.hurt(scene.level.damageSources().mobAttack(puppet), 4)
                                        && mate.getHealth() < health,
                                "And hits back");
                        Possessions.release(player);
                    } finally {
                        server.setPvpAllowed(before);
                        scoreboard.removePlayerTeam(team);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void nothingTheyPressCounts(GameTestHelper helper) {
        Scene scene = new Scene(helper, 150);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer other = scene.player(2, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE, 10));
        BlockPos under = scene.floor.offset(0, 0, 2);
        BlockPos above = under.above();
        scene.after(
                JOINED,
                () -> {
                    var line = player.connection;
                    Puppet puppet = still(scene, player);
                    ItemEntity lying =
                            new ItemEntity(
                                    scene.level,
                                    player.getX(),
                                    player.getY(),
                                    player.getZ(),
                                    new ItemStack(Items.DIAMOND));
                    lying.setNoPickUpDelay();
                    scene.level.addFreshEntity(lying);
                    player.aiStep();
                    scene.check(count(player, Items.DIAMOND) == 0, "Picks nothing up");

                    line.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(3));
                    scene.check(player.getInventory().selected == 0, "Changes no slot");
                    for (var action :
                            List.of(
                                    ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS,
                                    ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND)) {
                        line.handlePlayerAction(
                                new ServerboundPlayerActionPacket(
                                        action, BlockPos.ZERO, Direction.DOWN));
                    }
                    scene.check(player.getMainHandItem().getCount() == 10, "Drops nothing");
                    BlockHitResult hit =
                            new BlockHitResult(
                                    Vec3.atCenterOf(under).add(0, 0.5, 0),
                                    Direction.UP,
                                    under,
                                    false);
                    line.handleUseItemOn(
                            new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, 1));
                    line.handleUseItem(
                            new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 2, 0, 0));
                    scene.check(scene.level.getBlockState(above).isAir(), "Builds nothing");
                    float health = other.getHealth();
                    line.handleInteract(ServerboundInteractPacket.createAttackPacket(other, false));
                    player.attack(other);
                    scene.check(other.getHealth() == health, "Hits nobody");
                    line.handlePlayerCommand(
                            new ServerboundPlayerCommandPacket(
                                    player, ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                    scene.check(!player.isShiftKeyDown(), "Can't sneak out");
                    Vec3 at = player.position();
                    line.handleMovePlayer(
                            new ServerboundMovePlayerPacket.Pos(at.x + 3, at.y, at.z, true));
                    scene.near(player.position().distanceTo(at), 0, 0.001, "Doesn't walk");
                    line.handleCustomPayload(new ServerboundCustomPayloadPacket(new Swing()));
                    scene.check(SWINGS.get() == 0, "Another mod's message gets through");
                    scene.check(player.getCamera() == puppet, "Still looks through it");

                    Possessions.release(player);
                    line.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(3));
                    scene.check(player.getInventory().selected == 3, "Answers again");
                    player.aiStep();
                    scene.check(count(player, Items.DIAMOND) == 1, "Picks up again");
                    line.handleCustomPayload(new ServerboundCustomPayloadPacket(new Swing()));
                    lying.discard();
                });
        scene.after(
                JOINED + 3,
                () -> {
                    // Only the one sent after the release.
                    scene.check(SWINGS.get() == 1, "Heard again: " + SWINGS.get());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void leavingGivesTheBodyBackFirst(GameTestHelper helper) {
        Scene scene = new Scene(helper, 151);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 2));
        Puppet puppet = still(scene, player);
        puppet.moveTo(scene.spot(4, 4).x, scene.spot(4, 4).y, scene.spot(4, 4).z);
        scene.level.getServer().getPlayerList().remove(player);
        free(scene, player, "after leaving");
        scene.near(player.position().distanceTo(scene.spot(4, 4)), 0, 0.1, "Saved there");
        scene.check(player.getHealth() == 20 && count(player, Items.DIAMOND) == 2, "All there");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void anotherDimensionEndsIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 152);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 2));
        still(scene, player);
        var nether = scene.level.getServer().getLevel(Level.NETHER);
        player.teleportTo(nether, 0.5, 80, 0.5, 0, 0);
        scene.check(player.level() == nether, "Gone there");
        free(scene, player, "in another dimension");
        scene.check(count(player, Items.DIAMOND) == 2, "All there");
        scene.move(player, scene.spot(0, 0));
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void aTeleportTakesTheBodyAlong(GameTestHelper helper) {
        Scene scene = new Scene(helper, 153);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        Puppet puppet = still(scene, player);
        Vec3 to = scene.spot(-9, 7);
        // As /tp does it.
        player.teleportTo(scene.level, to.x, to.y, to.z, java.util.Set.of(), player.getYRot(), 0);
        scene.near(puppet.position().distanceTo(to), 0, 0.01, "The body goes there");
        scene.after(
                5,
                () -> {
                    scene.check(Possessions.isPossessed(player), "Still held");
                    scene.check(player.getCamera() == puppet, "Still looks through it");
                    scene.near(player.position().distanceTo(to), 0, 0.1, "With it");
                    Possessions.release(player);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void theCasterGoingEndsIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 154);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer other = scene.player(8, 8);
        Zombie dies = EntityType.ZOMBIE.create(scene.level);
        Zombie goes = EntityType.ZOMBIE.create(scene.level);
        for (Zombie zombie : List.of(dies, goes)) {
            zombie.setPos(scene.spot(-20, -20));
            zombie.setNoAi(true);
            scene.level.addFreshEntity(zombie);
        }
        scene.check(
                Possessions.possess(player, dies, type()) == Possessions.Result.POSSESSED, "One");
        scene.after(
                2,
                () -> {
                    scene.check(Possessions.isPossessed(player), "Held");
                    dies.kill();
                });
        scene.after(
                4,
                () -> {
                    free(scene, player, "after the caster's death");
                    scene.check(
                            Possessions.possess(other, goes, type())
                                    == Possessions.Result.POSSESSED,
                            "Two");
                    // As when its chunk unloads.
                    goes.discard();
                });
        scene.after(
                6,
                () -> {
                    free(scene, other, "after the caster's removal");
                    dies.discard();
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 200)
    public void commandsAndGameModes(GameTestHelper helper) {
        Scene scene = new Scene(helper, 155);
        ServerPlayer player = scene.player(0, 0);
        ServerPlayer mode = scene.player(8, 8);
        ServerPlayer killed = scene.player(-8, -8);
        ServerPlayer lost = scene.player(-8, 8);
        scene.after(
                JOINED,
                () -> {
                    Puppet swept = still(scene, player);
                    // A command that clears mobs away kills nobody.
                    swept.kill();
                    free(scene, player, "after the puppet was cleared away");
                    scene.check(player.getHealth() == 20, "Unharmed");

                    still(scene, mode);
                    mode.setGameMode(GameType.CREATIVE);
                    still(scene, killed);
                    killed.kill();
                    scene.check(!killed.isAlive(), "/kill kills");
                    scene.check(!Possessions.isPossessed(killed), "And ends it");
                    // As when whatever removes it, such as an unloaded chunk.
                    still(scene, lost).discard();
                });
        scene.after(
                JOINED + 3,
                () -> {
                    free(scene, mode, "in another game mode");
                    free(scene, lost, "without its puppet");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void anUnsafePlaceIsNotWhereTheyAreLeft(GameTestHelper helper) {
        Scene scene = new Scene(helper, 156);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        Puppet puppet = still(scene, player);
        puppet.setNoGravity(true);
        scene.level.setBlockAndUpdate(scene.floor.offset(5, 1, 5), Blocks.LAVA.defaultBlockState());
        scene.after(
                3,
                () -> {
                    puppet.moveTo(
                            scene.spot(5.5, 5.5).x, scene.spot(5.5, 5.5).y, scene.spot(5.5, 5.5).z);
                    Possessions.release(player);
                    scene.near(
                            player.position().distanceTo(scene.spot(0, 0)),
                            0,
                            0.1,
                            "Not into the lava");
                    free(scene, player, "after release");
                    scene.level.setBlockAndUpdate(
                            scene.floor.offset(5, 1, 5), Blocks.AIR.defaultBlockState());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "possession", timeoutTicks = 100)
    public void theLookIsData(GameTestHelper helper) {
        Scene scene = new Scene(helper, 157);
        ServerPlayer player = scene.player(0, 0);
        scene.player(8, 8);
        scene.check(type().color() == 0x6FE0B0 && type().seconds() == 8, "Read from the file");
        Puppet puppet = possess(scene, player, type().withColor(0xC03020));
        scene.check(puppet.color() == 0xC03020, "The caster's color");
        scene.check(puppet.getName().getString().startsWith("Possessed"), "Named");
        Possessions.release(player);
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFileWithAMistakeIsLeftOutWhole(GameTestHelper helper) {
        // Its seconds are fine, its speed is out of range.
        PossessionType broken =
                PossessionTypes.get(
                        ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "broken"));
        helper.assertTrue(
                broken.equals(PossessionType.DEFAULT), "A possession was read in part: " + broken);
        helper.succeed();
    }
}
